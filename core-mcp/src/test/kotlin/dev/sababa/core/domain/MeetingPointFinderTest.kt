package dev.sababa.core.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class MeetingPointFinderTest {
    private val finder = MeetingPointFinder(CityCatalog.demo(), MockFlightQuoteProvider(), DemoEntryRules())

    private val team = listOf(
        Participant("Ania", "WAW", "PL"),
        Participant("Joao", "Lisbon", "PT"),
        Participant("Nino", "TBS", "GE"),
        Participant("Pavel", "BER", "BY"),
    )

    @Test
    fun `returns ranked options sorted by score`() {
        val result = finder.find(MeetingRequest(team, nights = 4, limit = 3))
        assertEquals(3, result.options.size)
        assertEquals(result.options.map { it.score }.sorted(), result.options.map { it.score })
    }

    @Test
    fun `cities needing a consular visa are excluded by default`() {
        // Belarusian passport: Schengen requires a visa in the demo rules.
        val result = finder.find(MeetingRequest(team, nights = 4, limit = 10))
        val codes = result.options.map { it.city.code }
        assertTrue("LIS" !in codes && "WAW" !in codes && "BER" !in codes)
        assertTrue(result.rejected.any { it.city == "LIS" && it.reason.contains("Pavel") })
    }

    @Test
    fun `allowVisaRequired keeps those cities with a warning`() {
        val result = finder.find(MeetingRequest(team, nights = 4, allowVisaRequired = true, limit = 14))
        val lisbon = result.options.first { it.city.code == "LIS" }
        assertTrue(lisbon.warnings.any { it.contains("Pavel") && it.contains("visa") })
    }

    @Test
    fun `hotel cap from travel policy filters expensive cities`() {
        val result = finder.find(MeetingRequest(team, nights = 3, maxHotelPerNightEur = 100, limit = 10))
        assertTrue(result.options.all { it.city.hotelPerNightEur <= 100 })
        assertTrue(result.rejected.any { it.city == "DXB" })
    }

    @Test
    fun `nobody pays a hotel in their home city`() {
        val result = finder.find(MeetingRequest(team, nights = 3, limit = 14))
        val tbilisi = result.options.first { it.city.code == "TBS" }
        val nino = tbilisi.perPerson.first { it.name == "Nino" }
        assertEquals(0, nino.totalEur)
        assertEquals(EntryStatus.HOME, nino.entry)
    }

    @Test
    fun `trips longer than 10 nights are rejected`() {
        assertFailsWith<DomainException> { finder.find(MeetingRequest(team, nights = 11)) }
    }

    @Test
    fun `unknown origin gives a helpful error`() {
        val ex = assertFailsWith<DomainException> {
            finder.find(MeetingRequest(listOf(Participant("A", "XXX", "PL"), Participant("B", "WAW", "PL")), nights = 2))
        }
        assertTrue(ex.message!!.contains("Known:"))
    }
}
