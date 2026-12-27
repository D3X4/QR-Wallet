package io.github.d3x4.qrwallet.data

import java.util.Locale

data class CountryCode(
    val iso: String,
    val name: String,
    val dial: String
) {
    /** Builds the Unicode flag emoji from the 2-letter ISO code with zero drawable assets. */
    val flag: String
        get() = if (iso.length == 2) {
            val first = Character.codePointAt(iso.uppercase(Locale.ROOT), 0) - 0x41 + 0x1F1E6
            val second = Character.codePointAt(iso.uppercase(Locale.ROOT), 1) - 0x41 + 0x1F1E6
            String(Character.toChars(first)) + String(Character.toChars(second))
        } else {
            "🌐"
        }
}

object Countries {
    val all: List<CountryCode> = listOf(
        CountryCode("IN", "India", "+91"),
        CountryCode("US", "United States", "+1"),
        CountryCode("GB", "United Kingdom", "+44"),
        CountryCode("AE", "United Arab Emirates", "+971"),
        CountryCode("SG", "Singapore", "+65"),
        CountryCode("AU", "Australia", "+61"),
        CountryCode("CA", "Canada", "+1"),
        CountryCode("DE", "Germany", "+49"),
        CountryCode("FR", "France", "+33"),
        CountryCode("JP", "Japan", "+81"),
        CountryCode("KR", "South Korea", "+82"),
        CountryCode("CN", "China", "+86"),
        CountryCode("HK", "Hong Kong", "+852"),
        CountryCode("MY", "Malaysia", "+60"),
        CountryCode("ID", "Indonesia", "+62"),
        CountryCode("TH", "Thailand", "+66"),
        CountryCode("VN", "Vietnam", "+84"),
        CountryCode("PH", "Philippines", "+63"),
        CountryCode("BD", "Bangladesh", "+880"),
        CountryCode("PK", "Pakistan", "+92"),
        CountryCode("LK", "Sri Lanka", "+94"),
        CountryCode("NP", "Nepal", "+977"),
        CountryCode("BT", "Bhutan", "+975"),
        CountryCode("MV", "Maldives", "+960"),
        CountryCode("SA", "Saudi Arabia", "+966"),
        CountryCode("QA", "Qatar", "+974"),
        CountryCode("KW", "Kuwait", "+965"),
        CountryCode("OM", "Oman", "+968"),
        CountryCode("BH", "Bahrain", "+973"),
        CountryCode("IL", "Israel", "+972"),
        CountryCode("TR", "Turkey", "+90"),
        CountryCode("IT", "Italy", "+39"),
        CountryCode("ES", "Spain", "+34"),
        CountryCode("PT", "Portugal", "+351"),
        CountryCode("NL", "Netherlands", "+31"),
        CountryCode("BE", "Belgium", "+32"),
        CountryCode("CH", "Switzerland", "+41"),
        CountryCode("AT", "Austria", "+43"),
        CountryCode("SE", "Sweden", "+46"),
        CountryCode("NO", "Norway", "+47"),
        CountryCode("DK", "Denmark", "+45"),
        CountryCode("FI", "Finland", "+358"),
        CountryCode("IE", "Ireland", "+353"),
        CountryCode("PL", "Poland", "+48"),
        CountryCode("CZ", "Czechia", "+420"),
        CountryCode("GR", "Greece", "+30"),
        CountryCode("RU", "Russia", "+7"),
        CountryCode("UA", "Ukraine", "+380"),
        CountryCode("NZ", "New Zealand", "+64"),
        CountryCode("BR", "Brazil", "+55"),
        CountryCode("MX", "Mexico", "+52"),
        CountryCode("AR", "Argentina", "+54"),
        CountryCode("CO", "Colombia", "+57"),
        CountryCode("CL", "Chile", "+56"),
        CountryCode("ZA", "South Africa", "+27"),
        CountryCode("NG", "Nigeria", "+234"),
        CountryCode("KE", "Kenya", "+254"),
        CountryCode("EG", "Egypt", "+20"),
        CountryCode("MA", "Morocco", "+212"),
        CountryCode("TW", "Taiwan", "+886")
    )

    val fallback: CountryCode = all.first() // India (+91)

    fun defaultForLocale(locale: Locale = Locale.getDefault()): CountryCode {
        val iso = locale.country.uppercase(Locale.ROOT)
        return all.firstOrNull { it.iso == iso } ?: fallback
    }

    fun byIso(iso: String?): CountryCode {
        if (iso.isNullOrBlank()) return defaultForLocale()
        return all.firstOrNull { it.iso.equals(iso, ignoreCase = true) } ?: fallback
    }

    /** Strips non-digits, spaces, and leading zeros from a local phone number. */
    fun sanitizeLocalNumber(raw: String): String =
        raw.filter { it.isDigit() }.trimStart('0')

    fun fullDigits(country: CountryCode, localNumber: String): String =
        country.dial.filter { it.isDigit() } + sanitizeLocalNumber(localNumber)

    fun fullE164(country: CountryCode, localNumber: String): String {
        val local = sanitizeLocalNumber(localNumber)
        return if (local.isEmpty()) "" else "${country.dial}$local"
    }
}
