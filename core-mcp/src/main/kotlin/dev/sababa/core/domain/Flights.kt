package dev.sababa.core.domain

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

object Geo {
    private const val EARTH_RADIUS_KM = 6371.0

    fun distanceKm(a: City, b: City): Double {
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLon = Math.toRadians(b.lon - a.lon)
        val h = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sin(dLon / 2).pow(2)
        return 2 * EARTH_RADIUS_KM * asin(sqrt(h))
    }
}

/** Port for real flight data (Duffel, Amadeus, Kiwi...). The demo ships a deterministic mock. */
fun interface FlightQuoteProvider {
    fun quote(from: City, to: City): FlightQuote
}

/**
 * Deterministic estimate based on great-circle distance.
 * Long routes (> 3500 km) are treated as one-stop flights: more hours, higher price.
 */
class MockFlightQuoteProvider : FlightQuoteProvider {
    override fun quote(from: City, to: City): FlightQuote {
        if (from.code == to.code) return FlightQuote(from.code, to.code, 0, 0.0, direct = true)

        val km = Geo.distanceKm(from, to)
        val direct = km < 3500.0
        val hours = km / 780.0 + 0.6 + (if (direct) 0.0 else 2.5)
        val price = 60.0 + km * 0.085 + (if (direct) 0.0 else 90.0)

        return FlightQuote(
            from = from.code,
            to = to.code,
            roundTripEur = price.roundToInt(),
            oneWayHours = (hours * 10).roundToInt() / 10.0,
            direct = direct,
        )
    }
}
