package com.oss.fluxrate.ui.screens

import android.content.SharedPreferences
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.oss.fluxrate.data.repository.RateItem
import com.oss.fluxrate.data.repository.RateSource
import com.oss.fluxrate.data.repository.RateStatus
import com.oss.fluxrate.data.repository.RateRepository
import com.oss.fluxrate.domain.addRecent
import com.oss.fluxrate.domain.savedAmount
import com.oss.fluxrate.domain.typeKey
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ThemePreference { SYSTEM, LIGHT, DARK }
enum class MetalWeightUnit(val label: String, val conversionFromOz: Double) {
    OUNCE("Troy oz", 1.0),
    GRAM("Gram", 31.1035),
    KILOGRAM("Kilogram", 0.0311035)
}
enum class NumberFormat(val label: String) {
    INTERNATIONAL("International"),
    INDIAN("Indian")
}

data class ConverterUiState(
    val rates: List<RateItem> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val status: RateStatus = RateStatus(RateSource.EXAMPLE),
    val fromCurrency: RateItem? = null,
    val toCurrency: RateItem? = null,
    val inputAmount: String = "1",
    /** True until the first key: then a digit starts a new amount instead of making 1 into 15. */
    val startOver: Boolean = true,
    /** Codes, the last used one first. */
    val recent: List<String> = emptyList(),
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val metalWeightUnit: MetalWeightUnit = MetalWeightUnit.OUNCE,
    val numberFormat: NumberFormat = NumberFormat.INTERNATIONAL
)

private const val HOUR = 60 * 60 * 1000L

class MainViewModel(
    private val repository: RateRepository
) : ViewModel() {

    private val prefs: SharedPreferences = repository.prefs
    private var fetching: Job? = null
    private var lastGoodFetch: Long? = null

    private val _uiState = MutableStateFlow(ConverterUiState())
    val uiState: StateFlow<ConverterUiState> = _uiState.asStateFlow()

    // Load saved currency codes (default: USD → INR)
    private val savedFromCode: String get() = prefs.getString("selected_from", "USD") ?: "USD"
    private val savedToCode: String get() = prefs.getString("selected_to", "INR") ?: "INR"
    
    // Load saved preferences
    private val savedThemePref: ThemePreference get() {
        val name = prefs.getString("theme_pref", ThemePreference.SYSTEM.name) ?: ThemePreference.SYSTEM.name
        return try { ThemePreference.valueOf(name) } catch (e: Exception) { ThemePreference.SYSTEM }
    }
    private val savedMetalUnit: MetalWeightUnit get() {
        val name = prefs.getString("metal_unit", MetalWeightUnit.OUNCE.name) ?: MetalWeightUnit.OUNCE.name
        return try { MetalWeightUnit.valueOf(name) } catch (e: Exception) { MetalWeightUnit.OUNCE }
    }
    private val savedNumberFormat: NumberFormat get() {
        val name = prefs.getString("number_format", NumberFormat.INTERNATIONAL.name) ?: NumberFormat.INTERNATIONAL.name
        return try { NumberFormat.valueOf(name) } catch (e: Exception) { NumberFormat.INTERNATIONAL }
    }

    init {
        _uiState.update { it.copy(
            themePreference = savedThemePref,
            metalWeightUnit = savedMetalUnit,
            numberFormat = savedNumberFormat,
            inputAmount = savedAmount(prefs.getString("amount", null)),
            recent = prefs.getString("recent", null)?.split(',')?.filter(String::isNotBlank).orEmpty()
        ) }
        viewModelScope.launch {
            launch {
                repository.rates.collect { list ->
                    _uiState.update { state ->
                        // The saved codes, not the ones on screen: those may be a stand-in for one that had no rate for a while
                        val fromCode = savedFromCode
                        val toCode = savedToCode
                        val from = pick(list, fromCode, fallback = "USD", other = toCode) ?: state.fromCurrency
                        val to = pick(list, toCode, fallback = "INR", other = from?.code) ?: state.toCurrency

                        state.copy(rates = list, fromCurrency = from, toCurrency = to)
                    }
                }
            }
            launch {
                repository.status.collect { status ->
                    _uiState.update { it.copy(status = status) }
                }
            }
            launch {
                repository.isLoading.collect { loading ->
                    _uiState.update { it.copy(isLoading = loading) }
                }
            }
            launch {
                repository.error.collect { err ->
                    _uiState.update { it.copy(error = err) }
                }
            }
        }

        onRefreshRates()
    }

    private fun pick(list: List<RateItem>, code: String, fallback: String, other: String?): RateItem? =
        list.find { it.code == code } ?: list.find { it.code == fallback && it.code != other } ?: list.find { it.code != other }

    fun onKey(key: String) {
        _uiState.update { it.copy(inputAmount = typeKey(it.inputAmount, key, it.startOver), startOver = false) }
    }

    /** The app comes back on screen, maybe after days: get new rates if these are not from the last hour. */
    fun onAppShown() {
        if (lastGoodFetch == null || SystemClock.elapsedRealtime() - lastGoodFetch!! > HOUR) onRefreshRates()
    }

    fun onAppHidden() {
        prefs.edit().putString("amount", _uiState.value.inputAmount).apply()
    }

    fun onSwapCurrencies() {
        _uiState.update {
            it.copy(
                fromCurrency = it.toCurrency,
                toCurrency = it.fromCurrency
            )
        }
        saveCurrencySelection()
    }

    fun onSelectCurrency(rateItem: RateItem, isFrom: Boolean) {
        _uiState.update { now ->
            // the one that has to make room is worth remembering too
            val replaced = if (isFrom) now.fromCurrency else now.toCurrency
            val it = now.copy(recent = addRecent(now.recent, rateItem.code, replaced?.code))
            if (isFrom) {
                if (it.toCurrency?.code == rateItem.code) {
                    it.copy(fromCurrency = rateItem, toCurrency = it.fromCurrency)
                } else {
                    it.copy(fromCurrency = rateItem)
                }
            } else {
                if (it.fromCurrency?.code == rateItem.code) {
                    it.copy(toCurrency = rateItem, fromCurrency = it.toCurrency)
                } else {
                    it.copy(toCurrency = rateItem)
                }
            }
        }
        saveCurrencySelection()
    }

    fun onRefreshRates() {
        if (fetching?.isActive == true) return
        fetching = viewModelScope.launch {
            repository.fetchAllRates()
            if (repository.error.value == null) lastGoodFetch = SystemClock.elapsedRealtime()
        }
    }

    fun setThemePreference(pref: ThemePreference) {
        _uiState.update { it.copy(themePreference = pref) }
        prefs.edit().putString("theme_pref", pref.name).apply()
    }

    fun setMetalWeightUnit(unit: MetalWeightUnit) {
        _uiState.update { it.copy(metalWeightUnit = unit) }
        prefs.edit().putString("metal_unit", unit.name).apply()
    }

    fun setNumberFormat(format: NumberFormat) {
        _uiState.update { it.copy(numberFormat = format) }
        prefs.edit().putString("number_format", format.name).apply()
    }

    private fun saveCurrencySelection() {
        val state = _uiState.value
        prefs.edit()
            .putString("selected_from", state.fromCurrency?.code)
            .putString("selected_to", state.toCurrency?.code)
            .putString("recent", state.recent.joinToString(","))
            .apply()
    }
}

