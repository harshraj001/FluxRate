package com.oss.fluxrate.ui.screens

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oss.fluxrate.data.repository.RateItem
import com.oss.fluxrate.data.repository.RateType
import com.oss.fluxrate.domain.PICKER_ORDER
import com.oss.fluxrate.domain.countriesByCurrency
import com.oss.fluxrate.domain.searchCurrencies
import com.oss.fluxrate.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CurrencySelectionBottomSheet(
    rates: List<RateItem>,
    recent: List<String>,
    from: RateItem?,
    to: RateItem?,
    isFrom: Boolean,
    metalWeightUnit: MetalWeightUnit,
    onDismiss: () -> Unit,
    onSelect: (RateItem) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()
    val keyboard = LocalSoftwareKeyboardController.current

    val countries by produceState(emptyMap<String, List<String>>(), rates) {
        value = withContext(Dispatchers.Default) { countriesByCurrency(rates.mapTo(HashSet()) { it.code }) }
    }
    val searching = searchQuery.isNotBlank()
    val found = remember(rates, searchQuery, countries) { if (searching) searchCurrencies(rates, searchQuery, countries) else emptyList() }
    val groups = remember(rates) { rates.groupBy { it.type } }
    // The two on screen are one tap away already
    val recentRates = remember(rates, recent, from, to) {
        recent.mapNotNull { code -> rates.find { it.code == code } }.filter { it.code != from?.code && it.code != to?.code }
    }
    val current = if (isFrom) from?.code else to?.code

    // The best answer is at the top, wherever the list was before
    LaunchedEffect(searchQuery) { listState.scrollToItem(0) }

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val screenWidthDp = configuration.screenWidthDp
    val hPadding = (screenWidthDp * 0.06f).dp.coerceIn(16.dp, 32.dp)

    val pick = { rate: RateItem ->
        onSelect(rate)
        onDismiss()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        dragHandle = { BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.surfaceVariant) }
    ) {
        SheetSystemBars()
        val title: @Composable (Modifier) -> Unit = { modifier ->
            Text(
                text = if (isFrom) "CONVERT FROM" else "CONVERT TO",
                style = Typography.titleLarge,
                fontSize = textSize(if (screenWidthDp < 360) 18f else 22f, most = 1.4f),
                color = MaterialTheme.colorScheme.onBackground,
                modifier = modifier.semantics { heading() }
            )
        }
        val search: @Composable (Modifier) -> Unit = { modifier ->
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = modifier,
                placeholder = { Text("Name, code or country", color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                trailingIcon = if (searchQuery.isEmpty()) null else ({
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear the search", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.surfaceVariant,
                    focusedTextColor = MaterialTheme.colorScheme.onBackground,
                    unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                    cursorColor = MaterialTheme.colorScheme.primary
                ),
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                singleLine = true
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = hPadding)
        ) {
            if (isLandscape) {
                // Side by side, so that there is room left for the list
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 12.dp)) {
                    title(Modifier.padding(end = 24.dp))
                    search(Modifier.weight(1f))
                }
            } else {
                title(Modifier.padding(bottom = 16.dp))
                search(Modifier.fillMaxWidth().padding(bottom = 16.dp))
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (searching) {
                    items(found, key = { it.rate.code }, contentType = { "currency" }) { (rate, country) ->
                        CurrencyListItem(rate, metalWeightUnit, isSelected = rate.code == current, country = country) { pick(rate) }
                    }
                    if (found.isEmpty()) item {
                        Text(
                            text = "Nothing found for “${searchQuery.trim()}”",
                            style = Typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                } else {
                    if (recentRates.isNotEmpty()) {
                        item { GroupLabel("RECENT") }
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(recentRates, key = { it.code }) { rate -> RecentCurrency(rate) { pick(rate) } }
                            }
                        }
                    }
                    for (type in PICKER_ORDER) {
                        val group = groups[type] ?: continue
                        item(contentType = "label") {
                            GroupLabel(
                                when (type) {
                                    RateType.FIAT -> "MONEY"
                                    RateType.METAL -> "METALS"
                                    RateType.CRYPTO -> "CRYPTO"
                                }
                            )
                        }
                        items(group, key = { it.code }, contentType = { "currency" }) { rate ->
                            CurrencyListItem(rate, metalWeightUnit, isSelected = rate.code == current) { pick(rate) }
                        }
                    }
                }
            }
        }
    }
}

/** The same small capitals as the headings in the settings. */
@Composable
private fun GroupLabel(text: String) {
    Text(
        text = text,
        fontFamily = SpaceGrotesk,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 1.5.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp).semantics { heading() }
    )
}

@Composable
private fun RecentCurrency(rate: RateItem, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        CurrencyIcon(rate, 24.dp, corner = 6.dp)
        Text(
            text = rate.code,
            style = Typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

@Composable
fun CurrencyListItem(
    rateItem: RateItem,
    metalWeightUnit: MetalWeightUnit,
    isSelected: Boolean = false,
    country: String? = null,
    onClick: () -> Unit
) {
    val typeColor = typeColor(rateItem.type)
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val isSmallScreen = screenWidthDp < 360
    val hPad = (screenWidthDp * 0.04f).dp.coerceIn(12.dp, 24.dp)
    val vPad = (screenWidthDp * 0.04f).dp.coerceIn(12.dp, 20.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surface)
            .selectable(selected = isSelected, role = Role.Button, onClick = onClick)
            .padding(horizontal = hPad, vertical = vPad),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CurrencyIcon(rateItem, (screenWidthDp * 0.1f).dp.coerceIn(32.dp, 48.dp))
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = rateItem.code,
                style = Typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                fontSize = if (isSmallScreen) 14.sp else 16.sp,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = if (country == null) rateItem.name else "${rateItem.name} · $country",
                style = Typography.labelSmall,
                fontSize = if (isSmallScreen) 10.sp else 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = when (rateItem.type) {
                RateType.CRYPTO -> "Crypto"
                RateType.METAL -> "Metal · ${metalWeightUnit.label.lowercase()}"
                RateType.FIAT -> "Fiat"
            },
            style = Typography.labelSmall,
            color = typeColor
        )
    }
}
