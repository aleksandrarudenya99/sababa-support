package dev.sababa.core.domain

/**
 * DEMO DATA. A simplified entry-rule table so the pilot can show the flow.
 * It is not verified and must not be used for real travel decisions;
 * production would plug in a provider such as Sherpa or IATA Timatic behind [EntryRules].
 */
interface EntryRules {
    fun check(passport: String, countryCode: String): EntryCheck
}

object Regions {
    val SCHENGEN = setOf(
        "AT", "BE", "BG", "CH", "CZ", "DE", "DK", "EE", "ES", "FI", "FR", "GR", "HR", "HU",
        "IS", "IT", "LI", "LT", "LU", "LV", "MT", "NL", "NO", "PL", "PT", "RO", "SE", "SI", "SK",
    )

    /** EU/EEA/CH citizens move freely inside Schengen; the 90/180 rule does not apply to them. */
    val FREE_MOVEMENT = setOf(
        "AT", "BE", "BG", "CH", "CY", "CZ", "DE", "DK", "EE", "ES", "FI", "FR", "GR", "HR", "HU",
        "IE", "IS", "IT", "LI", "LT", "LU", "LV", "MT", "NL", "NO", "PL", "PT", "RO", "SE", "SI", "SK",
    )
}

class DemoEntryRules : EntryRules {

    private data class Rule(
        val visaFree: Set<String>,
        val eVisa: Set<String> = emptySet(),
        val includeFreeMovement: Boolean = true,
        val note: String = "",
    )

    private val schengenRule = Rule(
        visaFree = setOf("US", "GB", "UA", "GE", "BR"),
        note = "Non-EU visitors: max 90 days in any 180-day window across the whole Schengen area.",
    )

    private val byCountry: Map<String, Rule> = mapOf(
        "GB" to Rule(visaFree = emptySet(), eVisa = setOf("US", "BR") + Regions.FREE_MOVEMENT,
            includeFreeMovement = false, note = "Electronic Travel Authorisation (ETA) needed before boarding."),
        "GE" to Rule(visaFree = setOf("US", "GB", "UA", "BY", "TH", "BR"), eVisa = setOf("IN")),
        "RS" to Rule(visaFree = setOf("US", "GB", "UA", "BY", "GE", "BR")),
        "AE" to Rule(visaFree = setOf("US", "GB", "UA", "BR"), eVisa = setOf("BY", "GE", "TH", "IN")),
        "TH" to Rule(visaFree = setOf("US", "GB", "UA", "BY", "GE", "BR"), eVisa = setOf("IN")),
        "MA" to Rule(visaFree = setOf("US", "GB", "BR"), eVisa = setOf("UA", "IN")),
    )

    override fun check(passport: String, countryCode: String): EntryCheck {
        val p = passport.uppercase()
        val c = countryCode.uppercase()

        if (p == c) return EntryCheck(p, c, EntryStatus.HOME, false, "Home country.")

        val inSchengen = c in Regions.SCHENGEN
        if (inSchengen && p in Regions.FREE_MOVEMENT) {
            return EntryCheck(p, c, EntryStatus.VISA_FREE, false, "EU/EEA freedom of movement.")
        }

        val rule = if (inSchengen) schengenRule else byCountry[c]
            ?: return EntryCheck(p, c, EntryStatus.VISA_REQUIRED, false, "No demo data for $c; assume a visa is required.")

        val status = when {
            p in rule.visaFree || (rule.includeFreeMovement && p in Regions.FREE_MOVEMENT) -> EntryStatus.VISA_FREE
            p in rule.eVisa -> EntryStatus.E_VISA
            else -> EntryStatus.VISA_REQUIRED
        }
        return EntryCheck(p, c, status, schengenRuleApplies = inSchengen, note = rule.note.ifBlank { "Demo rule." })
    }
}
