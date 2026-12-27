package com.oss.fluxrate.domain

import com.oss.fluxrate.data.repository.RateType
import java.util.Currency

private val METALS = setOf("XAU", "XAG", "XPT", "XPD")

/** Money that people pay with but that has no official code of its own. */
private val UNOFFICIAL_MONEY = setOf("CNH", "FOK", "GGP", "IMP", "JEP", "KID", "TVD", "ZWG", "SLE", "VED", "XCG")

private val OFFICIAL_MONEY: Set<String> by lazy { Currency.getAvailableCurrencies().mapTo(HashSet()) { it.currencyCode } }

/** The feed mixes hundreds of coins with money and does not say which is which. Money has an official code; the rest are coins. */
fun rateTypeOf(code: String): RateType = when (val upper = code.uppercase()) {
    in METALS -> RateType.METAL
    in OFFICIAL_MONEY, in UNOFFICIAL_MONEY -> RateType.FIAT
    else -> RateType.CRYPTO
}

/** Names in the feed that are missing or wrong. An ounce does not belong in the name of a metal: the weight can be changed in the settings. */
private val BETTER_NAMES = mapOf(
    "XAU" to "Gold", "XAG" to "Silver", "XPT" to "Platinum", "XPD" to "Palladium",
    "ANG" to "Netherlands Antillean Guilder", "AWG" to "Aruban Florin", "XCG" to "Caribbean Guilder",
    "MXV" to "Mexican Investment Unit", "USDC" to "USD Coin"
)

fun currencyName(code: String, nameInFeed: String?): String =
    BETTER_NAMES[code.uppercase()] ?: nameInFeed?.takeIf { it.isNotBlank() } ?: code.uppercase()
