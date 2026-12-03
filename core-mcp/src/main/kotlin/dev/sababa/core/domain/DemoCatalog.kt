package dev.sababa.core.domain

/** DEMO DATA: hotel prices are rough mid-range averages for a 4-star team hotel, EUR per night. */
class CityCatalog(private val cities: List<City>) {
    private val byCode = cities.associateBy { it.code.uppercase() }
    private val byName = cities.associateBy { it.name.lowercase() }

    fun all(): List<City> = cities

    fun resolve(codeOrName: String): City =
        byCode[codeOrName.trim().uppercase()]
            ?: byName[codeOrName.trim().lowercase()]
            ?: throw DomainException(
                "Unknown city '$codeOrName'. Known: ${cities.joinToString { "${it.code} (${it.name})" }}",
            )

    companion object {
        fun demo() = CityCatalog(
            listOf(
                City("LIS", "Lisbon", "PT", 38.72, -9.14, 135, listOf("ocean", "coworking", "mild-winter")),
                City("BCN", "Barcelona", "ES", 41.39, 2.17, 160, listOf("beach", "conference-venues")),
                City("BER", "Berlin", "DE", 52.52, 13.40, 125, listOf("tech-hub", "coworking")),
                City("WAW", "Warsaw", "PL", 52.23, 21.01, 95, listOf("tech-hub", "budget")),
                City("PRG", "Prague", "CZ", 50.08, 14.44, 105, listOf("old-town", "budget")),
                City("BUD", "Budapest", "HU", 47.50, 19.04, 90, listOf("thermal-baths", "budget")),
                City("ATH", "Athens", "GR", 37.98, 23.73, 115, listOf("history", "mild-winter")),
                City("SPU", "Split", "HR", 43.51, 16.44, 120, listOf("sea", "summer")),
                City("LON", "London", "GB", 51.51, -0.13, 210, listOf("finance", "conference-venues")),
                City("TBS", "Tbilisi", "GE", 41.72, 44.79, 80, listOf("food", "budget", "visa-friendly")),
                City("BEG", "Belgrade", "RS", 44.79, 20.45, 85, listOf("nightlife", "budget", "visa-friendly")),
                City("DXB", "Dubai", "AE", 25.20, 55.27, 170, listOf("hub", "winter-sun")),
                City("RAK", "Marrakech", "MA", 31.63, -7.99, 100, listOf("riads", "winter-sun")),
                City("BKK", "Bangkok", "TH", 13.76, 100.50, 75, listOf("food", "hub", "coworking")),
            ),
        )
    }
}
