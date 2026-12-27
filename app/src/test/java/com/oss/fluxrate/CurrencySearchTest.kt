package com.oss.fluxrate

import com.oss.fluxrate.data.repository.RateItem
import com.oss.fluxrate.data.repository.RateType
import com.oss.fluxrate.domain.MAX_RECENT
import com.oss.fluxrate.domain.addRecent
import com.oss.fluxrate.domain.countriesByCurrency
import com.oss.fluxrate.domain.currencyName
import com.oss.fluxrate.domain.searchCurrencies
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CurrencySearchTest {
    private fun money(code: String, name: String) = RateItem(code, name, RateType.FIAT, 1.0)
    private fun coin(code: String, name: String) = RateItem(code, name, RateType.CRYPTO, 1.0)

    private val rates = listOf(
        coin("AUSD", "AUSD"), money("AUD", "Australian Dollar"), coin("BTC", "Bitcoin"), money("CHF", "Swiss Franc"),
        money("EUR", "Euro"), coin("EURC", "Euro Coin"), money("GBP", "British Pound"), money("HRK", "Croatian Kuna"),
        money("INR", "Indian Rupee"), money("TRY", "Turkish Lira"), money("USD", "US Dollar"), coin("USDT", "Tether"),
        money("VES", "Venezuelan Bolívar"), RateItem("XAU", "Gold", RateType.METAL, 1.0), money("ZWL", "Zimbabwean Dollar")
    )
    private val countries = countriesByCurrency(rates.mapTo(HashSet()) { it.code }, Locale.GERMAN)

    private fun codes(query: String) = searchCurrencies(rates, query, countries).map { it.rate.code }

    @Test fun `finds by code, with the exact one first`() {
        assertEquals("USD", codes("usd").first())
        assertTrue("AUSD" in codes("usd"))
        assertEquals(listOf("INR"), codes(" INR "))
    }

    @Test fun `finds by name, and money comes before coins`() {
        assertEquals(listOf("EUR", "EURC"), codes("euro"))
        assertEquals(listOf("USD"), codes("us dollar"))
        assertEquals("the most used ones first", listOf("USD", "AUD", "ZWL"), codes("dollar"))
        assertEquals(listOf("XAU"), codes("gold"))
        assertEquals(listOf("VES"), codes("bolivar"))
    }

    @Test fun `finds by country and says which one`() {
        val germany = searchCurrencies(rates, "germany", countries).single()
        assertEquals("EUR", germany.rate.code)
        assertEquals("Germany", germany.country)
        // not needed when the name already says it
        assertNull(searchCurrencies(rates, "india", countries).first { it.rate.code == "INR" }.country)
        assertEquals(listOf("CHF"), codes("liechtenstein"))
        assertEquals(listOf("GBP"), codes("scotland"))
        assertEquals(listOf("TRY"), codes("turkey"))
        assertEquals("USD", codes("america").first())
    }

    @Test fun `finds by country in the language of the phone`() {
        assertEquals(listOf("EUR"), codes("deutschland"))
        assertEquals(listOf("EUR"), codes("osterreich"))
    }

    @Test fun `knows new money, but only offers what has a rate`() {
        assertTrue("EUR" in codes("croatia"))
        assertEquals(listOf("ZWL"), codes("zimbabwe"))
        assertTrue(countries.keys.all { code -> rates.any { it.code == code } })
    }

    @Test fun `finds nothing or everything`() {
        assertEquals(emptyList<String>(), codes("qqq"))
        assertEquals(emptyList<String>(), codes("(.*"))
        assertEquals(rates.size, codes("  ").size)
    }

    @Test fun `remembers what was used last`() {
        assertEquals(listOf("EUR", "USD"), addRecent(emptyList(), "EUR", "USD"))
        assertEquals(listOf("USD", "EUR", "JPY"), addRecent(listOf("JPY", "USD"), "USD", "EUR"))
        assertEquals(listOf("EUR"), addRecent(emptyList(), "EUR", null))
        assertEquals(MAX_RECENT, addRecent(('A'..'Z').map { "$it" }, "EUR").size)
    }

    @Test fun `corrects names from the feed`() {
        assertEquals("Gold", currencyName("xau", "Gold Ounce"))
        assertEquals("Caribbean Guilder", currencyName("XCG", "Xchange"))
        assertEquals("Euro", currencyName("eur", "Euro"))
        assertEquals("PEPE", currencyName("pepe", ""))
        assertEquals("NEO", currencyName("neo", null))
    }
}
