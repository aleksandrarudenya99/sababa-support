package dev.sababa.core.domain

import kotlinx.serialization.Serializable

@Serializable
data class MeetingRequest(
    val participants: List<Participant>,
    val nights: Int,
    val budgetPerPersonEur: Int? = null,
    val maxHotelPerNightEur: Int? = null,
    val allowVisaRequired: Boolean = false,
    val limit: Int = 3,
)

@Serializable
data class ParticipantCost(
    val name: String,
    val origin: String,
    val flight: FlightQuote,
    val hotelEur: Int,
    val totalEur: Int,
    val entry: EntryStatus,
)

@Serializable
data class MeetingOption(
    val city: City,
    val groupTotalEur: Int,
    val avgPerPersonEur: Int,
    val maxOneWayHours: Double,
    /** Difference between the longest and the shortest journey: lower is fairer. */
    val travelHoursSpread: Double,
    val score: Int,
    val perPerson: List<ParticipantCost>,
    val warnings: List<String>,
)

@Serializable
data class RejectedCity(val city: String, val reason: String)

@Serializable
data class MeetingResult(val options: List<MeetingOption>, val rejected: List<RejectedCity>)

/**
 * "Meet in the middle": ranks destinations by total group cost plus a fairness penalty,
 * so one colleague does not fly 14 hours while everyone else takes a short hop.
 */
class MeetingPointFinder(
    private val catalog: CityCatalog,
    private val flights: FlightQuoteProvider,
    private val entryRules: EntryRules,
) {
    fun find(request: MeetingRequest): MeetingResult {
        validate(request)
        val origins = request.participants.map { it to catalog.resolve(it.origin) }
        val options = mutableListOf<MeetingOption>()
        val rejected = mutableListOf<RejectedCity>()

        for (city in catalog.all()) {
            val reason = rejectionReason(city, request)
            if (reason != null) {
                rejected += RejectedCity(city.code, reason)
                continue
            }

            val costs = origins.map { (p, origin) -> costFor(p, origin, city, request.nights) }

            val blockedBy = costs.filter { it.entry == EntryStatus.VISA_REQUIRED }
            if (blockedBy.isNotEmpty() && !request.allowVisaRequired) {
                rejected += RejectedCity(city.code, "Visa required for: ${blockedBy.joinToString { it.name }}")
                continue
            }

            val overBudget = request.budgetPerPersonEur?.let { b -> costs.filter { it.totalEur > b } }.orEmpty()
            if (overBudget.isNotEmpty()) {
                rejected += RejectedCity(city.code, "Over budget for: ${overBudget.joinToString { "${it.name} (${it.totalEur} EUR)" }}")
                continue
            }

            options += toOption(city, costs)
        }

        return MeetingResult(
            options = options.sortedBy { it.score }.take(request.limit.coerceIn(1, 10)),
            rejected = rejected,
        )
    }

    private fun validate(request: MeetingRequest) {
        if (request.participants.size < 2) throw DomainException("At least 2 participants are needed to find a meeting point.")
        if (request.nights !in 1..MAX_NIGHTS) throw DomainException("Nights must be between 1 and $MAX_NIGHTS (Sababa trip cap).")
    }

    private fun rejectionReason(city: City, request: MeetingRequest): String? {
        val maxHotel = request.maxHotelPerNightEur ?: return null
        return if (city.hotelPerNightEur > maxHotel) "Hotel ${city.hotelPerNightEur} EUR/night exceeds policy cap $maxHotel" else null
    }

    private fun costFor(p: Participant, origin: City, city: City, nights: Int): ParticipantCost {
        val flight = flights.quote(origin, city)
        val entry = entryRules.check(p.passport, city.countryCode).status
        val hotel = if (origin.code == city.code) 0 else city.hotelPerNightEur * nights
        return ParticipantCost(p.name, origin.code, flight, hotel, flight.roundTripEur + hotel, entry)
    }

    private fun toOption(city: City, costs: List<ParticipantCost>): MeetingOption {
        val total = costs.sumOf { it.totalEur }
        val hours = costs.map { it.flight.oneWayHours }
        val spread = hours.max() - hours.min()
        val score = total + (25 * hours.sum()).toInt() + (40 * spread).toInt()

        val warnings = buildList {
            costs.filter { it.entry == EntryStatus.E_VISA }.forEach { add("${it.name}: apply for e-visa/ETA in advance") }
            costs.filter { it.entry == EntryStatus.VISA_REQUIRED }.forEach { add("${it.name}: consular visa required") }
            costs.filter { !it.flight.direct }.forEach { add("${it.name}: likely one stop (${it.flight.oneWayHours} h)") }
        }

        return MeetingOption(
            city = city,
            groupTotalEur = total,
            avgPerPersonEur = total / costs.size,
            maxOneWayHours = hours.max(),
            travelHoursSpread = Math.round(spread * 10) / 10.0,
            score = score,
            perPerson = costs,
            warnings = warnings,
        )
    }
}
