package com.oss.fluxrate.data.repository

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.oss.fluxrate.domain.currencyName
import com.oss.fluxrate.domain.rateTypeOf
import com.oss.fluxrate.data.network.ExchangeApi
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

data class RateItem(
    val code: String,
    val name: String,
    val type: RateType,
    val rateToUsd: Double
)

enum class RateType { FIAT, CRYPTO, METAL }

/** Where the rates on screen come from: just fetched, kept from last time, or made up. */
enum class RateSource { LIVE, SAVED, EXAMPLE }

/** [date] is the day of the rates, as the feed writes it: 2026-12-27. */
data class RateStatus(val source: RateSource, val date: String? = null)

class RateRepository(
    private val primaryApi: ExchangeApi,
    private val fallbackApi: ExchangeApi,
    context: Context
) {
    val prefs: SharedPreferences = context.getSharedPreferences("fluxrate_prefs", Context.MODE_PRIVATE)
    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    private val listType = Types.newParameterizedType(List::class.java, RateItem::class.java)
    private val adapter = moshi.adapter<List<RateItem>>(listType)
    private val mapAdapter = moshi.adapter<Map<String, String>>(
        Types.newParameterizedType(Map::class.java, String::class.java, String::class.java)
    )

    private val _rates = MutableStateFlow<List<RateItem>>(emptyList())
    val rates: StateFlow<List<RateItem>> = _rates.asStateFlow()

    private val _status = MutableStateFlow(RateStatus(RateSource.EXAMPLE))
    val status: StateFlow<RateStatus> = _status.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    companion object {
        // So that the app shows something the very first time, without a connection. These are not real rates and the screen says so.
        private val FALLBACK_RATES = listOf(
            RateItem("USD", "US Dollar", RateType.FIAT, 1.0),
            RateItem("EUR", "Euro", RateType.FIAT, 1.0 / 0.85),
            RateItem("GBP", "British Pound", RateType.FIAT, 1.0 / 0.74),
            RateItem("JPY", "Japanese Yen", RateType.FIAT, 1.0 / 156.0),
            RateItem("INR", "Indian Rupee", RateType.FIAT, 1.0 / 91.0),
            RateItem("AUD", "Australian Dollar", RateType.FIAT, 1.0 / 1.40),
            RateItem("CAD", "Canadian Dollar", RateType.FIAT, 1.0 / 1.37),
            RateItem("CHF", "Swiss Franc", RateType.FIAT, 1.0 / 0.77),
            RateItem("CNY", "Chinese Yuan", RateType.FIAT, 1.0 / 6.84),
            RateItem("KRW", "South Korean Won", RateType.FIAT, 1.0 / 1350.0),
            RateItem("BTC", "Bitcoin", RateType.CRYPTO, 88000.0),
            RateItem("ETH", "Ethereum", RateType.CRYPTO, 2400.0),
            RateItem("BNB", "Binance Coin", RateType.CRYPTO, 620.0),
            RateItem("SOL", "Solana", RateType.CRYPTO, 140.0),
            RateItem("XRP", "Ripple", RateType.CRYPTO, 2.3),
            RateItem("DOGE", "Dogecoin", RateType.CRYPTO, 0.25),
        ).sortedBy { it.code }
    }

    init {
        val saved = try {
            prefs.getString("cached_rates", null)?.let(adapter::fromJson)
        } catch (e: Exception) {
            Log.e("RateRepository", "Failed to parse cached rates", e)
            null
        }
        if (saved.isNullOrEmpty()) {
            _rates.value = FALLBACK_RATES
        } else {
            _rates.value = saved.map { it.copy(name = currencyName(it.code, it.name)) }
            _status.value = RateStatus(RateSource.SAVED, prefs.getString("cached_date", null))
        }
    }

    /** Names are nice to have. Without them the rates are still good, so this never fails. */
    private suspend fun names(api: ExchangeApi): Map<String, String> = try {
        api.getCurrencyNames().also { prefs.edit().putString("cached_names", mapAdapter.toJson(it)).apply() }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("RateRepository", "No names, using the saved ones", e)
        try {
            prefs.getString("cached_names", null)?.let(mapAdapter::fromJson)
        } catch (_: Exception) {
            null
        }.orEmpty()
    }

    suspend fun fetchAllRates() = withContext(Dispatchers.IO) {
        _isLoading.value = true
        _error.value = null
        try {
            var api = primaryApi
            val response = try {
                api.getRates()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("RateRepository", "Primary API failed, trying fallback", e)
                api = fallbackApi
                api.getRates()
            }
            val names = names(api)

            val items = buildList {
                add(RateItem("USD", names["usd"] ?: "US Dollar", RateType.FIAT, 1.0))
                response.usd.forEach { (code, rate) ->
                    // rate = units for one dollar
                    if (code != "usd" && rate > 0 && rate.isFinite()) {
                        add(RateItem(code.uppercase(), currencyName(code, names[code]), rateTypeOf(code), 1.0 / rate))
                    }
                }
            }.sortedBy { it.code }
            if (items.size < 2) throw IOException("The answer had no rates")

            _rates.value = items
            _status.value = RateStatus(RateSource.LIVE, response.date)
            prefs.edit().putString("cached_rates", adapter.toJson(items)).putString("cached_date", response.date).apply()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("RateRepository", "All APIs failed", e)
            _error.value = "Could not get new rates"
        } finally {
            _isLoading.value = false
        }
    }
}
