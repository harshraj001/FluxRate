package com.oss.fluxrate.domain

import com.oss.fluxrate.data.repository.RateItem
import com.oss.fluxrate.data.repository.RateType
import com.oss.fluxrate.ui.screens.MetalWeightUnit
import com.oss.fluxrate.ui.screens.NumberFormat
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

const val MAX_WHOLE_DIGITS = 15
const val MAX_DECIMALS = 8
const val KEY_DELETE = "DEL"
const val KEY_CLEAR = "CLEAR"

/** A Double knows about 15 digits. Whatever it says after those is not real. */
private val REAL_DIGITS = MathContext(15, RoundingMode.HALF_UP)

/** Rates for metals are per troy ounce. This is how many of [unit] one of the rate's units is; 1 for anything that is not a metal. */
private fun unitsPerRate(item: RateItem, unit: MetalWeightUnit): Double =
    if (item.type == RateType.METAL) unit.conversionFromOz else 1.0

fun convert(amount: Double, from: RateItem, to: RateItem, unit: MetalWeightUnit = MetalWeightUnit.OUNCE): Double {
    val usd = amount / unitsPerRate(from, unit) * from.rateToUsd
    return usd / to.rateToUsd * unitsPerRate(to, unit)
}

/**
 * Up to four decimals from 1 and up. Below 1 it keeps four digits that say something, however small the number is,
 * so one rupee in bitcoin is 0.0000001249 and not 0.
 */
fun formatAmount(value: Double, format: NumberFormat = NumberFormat.INTERNATIONAL): String {
    if (value.isNaN() || value.isInfinite()) return "—"
    val exact = BigDecimal(value)
    val rounded = if (exact.abs() < BigDecimal.ONE) exact.round(MathContext(4, RoundingMode.HALF_UP))
    else exact.round(REAL_DIGITS).setScale(4, RoundingMode.HALF_UP)
    if (rounded.signum() == 0) return "0"
    val plain = rounded.stripTrailingZeros().toPlainString()
    val sign = if (plain.startsWith("-")) "-" else ""
    return sign + formatTyped(plain.removePrefix("-"), format)
}

/** Adds the separators to a number while it is being typed, and leaves what was typed after the point alone. */
fun formatTyped(raw: String, format: NumberFormat = NumberFormat.INTERNATIONAL): String {
    val whole = groupDigits(raw.substringBefore('.').ifEmpty { "0" }, format)
    return if ('.' in raw) "$whole.${raw.substringAfter('.')}" else whole
}

private fun groupDigits(digits: String, format: NumberFormat): String = when (format) {
    NumberFormat.INTERNATIONAL -> digits.reversed().chunked(3).joinToString(",").reversed()
    // 12,34,56,789: three at the end, then pairs
    NumberFormat.INDIAN -> {
        val rest = digits.dropLast(3).reversed().chunked(2).joinToString(",").reversed()
        if (rest.isEmpty()) digits else "$rest,${digits.takeLast(3)}"
    }
}

/** What the amount becomes after a key on the number pad. With [startOver] the first digit replaces the amount instead of adding to it. */
fun typeKey(current: String, key: String, startOver: Boolean = false): String = when {
    key == KEY_CLEAR -> "0"
    key == KEY_DELETE -> current.dropLast(1).ifEmpty { "0" }
    startOver -> typeKey("0", key)
    key == "." -> if ('.' in current) current else current.ifEmpty { "0" } + "."
    '.' in current -> if (current.substringAfter('.').length < MAX_DECIMALS) current + key else current
    current == "0" || current.isEmpty() -> key
    current.length < MAX_WHOLE_DIGITS -> current + key
    else -> current
}

private val AMOUNT = Regex("\\d{1,$MAX_WHOLE_DIGITS}(\\.\\d{0,$MAX_DECIMALS})?")

/** The amount from last time, or 1 if there is none or it makes no sense. */
fun savedAmount(saved: String?): String = saved?.takeIf(AMOUNT::matches)?.removeSuffix(".") ?: "1"

/** The number for the clipboard: without separators, so that a calculator or a spreadsheet understands it. Null if there is no number. */
fun numberToCopy(shown: String): String? = shown.replace(",", "").takeIf { it.toDoubleOrNull() != null }

fun calculateConversion(
    amount: String,
    from: RateItem?,
    to: RateItem?,
    metalWeightUnit: MetalWeightUnit = MetalWeightUnit.OUNCE,
    numberFormat: NumberFormat = NumberFormat.INTERNATIONAL
): String {
    if (from == null || to == null) return "0"
    return formatAmount(convert(amount.toDoubleOrNull() ?: 0.0, from, to, metalWeightUnit), numberFormat)
}
