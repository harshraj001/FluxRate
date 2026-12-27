package com.oss.fluxrate.domain

import com.oss.fluxrate.data.repository.RateItem
import com.oss.fluxrate.data.repository.RateType
import java.text.Normalizer
import java.util.Currency
import java.util.Locale

const val MAX_RECENT = 8

/** A search result. [country] is filled in when the country is the only reason it was found, so that the list can say so. */
data class Found(val rate: RateItem, val country: String? = null)

/** The order of the groups in the picker: what most people look for comes first. */
val PICKER_ORDER = listOf(RateType.FIAT, RateType.METAL, RateType.CRYPTO)

/** Thirty countries have a dollar. Somebody who types "dollar" mostly means one of these. */
private val MOST_USED = listOf("USD", "EUR", "JPY", "GBP", "CNY", "INR", "AUD", "CAD", "CHF", "HKD", "SGD", "NZD", "KRW", "MXN", "SEK", "NOK", "DKK")

/** Countries that changed their money. Older phones still give the old one. */
private val NEW_MONEY = mapOf(
    "BG" to "EUR", "HR" to "EUR", "BY" to "BYN", "CW" to "XCG", "MR" to "MRU",
    "SL" to "SLE", "ST" to "STN", "SX" to "XCG", "VE" to "VES", "ZM" to "ZMW", "ZW" to "ZWG"
)

/** What people type, next to the official name. */
private val OTHER_NAMES = mapOf(
    "AE" to listOf("UAE", "Dubai", "Abu Dhabi"),
    "CD" to listOf("DR Congo"),
    "CI" to listOf("Ivory Coast"),
    "CZ" to listOf("Czech Republic"),
    "GB" to listOf("UK", "Great Britain", "England", "Scotland", "Wales"),
    "KR" to listOf("Korea"),
    "MM" to listOf("Burma"),
    "NL" to listOf("Holland"),
    "SZ" to listOf("Swaziland"),
    "TR" to listOf("Turkey"),
    "US" to listOf("USA", "America"),
    "VA" to listOf("Vatican")
)

/** Lower case, without accents: "Türkiye" and "turkiye" are the same. */
internal fun plain(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase(Locale.ROOT).trim()

/**
 * The names of the countries that use each currency, from the phone itself, so it works offline.
 * [available] are the codes that have a rate. Names are in English and in the language of the phone.
 */
fun countriesByCurrency(available: Set<String>, language: Locale = Locale.getDefault()): Map<String, List<String>> {
    val result = HashMap<String, MutableList<String>>()
    for (code in Locale.getISOCountries()) {
        val country = Locale.Builder().setRegion(code).build()
        val official = try {
            Currency.getInstance(country)?.currencyCode
        } catch (_: IllegalArgumentException) {
            null
        }
        val money = listOfNotNull(NEW_MONEY[code], official).firstOrNull { it in available } ?: continue
        val names = listOf(country.getDisplayCountry(Locale.ENGLISH), country.getDisplayCountry(language)) + OTHER_NAMES[code].orEmpty()
        result.getOrPut(money) { mutableListOf() } += names.distinct()
    }
    return result
}

/** True if [query] is how the text starts, or how one of its words starts. */
private fun startsAWord(text: String, query: String): Boolean =
    text.startsWith(query) || Regex("[^\\p{L}\\p{N}]" + Regex.escape(query)).containsMatchIn(text)

/** Finds currencies by code, name or country. The best answers come first, and money comes before coins. */
fun searchCurrencies(rates: List<RateItem>, query: String, countries: Map<String, List<String>> = emptyMap()): List<Found> {
    val wanted = plain(query)
    if (wanted.isEmpty()) return rates.map { Found(it) }

    return rates.mapNotNull { rate ->
        val code = plain(rate.code)
        val name = plain(rate.name)
        val country = countries[rate.code]?.firstOrNull { startsAWord(plain(it), wanted) }
        when {
            code == wanted || name == wanted -> 0 to Found(rate)
            code.startsWith(wanted) || name.startsWith(wanted) -> 1 to Found(rate)
            startsAWord(name, wanted) -> 2 to Found(rate)
            country != null -> 2 to Found(rate, country)
            wanted in code || wanted in name -> 3 to Found(rate)
            else -> null
        }
    }.sortedWith(
        compareBy(
            { it.first },
            { PICKER_ORDER.indexOf(it.second.rate.type) },
            { MOST_USED.indexOf(it.second.rate.code).takeIf { place -> place >= 0 } ?: MOST_USED.size },
            { it.second.rate.code }
        )
    ).map { it.second }
}

/** Puts [codes] at the front of the recently used ones. The first of them becomes the newest. */
fun addRecent(recent: List<String>, vararg codes: String?): List<String> =
    (codes.filterNotNull() + recent).distinct().take(MAX_RECENT)
