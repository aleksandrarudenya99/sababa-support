package dev.sababa.core.tools

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SababaToolsTest {
    private val tools = SababaTools.demo()

    private fun args(raw: String): JsonObject = Json.parseToJsonElement(raw).jsonObject

    @Test
    fun `exposes five tools with schemas`() {
        assertEquals(
            setOf("list_destinations", "find_meeting_points", "check_entry", "schengen_days_left", "draft_offsite"),
            tools.definitions.map { it.name }.toSet(),
        )
    }

    @Test
    fun `find_meeting_points returns JSON options`() {
        val out = tools.call(
            "find_meeting_points",
            args("""{"participants":[{"name":"A","origin":"WAW","passport":"PL"},{"name":"B","origin":"LIS","passport":"PT"}],"nights":3}"""),
        )
        assertFalse(out.isError, out.text)
        val options = Json.parseToJsonElement(out.text).jsonObject["options"]!!.jsonArray
        assertTrue(options.isNotEmpty())
    }

    @Test
    fun `check_entry accepts a city name`() {
        val out = tools.call("check_entry", args("""{"passport":"BY","destination":"Tbilisi"}"""))
        assertEquals("VISA_FREE", Json.parseToJsonElement(out.text).jsonObject["status"]!!.jsonPrimitive.content)
    }

    @Test
    fun `schengen is not applied to EU passports`() {
        val out = tools.call("schengen_days_left", args("""{"passport":"PL","plannedEntry":"2027-03-01","plannedExit":"2027-03-05"}"""))
        assertEquals("false", Json.parseToJsonElement(out.text).jsonObject["applies"]!!.jsonPrimitive.content)
    }

    @Test
    fun `invalid input becomes a tool error, not an exception`() {
        val badDate = tools.call("draft_offsite", args("""{"destination":"LIS","participants":[{"name":"A","origin":"WAW","passport":"PL"}],"startDate":"03/01/2027","nights":3}"""))
        assertTrue(badDate.isError)
        val missing = tools.call("check_entry", args("""{"passport":"BY"}"""))
        assertTrue(missing.isError)
        val unknown = tools.call("book_flight", args("{}"))
        assertTrue(unknown.isError)
    }

    @Test
    fun `draft_offsite builds an agenda for every day`() {
        val out = tools.call(
            "draft_offsite",
            args("""{"destination":"BUD","participants":[{"name":"A","origin":"WAW","passport":"PL"},{"name":"B","origin":"TBS","passport":"GE"}],"startDate":"2027-04-12","nights":4,"teamName":"Platform"}"""),
        )
        assertFalse(out.isError, out.text)
        val draft = Json.parseToJsonElement(out.text).jsonObject
        assertEquals(5, draft["agenda"]!!.jsonArray.size)
        assertEquals("Platform offsite in Budapest", draft["title"]!!.jsonPrimitive.content)
    }
}
