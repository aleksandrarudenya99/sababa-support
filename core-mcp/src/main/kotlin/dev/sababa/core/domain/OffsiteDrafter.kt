package dev.sababa.core.domain

import kotlinx.serialization.Serializable
import java.time.LocalDate

@Serializable
data class OffsiteRequest(
    val destination: String,
    val participants: List<Participant>,
    val startDate: String,
    val nights: Int,
    val teamName: String? = null,
)

@Serializable
data class AgendaDay(val date: String, val title: String, val items: List<String>)

@Serializable
data class OffsiteDraft(
    val title: String,
    val city: City,
    val checkIn: String,
    val checkOut: String,
    val nights: Int,
    val perPerson: List<ParticipantCost>,
    val groupTotalEur: Int,
    val agenda: List<AgendaDay>,
    val openQuestions: List<String>,
)

/** Builds a first draft of a team offsite that a travel manager can then refine. */
class OffsiteDrafter(
    private val catalog: CityCatalog,
    private val flights: FlightQuoteProvider,
    private val entryRules: EntryRules,
) {
    fun draft(request: OffsiteRequest): OffsiteDraft {
        if (request.nights !in 1..MAX_NIGHTS) throw DomainException("Nights must be between 1 and $MAX_NIGHTS (Sababa trip cap).")
        if (request.participants.isEmpty()) throw DomainException("Add at least one participant.")

        val city = catalog.resolve(request.destination)
        val start = parseDate(request.startDate)
        val end = start.plusDays(request.nights.toLong())

        val perPerson = request.participants.map { p ->
            val origin = catalog.resolve(p.origin)
            val flight = flights.quote(origin, city)
            val hotel = if (origin.code == city.code) 0 else city.hotelPerNightEur * request.nights
            ParticipantCost(p.name, origin.code, flight, hotel, flight.roundTripEur + hotel,
                entryRules.check(p.passport, city.countryCode).status)
        }

        val openQuestions = buildList {
            perPerson.filter { it.entry == EntryStatus.VISA_REQUIRED }
                .forEach { add("${it.name} needs a consular visa for ${city.name}: start the application now or pick another city.") }
            perPerson.filter { it.entry == EntryStatus.E_VISA }
                .forEach { add("${it.name} needs an e-visa/ETA for ${city.name}.") }
            if (city.countryCode in Regions.SCHENGEN) {
                add("Run schengen_days_left for non-EU participants who travelled to Schengen in the last 180 days.")
            }
            add("Confirm budget owner and the travel policy limits before booking.")
        }

        return OffsiteDraft(
            title = "${request.teamName ?: "Team"} offsite in ${city.name}",
            city = city,
            checkIn = start.toString(),
            checkOut = end.toString(),
            nights = request.nights,
            perPerson = perPerson,
            groupTotalEur = perPerson.sumOf { it.totalEur },
            agenda = agenda(start, request.nights, city),
            openQuestions = openQuestions,
        )
    }

    private fun agenda(start: LocalDate, nights: Int, city: City): List<AgendaDay> =
        (0..nights).map { i ->
            val date = start.plusDays(i.toLong()).toString()
            when {
                i == 0 -> AgendaDay(date, "Arrival", listOf("Check-in", "Welcome dinner in ${city.name}"))
                i == nights -> AgendaDay(date, "Departure", listOf("Retro: what we keep / change", "Check-out and airport transfers"))
                i % 2 == 1 -> AgendaDay(date, "Focus day", listOf("Strategy / planning workshop", "Deep-work block", "Free evening"))
                else -> AgendaDay(date, "Team day", listOf("Half-day workshop", "Local activity (${city.tags.firstOrNull() ?: "city walk"})", "Team dinner"))
            }
        }
}

fun parseDate(value: String): LocalDate =
    try {
        LocalDate.parse(value.trim())
    } catch (e: Exception) {
        throw DomainException("Invalid date '$value', expected YYYY-MM-DD.")
    }
