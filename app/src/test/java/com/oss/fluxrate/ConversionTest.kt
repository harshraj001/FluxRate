package com.oss.fluxrate

import com.oss.fluxrate.data.repository.RateItem
import com.oss.fluxrate.data.repository.RateType
import com.oss.fluxrate.domain.KEY_CLEAR
import com.oss.fluxrate.domain.KEY_DELETE
import com.oss.fluxrate.domain.calculateConversion
import com.oss.fluxrate.domain.convert
import com.oss.fluxrate.domain.formatAmount
import com.oss.fluxrate.domain.formatTyped
import com.oss.fluxrate.domain.numberToCopy
import com.oss.fluxrate.domain.rateTypeOf
import com.oss.fluxrate.domain.savedAmount
import com.oss.fluxrate.domain.typeKey
import com.oss.fluxrate.ui.screens.MetalWeightUnit
import com.oss.fluxrate.ui.screens.NumberFormat
import org.junit.Assert.assertEquals
import org.junit.Test

class ConversionTest {
    private val usd = RateItem("USD", "US Dollar", RateType.FIAT, 1.0)
    private val inr = RateItem("INR", "Indian Rupee", RateType.FIAT, 1.0 / 91.0)
    private val btc = RateItem("BTC", "Bitcoin", RateType.CRYPTO, 88000.0)
    private val gold = RateItem("XAU", "Gold", RateType.METAL, 4000.0)
    private val silver = RateItem("XAG", "Silver", RateType.METAL, 50.0)

    @Test fun `converts there and back`() {
        assertEquals(9100.0, convert(100.0, usd, inr), 1e-9)
        assertEquals(100.0, convert(convert(100.0, usd, inr), inr, usd), 1e-9)
    }

    @Test fun `a small amount never becomes zero`() {
        assertEquals("0.0000001249", calculateConversion("1", inr, btc))
        assertEquals("0.01099", calculateConversion("1", inr, usd))
        assertEquals("0", calculateConversion("0", inr, btc))
    }

    @Test fun `metals use the chosen weight on both sides`() {
        val gram = MetalWeightUnit.GRAM
        assertEquals(4000.0 / 31.1035, convert(1.0, gold, usd, gram), 1e-6)
        assertEquals(31.1035, convert(4000.0, usd, gold, gram), 1e-6)
        // a gram of gold is 80 grams of silver, whatever the unit
        for (unit in MetalWeightUnit.entries) assertEquals(80.0, convert(1.0, gold, silver, unit), 1e-6)
        assertEquals(1000.0, convert(1.0, gold, usd, MetalWeightUnit.KILOGRAM) / convert(1.0, gold, usd, gram), 1e-6)
    }

    @Test fun `groups digits the Indian and the international way`() {
        assertEquals("12,34,56,789.5", formatAmount(123456789.5, NumberFormat.INDIAN))
        assertEquals("123,456,789.5", formatAmount(123456789.5))
        assertEquals("1,00,000", formatAmount(100000.0, NumberFormat.INDIAN))
        assertEquals("999", formatAmount(999.0, NumberFormat.INDIAN))
    }

    @Test fun `rounds without showing noise`() {
        assertEquals("0.3", formatAmount(0.1 + 0.2))
        assertEquals("1", formatAmount(0.99999))
        assertEquals("1,234.5679", formatAmount(1234.56789))
        assertEquals("—", formatAmount(1.0 / 0.0))
    }

    @Test fun `types a number`() {
        fun type(keys: String) = keys.fold("0") { now, key -> typeKey(now, key.toString()) }
        assertEquals("120.5", type("120.5"))
        assertEquals("0.5", type(".5"))
        assertEquals("1.25", type("1.2.5"))
        assertEquals("0", type("000"))
        assertEquals("0", typeKey("7", "DEL"))
        assertEquals("1.", typeKey("1.5", "DEL"))
        assertEquals("999999999999999", type("9".repeat(30)))
        assertEquals("0.12345678", type("0.123456789"))
    }

    @Test fun `the first digit starts a new amount`() {
        assertEquals("5", typeKey("1", "5", startOver = true))
        assertEquals("0.", typeKey("250", ".", startOver = true))
        assertEquals("25", typeKey("250", KEY_DELETE, startOver = true))
        assertEquals("15", typeKey("1", "5"))
        assertEquals("0", typeKey("123.45", KEY_CLEAR))
    }

    @Test fun `takes back the amount from last time, unless it is broken`() {
        assertEquals("250.75", savedAmount("250.75"))
        assertEquals("12", savedAmount("12."))
        for (broken in listOf(null, "", "abc", "-5", "1e9", "1.2.3", "9".repeat(16))) assertEquals("1", savedAmount(broken))
    }

    @Test fun `copies a number that other apps understand`() {
        assertEquals("1234567.89", numberToCopy("12,34,567.89"))
        assertEquals("0.0000001249", numberToCopy("0.0000001249"))
        assertEquals(null, numberToCopy("—"))
    }

    @Test fun `does not make up digits for huge amounts`() {
        assertEquals("92,859,190,020,000,000", formatAmount(9.2859190020000004E16))
    }

    @Test fun `keeps what is being typed`() {
        assertEquals("0.", formatTyped("0."))
        assertEquals("1,234.50", formatTyped("1234.50"))
        assertEquals("12,34,567.", formatTyped("1234567.", NumberFormat.INDIAN))
    }

    @Test fun `tells money from coins and metals`() {
        for (code in listOf("usd", "INR", "jpy", "ggp", "cnh")) assertEquals(code, RateType.FIAT, rateTypeOf(code))
        for (code in listOf("btc", "ETH", "sol", "1inch", "wbtc", "usdt", "render")) assertEquals(code, RateType.CRYPTO, rateTypeOf(code))
        for (code in listOf("xau", "XAG", "xpt", "xpd")) assertEquals(code, RateType.METAL, rateTypeOf(code))
    }
}
