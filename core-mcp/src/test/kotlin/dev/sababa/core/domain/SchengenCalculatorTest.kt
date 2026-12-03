package dev.sababa.core.domain

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SchengenCalculatorTest {
    private fun d(s: String) = LocalDate.parse(s)

    @Test
    fun `first trip of 10 days is allowed and leaves 80 days`() {
        val r = SchengenCalculator.evaluate(emptyList(), Stay(d("2027-03-01"), d("2027-03-10")))
        assertTrue(r.allowed)
        assertEquals(10, r.plannedDays)
        assertEquals(10, r.peakDaysInWindow)
        assertEquals(80, r.daysLeftAfterTrip)
        assertNull(r.firstOverstayDate)
    }

    @Test
    fun `85 previous days plus a 7-day trip overstays on the 6th day`() {
        val previous = listOf(Stay(d("2027-01-01"), d("2027-03-26"))) // 85 days
        val r = SchengenCalculator.evaluate(previous, Stay(d("2027-04-01"), d("2027-04-07")))
        assertFalse(r.allowed)
        assertEquals(86, r.daysUsedOnEntry)
        assertEquals("2027-04-06", r.firstOverstayDate)
    }

    @Test
    fun `days older than 180 days fall out of the window`() {
        val previous = listOf(Stay(d("2026-06-01"), d("2026-08-29"))) // 90 days, long ago
        val r = SchengenCalculator.evaluate(previous, Stay(d("2027-03-01"), d("2027-03-05")))
        assertTrue(r.allowed)
        assertEquals(5, r.peakDaysInWindow)
    }

    @Test
    fun `overlapping stays are not double counted`() {
        val previous = listOf(Stay(d("2027-02-01"), d("2027-02-10")), Stay(d("2027-02-05"), d("2027-02-12")))
        val r = SchengenCalculator.evaluate(previous, Stay(d("2027-03-01"), d("2027-03-01")))
        assertEquals(13, r.peakDaysInWindow)
    }

    @Test
    fun `exit before entry is rejected`() {
        assertFailsWith<DomainException> { Stay(d("2027-03-10"), d("2027-03-01")) }
    }
}
