package dev.sababa.core.tools

import dev.sababa.core.domain.CityCatalog
import dev.sababa.core.domain.DemoEntryRules
import dev.sababa.core.domain.DomainException
import dev.sababa.core.domain.EntryRules
import dev.sababa.core.domain.FlightQuoteProvider
import dev.sababa.core.domain.MeetingPointFinder
import dev.sababa.core.domain.MeetingRequest
import dev.sababa.core.domain.MockFlightQuoteProvider
import dev.sababa.core.domain.OffsiteDrafter
import dev.sababa.core.domain.OffsiteRequest
import dev.sababa.core.domain.SchengenCalculator
import dev.sababa.core.domain.Stay
import dev.sababa.core.domain.Regions
import dev.sababa.core.domain.SchengenResult
import dev.sababa.core.domain.parseDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/** Tool definition independent of the MCP SDK, so the business layer is testable on its own. */
data class ToolDefinition(
    val name: String,
    val description: String,
    val properties: JsonObject,
    val required: List<String>,
)

data class ToolOutput(val text: String, val isError: Boolean = false)

@Serializable
private data class StayDto(val entry: String, val exit: String)

@Serializable
private data class SchengenInput(
    val passport: String,
    val plannedEntry: String,
    val plannedExit: String,
    val previousStays: List<StayDto> = emptyList(),
)

@Serializable
private data class EntryInput(val passport: String, val destination: String)

@Serializable
private data class SchengenOutput(
    val passport: String,
    val applies: Boolean,
    val note: String,
    val result: SchengenResult? = null,
)

