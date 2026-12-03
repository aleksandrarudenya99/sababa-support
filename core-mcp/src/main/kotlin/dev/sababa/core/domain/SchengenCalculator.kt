package dev.sababa.core.domain

import kotlinx.serialization.Serializable
import java.time.LocalDate

/** A stay inside the Schengen area; both dates are counted as days of presence. */
data class Stay(val entry: LocalDate, val exit: LocalDate) {
    init {
        if (exit.isBefore(entry)) throw DomainException("Stay exit $exit is before entry $entry")
    }

    fun days(): Sequence<LocalDate> = generateSequence(entry) { it.plusDays(1) }.takeWhile { !it.isAfter(exit) }
}

@Serializable
data class SchengenResult(
    val allowed: Boolean,
    val plannedDays: Int,
    /** Days already used in the 180-day window that ends on the planned entry day (entry day included). */
    val daysUsedOnEntry: Int,
    /** Highest count reached on any day of the planned trip. */
    val peakDaysInWindow: Int,
    val daysLeftAfterTrip: Int,
    /** First day the 90-day limit would be exceeded, ISO date, or null. */
    val firstOverstayDate: String? = null,
)

/**
 * Rolling 90/180 rule: on any given day, the days spent in Schengen during
 * that day and the 179 days before it must not exceed 90.
 */
object SchengenCalculator {
    const val LIMIT = 90
    private const val WINDOW = 180L

    fun evaluate(previousStays: List<Stay>, planned: Stay): SchengenResult {
        val presence: Set<LocalDate> = (previousStays + planned).flatMap { it.days().toList() }.toSet()

        fun usedInWindowEndingOn(day: LocalDate): Int {
            val from = day.minusDays(WINDOW - 1)
            return presence.count { !it.isBefore(from) && !it.isAfter(day) }
        }

        val counts = planned.days().map { it to usedInWindowEndingOn(it) }.toList()
        val peak = counts.maxOf { it.second }
        val overstay = counts.firstOrNull { it.second > LIMIT }?.first

        return SchengenResult(
            allowed = overstay == null,
            plannedDays = counts.size,
            daysUsedOnEntry = counts.first().second,
            peakDaysInWindow = peak,
            daysLeftAfterTrip = (LIMIT - usedInWindowEndingOn(planned.exit)).coerceAtLeast(0),
            firstOverstayDate = overstay?.toString(),
        )
    }
}
