package dev.sababa.core.domain

import kotlinx.serialization.Serializable

/** Sababa product rule: a trip is never longer than 10 nights. */
const val MAX_NIGHTS = 10

@Serializable
data class City(
    val code: String,
    val name: String,
    val countryCode: String,
    val lat: Double,
    val lon: Double,
    val hotelPerNightEur: Int,
    val tags: List<String> = emptyList(),
)

@Serializable
data class Participant(
    val name: String,
    /** City code (e.g. "WAW") or city name (e.g. "Warsaw"). */
    val origin: String,
    /** ISO 3166-1 alpha-2 country code of the passport, e.g. "PL". */
    val passport: String,
)

@Serializable
data class FlightQuote(
    val from: String,
    val to: String,
    val roundTripEur: Int,
    val oneWayHours: Double,
    val direct: Boolean,
)

@Serializable
enum class EntryStatus { HOME, VISA_FREE, E_VISA, VISA_REQUIRED }

@Serializable
data class EntryCheck(
    val passport: String,
    val countryCode: String,
    val status: EntryStatus,
    val schengenRuleApplies: Boolean,
    val note: String,
)

class DomainException(message: String) : RuntimeException(message)