class SababaTools(
    private val catalog: CityCatalog,
    flights: FlightQuoteProvider,
    private val entryRules: EntryRules,
) {
    private val finder = MeetingPointFinder(catalog, flights, entryRules)
    private val drafter = OffsiteDrafter(catalog, flights, entryRules)

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
        prettyPrint = false
    }

    val definitions: List<ToolDefinition> = listOf(
        ToolDefinition(
            name = "list_destinations",
            description = "List the cities Sababa can plan trips to, with country, average team-hotel price per night (EUR) and tags.",
            properties = JsonObject(emptyMap()),
            required = emptyList(),
        ),
        ToolDefinition(
            name = "find_meeting_points",
            description = "Find the fairest and cheapest cities for a distributed team to meet. " +
                "Ranks by total group cost (round-trip flights + hotel) plus a penalty for unequal travel time. " +
                "Excludes cities where someone needs a consular visa unless allowVisaRequired=true. Max 10 nights.",
            properties = buildJsonObject {
                put("participants", participantsSchema())
                putJsonObject("nights") { put("type", "integer"); put("minimum", 1); put("maximum", 10) }
                putJsonObject("budgetPerPersonEur") { put("type", "integer"); put("description", "Max flights + hotel per person") }
                putJsonObject("maxHotelPerNightEur") { put("type", "integer"); put("description", "Hotel cap from the company travel policy") }
                putJsonObject("allowVisaRequired") { put("type", "boolean") }
                putJsonObject("limit") { put("type", "integer"); put("minimum", 1); put("maximum", 10) }
            },
            required = listOf("participants", "nights"),
        ),
        ToolDefinition(
            name = "check_entry",
            description = "Check entry requirements for a passport and a destination city or country code. DEMO DATA, simplified.",
            properties = buildJsonObject {
                putJsonObject("passport") { put("type", "string"); put("description", "ISO alpha-2, e.g. BY") }
                putJsonObject("destination") { put("type", "string"); put("description", "City code/name (LIS, Lisbon) or ISO country code") }
            },
            required = listOf("passport", "destination"),
        ),
        ToolDefinition(
            name = "schengen_days_left",
            description = "Apply the Schengen 90/180 rule to a planned stay, given previous Schengen stays. Dates are YYYY-MM-DD, both ends inclusive.",
            properties = buildJsonObject {
                putJsonObject("passport") { put("type", "string") }
                putJsonObject("plannedEntry") { put("type", "string"); put("format", "date") }
                putJsonObject("plannedExit") { put("type", "string"); put("format", "date") }
                putJsonObject("previousStays") {
                    put("type", "array")
                    putJsonObject("items") {
                        put("type", "object")
                        putJsonObject("properties") {
                            putJsonObject("entry") { put("type", "string"); put("format", "date") }
                            putJsonObject("exit") { put("type", "string"); put("format", "date") }
                        }
                        putJsonArray("required") { add(JsonPrimitive("entry")); add(JsonPrimitive("exit")) }
                    }
                }
            },
            required = listOf("passport", "plannedEntry", "plannedExit"),
        ),
        ToolDefinition(
            name = "draft_offsite",
            description = "Draft a team offsite for a chosen city: per-person costs, entry status, day-by-day agenda and open questions.",
            properties = buildJsonObject {
                putJsonObject("destination") { put("type", "string") }
                put("participants", participantsSchema())
                putJsonObject("startDate") { put("type", "string"); put("format", "date") }
                putJsonObject("nights") { put("type", "integer"); put("minimum", 1); put("maximum", 10) }
                putJsonObject("teamName") { put("type", "string") }
            },
            required = listOf("destination", "participants", "startDate", "nights"),
        ),
    )

    fun call(name: String, arguments: JsonObject): ToolOutput =
        try {
            val result: JsonElement = when (name) {
                "list_destinations" -> json.encodeToJsonElement(catalog.all())
                "find_meeting_points" -> json.encodeToJsonElement(finder.find(json.decodeFromJsonElement(MeetingRequest.serializer(), arguments)))
                "check_entry" -> checkEntry(json.decodeFromJsonElement(EntryInput.serializer(), arguments))
                "schengen_days_left" -> schengen(json.decodeFromJsonElement(SchengenInput.serializer(), arguments))
                "draft_offsite" -> json.encodeToJsonElement(drafter.draft(json.decodeFromJsonElement(OffsiteRequest.serializer(), arguments)))
                else -> throw DomainException("Unknown tool '$name'")
            }
            ToolOutput(json.encodeToString(JsonElement.serializer(), result))
        } catch (e: DomainException) {
            ToolOutput(e.message ?: "Invalid request", isError = true)
        } catch (e: SerializationException) {
            ToolOutput("Invalid arguments for $name: ${e.message}", isError = true)
        } catch (e: IllegalArgumentException) {
            ToolOutput("Invalid arguments for $name: ${e.message}", isError = true)
        }

    private fun checkEntry(input: EntryInput): JsonElement {
        val country = if (input.destination.length == 2) input.destination.uppercase()
        else catalog.resolve(input.destination).countryCode
        return json.encodeToJsonElement(entryRules.check(input.passport, country))
    }

    private fun schengen(input: SchengenInput): JsonElement {
        val passport = input.passport.uppercase()
        if (passport in Regions.FREE_MOVEMENT) {
            return json.encodeToJsonElement(
                SchengenOutput(passport, applies = false, note = "EU/EEA/CH citizens are not limited by the 90/180 rule."),
            )
        }
        val planned = Stay(parseDate(input.plannedEntry), parseDate(input.plannedExit))
        val previous = input.previousStays.map { Stay(parseDate(it.entry), parseDate(it.exit)) }
        return json.encodeToJsonElement(
            SchengenOutput(passport, applies = true, note = "90 days in any rolling 180-day window.", result = SchengenCalculator.evaluate(previous, planned)),
        )
    }

    private fun participantsSchema(): JsonObject = buildJsonObject {
        put("type", "array")
        put("minItems", 1)
        putJsonObject("items") {
            put("type", "object")
            putJsonObject("properties") {
                putJsonObject("name") { put("type", "string") }
                putJsonObject("origin") { put("type", "string"); put("description", "Home city code or name, e.g. WAW or Warsaw") }
                putJsonObject("passport") { put("type", "string"); put("description", "Passport country, ISO alpha-2") }
            }
            putJsonArray("required") { add(JsonPrimitive("name")); add(JsonPrimitive("origin")); add(JsonPrimitive("passport")) }
        }
    }

    companion object {
        fun demo() = SababaTools(CityCatalog.demo(), MockFlightQuoteProvider(), DemoEntryRules())
    }
}

