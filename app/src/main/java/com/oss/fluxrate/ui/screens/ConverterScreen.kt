package com.oss.fluxrate.ui.screens

import android.content.ClipData
import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.oss.fluxrate.R
import com.oss.fluxrate.data.repository.RateItem
import com.oss.fluxrate.data.repository.RateSource
import com.oss.fluxrate.data.repository.RateStatus
import com.oss.fluxrate.data.repository.RateType
import com.oss.fluxrate.domain.KEY_CLEAR
import com.oss.fluxrate.domain.KEY_DELETE
import com.oss.fluxrate.domain.calculateConversion
import com.oss.fluxrate.domain.formatTyped
import com.oss.fluxrate.domain.numberToCopy
import com.oss.fluxrate.ui.theme.*
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConverterScreen(
    uiState: ConverterUiState,
    onKey: (String) -> Unit,
    onSwap: () -> Unit,
    onOpenCurrencySelector: (isFrom: Boolean) -> Unit,
    onRefresh: () -> Unit,
    onThemeSelected: (ThemePreference) -> Unit,
    onMetalUnitSelected: (MetalWeightUnit) -> Unit,
    onNumberFormatSelected: (NumberFormat) -> Unit
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val screenWidthDp = configuration.screenWidthDp
    val screenHeightDp = configuration.screenHeightDp
    
    val hPadding = (screenWidthDp * 0.06f).dp.coerceIn(16.dp, 32.dp)
    val vPadding = if (isLandscape) (screenHeightDp * 0.02f).dp else (screenHeightDp * 0.03f).dp
    val titleSize = textSize(if (screenWidthDp < 360) 18f else 22f)

    var showSettings by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .blur(if (showSettings) 16.dp else 0.dp)
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .padding(top = vPadding, bottom = vPadding, start = hPadding, end = hPadding)
    ) {
        // App Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "FluxRate",
                fontFamily = Michroma,
                fontSize = titleSize,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.semantics { heading() }
            )
            
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Settings Button
                IconButton(
                    onClick = { showSettings = true },
                    modifier = Modifier.semantics { contentDescription = "Settings" }
                ) {
                    Text(
                        text = "⚙",
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = textSize(20f),
                        modifier = Modifier.clearAndSetSemantics { }
                    )
                }
                if (showSettings) {
                    SettingsBottomSheet(
                        currentTheme = uiState.themePreference,
                        currentMetalUnit = uiState.metalWeightUnit,
                        currentNumberFormat = uiState.numberFormat,
                        onThemeSelected = onThemeSelected,
                        onMetalUnitSelected = onMetalUnitSelected,
                        onNumberFormatSelected = onNumberFormatSelected,
                        onDismiss = { showSettings = false }
                    )
                }
                
                Spacer(modifier = Modifier.width(8.dp))
                
                // Sync Button with rotation animation
                SyncButton(
                    isSyncing = uiState.isLoading,
                    error = uiState.error,
                    isLive = uiState.status.source == RateSource.LIVE,
                    onClick = onRefresh
                )
            }
        }

        RateStatusLine(uiState.status)

        val spacerHeight = if (isLandscape) (screenHeightDp * 0.03f).dp else (screenHeightDp * 0.04f).dp
        Spacer(modifier = Modifier.height(spacerHeight))

        if (isLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(32.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left Side: Conversion Area
                Box(modifier = Modifier.weight(1f)) {
                    ConversionArea(uiState, isLandscape, onOpenCurrencySelector, onSwap)
                }
                
                // Right Side: Numpad
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Numpad(
                        isLandscape = isLandscape,
                        modifier = Modifier.fillMaxSize(),
                        onKeyPress = onKey
                    )
                }
            }
        } else {
            // Portrait Layout
            // Conversion Area
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                ConversionArea(uiState, isLandscape, onOpenCurrencySelector, onSwap)
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Custom Numpad
            Numpad(
                modifier = Modifier.weight(1.3f).fillMaxWidth(),
                onKeyPress = onKey
            )
        }
    }
}

/** Says how old the rates are, so that nobody trusts old or made-up numbers. */
@Composable
private fun RateStatusLine(status: RateStatus) {
    val day = status.date?.let(::readableDate)
    Text(
        text = when (status.source) {
            RateSource.LIVE -> if (day == null) "Latest rates" else "Rates of $day"
            RateSource.SAVED -> if (day == null) "Saved rates, may be old" else "Saved rates of $day"
            RateSource.EXAMPLE -> "Example rates, not real. Go online and press Sync."
        },
        style = Typography.labelSmall,
        color = if (status.source == RateSource.EXAMPLE) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
    )
}

private fun readableDate(date: String): String? = try {
    SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(date)?.let { SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(it) }
} catch (_: ParseException) {
    null
}

@Composable
private fun ConversionArea(
    uiState: ConverterUiState,
    isLandscape: Boolean,
    onOpenCurrencySelector: (isFrom: Boolean) -> Unit,
    onSwap: () -> Unit
) {
    val configuration = LocalConfiguration.current
    val screenHeightDp = configuration.screenHeightDp
    val spacing = (screenHeightDp * 0.02f).dp
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var copied by remember { mutableIntStateOf(0) }
    
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(spacing)
        ) {
            // FROM Block
            CurrencyBlock(
                rateItem = uiState.fromCurrency,
                amount = formatTyped(uiState.inputAmount, uiState.numberFormat),
                isOutput = false,
                isLandscape = isLandscape,
                metalWeightUnit = uiState.metalWeightUnit,
                modifier = Modifier.weight(1f),
                onClick = { onOpenCurrencySelector(true) }
            )

            // TO Block
            val calculatedOutput = calculateConversion(
                amount = uiState.inputAmount,
                from = uiState.fromCurrency,
                to = uiState.toCurrency,
                metalWeightUnit = uiState.metalWeightUnit,
                numberFormat = uiState.numberFormat
            )

            CurrencyBlock(
                rateItem = uiState.toCurrency,
                amount = calculatedOutput,
                isOutput = true,
                isLandscape = isLandscape,
                metalWeightUnit = uiState.metalWeightUnit,
                modifier = Modifier.weight(1f),
                onClick = { onOpenCurrencySelector(false) },
                onCopy = numberToCopy(calculatedOutput)?.let { number ->
                    {
                        scope.launch {
                            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Converted amount", number)))
                            copied++
                        }
                    }
                },
                copied = copied
            )
        }

        // Swap Button exactly between them
        var swapRotation by remember { mutableFloatStateOf(0f) }
        val animatedSwapRotation by androidx.compose.animation.core.animateFloatAsState(
            targetValue = swapRotation,
            animationSpec = tween(durationMillis = 300, easing = LinearEasing),
            label = "swap"
        )

        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(48.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.background)
                .semantics { contentDescription = "Swap the two currencies" }
                .clickable(role = Role.Button) {
                    swapRotation += 180f
                    onSwap()
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "↕", 
                color = MaterialTheme.colorScheme.onBackground, 
                fontSize = textSize(24f),
                modifier = Modifier.rotate(animatedSwapRotation).clearAndSetSemantics { }
            )
        }
    }
}

@Composable
fun SyncButton(isSyncing: Boolean, error: String?, isLive: Boolean, onClick: () -> Unit) {
    val showFailed = !isSyncing && error != null
    val showSynced = !isSyncing && !showFailed && isLive

    val labelText = when {
        isSyncing -> "SYNCING"
        showFailed -> "FAILED"
        showSynced -> "SYNCED"
        else -> "SYNC"
    }
    val labelColor = when {
        showFailed -> MaterialTheme.colorScheme.error
        showSynced -> MaterialTheme.colorScheme.primary
        isSyncing -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.primary
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(enabled = !isSyncing, onClickLabel = "get new rates", role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Box(
            modifier = Modifier.size(18.dp),
            contentAlignment = Alignment.Center
        ) {
            if (isSyncing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    strokeWidth = 2.dp
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = null,
                    tint = labelColor,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = labelText,
            style = Typography.labelSmall,
            fontSize = textSize(12f, most = 1.3f),
            color = labelColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.widthIn(min = 54.dp)
        )
    }
}

/**
 * One side of the conversion. A tap opens the picker. With [onCopy], a tap on the number (or holding it) copies it instead,
 * and every change of [copied] says so for a moment.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CurrencyBlock(
    rateItem: RateItem?,
    amount: String,
    isOutput: Boolean,
    isLandscape: Boolean = false,
    metalWeightUnit: MetalWeightUnit = MetalWeightUnit.OUNCE,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onCopy: (() -> Unit)? = null,
    copied: Int = 0
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val hPad = (screenWidthDp * 0.04f).dp.coerceIn(12.dp, 24.dp)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(if (isLandscape) 16.dp else 24.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClickLabel = "change the currency", role = Role.Button, onClick = onClick)
    ) {
        val isTight = maxHeight < 100.dp
        val vPad = if (isTight) 8.dp else if (isLandscape) 12.dp else 16.dp
        val height = (maxHeight - vPad * 2).value
        // With big text on the phone, or on a very small one, the names get more of the block
        val headerShare = if (isTight || LocalDensity.current.fontScale > 1.1f) 0.5f else 0.4f
        val headerHeight = height * headerShare
        val iconSize = (height * 0.35f).coerceIn(24f, 48f).coerceAtMost(headerHeight)
        var titleSize = (iconSize * 0.5f).coerceIn(16f, 24f)
        var subtitleSize = (iconSize * 0.35f).coerceIn(10f, 14f)
        // How much bigger the names can be and still fit. Below 1 they have to be smaller.
        val room = headerHeight / ((titleSize + subtitleSize) * 1.3f)
        if (room < 1f) {
            titleSize *= room
            subtitleSize *= room
        }
        val most = room.coerceAtLeast(1f)

        Column(modifier = Modifier.fillMaxSize().padding(horizontal = hPad, vertical = vPad)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().weight(headerShare)
            ) {
                CurrencyIcon(rateItem, iconSize.dp, corner = 6.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = rateItem?.code ?: "---",
                        style = Typography.titleLarge,
                        fontSize = textSize(titleSize, most),
                        lineHeight = 1.3.em,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = rateItem?.name ?: "Select currency",
                            style = Typography.labelSmall,
                            fontSize = textSize(subtitleSize, most),
                            lineHeight = 1.3.em,
                            color = muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (rateItem != null) {
                            Spacer(modifier = Modifier.width(6.dp))
                            val color = typeColor(rateItem.type)
                            Text(
                                text = when (rateItem.type) {
                                    RateType.CRYPTO -> "CRYPTO"
                                    RateType.METAL -> "METAL · ${metalWeightUnit.label.lowercase()}"
                                    RateType.FIAT -> "FIAT"
                                },
                                style = Typography.labelSmall,
                                fontSize = textSize((subtitleSize * 0.8f).coerceIn(8f, 12f), most),
                                lineHeight = 1.2.em,
                                color = color,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(color.copy(alpha = 0.15f))
                                    .padding(horizontal = 6.dp, vertical = if (room < 1f) 0.dp else 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "▼",
                    fontSize = textSize((iconSize * 0.5f).coerceIn(14f, 24f)),
                    color = muted,
                    modifier = Modifier.clearAndSetSemantics { }
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f - headerShare)
                    .padding(top = 4.dp)
                    .then(
                        if (onCopy == null) Modifier
                        else Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .combinedClickable(
                                onClickLabel = "copy the result",
                                role = Role.Button,
                                onLongClick = onCopy,
                                onClick = onCopy
                            )
                    ),
                contentAlignment = Alignment.BottomStart
            ) {
                AmountText(
                    amount = amount,
                    color = if (isOutput) muted else MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(end = if (onCopy == null) 0.dp else 28.dp)
                )
                if (onCopy != null) CopyMark(copied, Modifier.align(Alignment.BottomEnd))
            }
        }
    }
}

/** The number, as big as fits. A long one gets smaller: with its first digits cut off, it would look like another number. */
@Composable
private fun AmountText(amount: String, color: Color, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.BottomStart) {
        val biggest = (maxHeight.value * 0.85f).coerceIn(28f, 90f).coerceAtMost(maxHeight.value * 0.95f).dp
        val density = LocalDensity.current
        // em instead of sp, so that the width follows the size exactly
        val style = Typography.displayLarge.copy(fontSize = with(density) { biggest.toSp() }, lineHeight = 1.15.em, letterSpacing = (-0.03).em)
        val measurer = rememberTextMeasurer()
        val room = constraints.maxWidth

        AnimatedContent(
            targetState = amount,
            transitionSpec = {
                slideInVertically(animationSpec = tween(150)) { height -> height } togetherWith
                        slideOutVertically(animationSpec = tween(150)) { height -> -height }
            },
            contentAlignment = Alignment.BottomStart,
            label = "AmountAnim"
        ) { shown ->
            val size = remember(shown, style, room) {
                val width = measurer.measure(shown, style, softWrap = false, maxLines = 1).size.width
                // in dp: with big text on the phone, half the sp is not half the size
                with(density) { (if (width > room) biggest * (room * 0.99f / width) else biggest).toSp() }
            }
            Text(
                text = shown,
                style = style,
                fontSize = size,
                color = color,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** Shows that the number can be copied, and says COPIED for a moment after it was. */
@Composable
private fun CopyMark(copied: Int, modifier: Modifier = Modifier) {
    var justCopied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied > 0) {
            justCopied = true
            delay(1600)
            justCopied = false
        }
    }
    Box(modifier = modifier.padding(bottom = 4.dp), contentAlignment = Alignment.BottomEnd) {
        if (justCopied) {
            val color = MaterialTheme.colorScheme.primary
            Text(
                text = "COPIED",
                style = Typography.labelSmall,
                fontSize = textSize(12f, most = 1.3f),
                color = color,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .background(color.copy(alpha = 0.15f))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite }
            )
        } else {
            Icon(
                painter = painterResource(R.drawable.ic_copy),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun Numpad(isLandscape: Boolean = false, modifier: Modifier = Modifier, onKeyPress: (String) -> Unit) {
    val keys = listOf(
        "1", "2", "3",
        "4", "5", "6",
        "7", "8", "9",
        ".", "0", KEY_DELETE
    )

    val configuration = LocalConfiguration.current
    val screenHeightDp = configuration.screenHeightDp
    val spacing = if (isLandscape) 8.dp else (screenHeightDp * 0.015f).dp.coerceIn(8.dp, 16.dp)

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(spacing)
    ) {
        for (row in keys.chunked(3)) {
            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(spacing)
            ) {
                for (key in row) {
                    NumpadKey(
                        key = key,
                        isLandscape = isLandscape,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = { onKeyPress(key) },
                        onHold = if (key == KEY_DELETE) ({ onKeyPress(KEY_CLEAR) }) else null
                    )
                }
            }
        }
    }
}

/** [onHold] is for the delete key: holding it clears the amount. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NumpadKey(key: String, isLandscape: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit, onHold: (() -> Unit)? = null) {
    val isDelete = key == KEY_DELETE
    val haptic = LocalHapticFeedback.current

    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(if (isLandscape) 16.dp else 20.dp))
            .background(MaterialTheme.colorScheme.surface)
            .combinedClickable(
                role = Role.Button,
                onLongClickLabel = if (onHold == null) null else "clear the amount",
                onLongClick = onHold?.let { hold ->
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        hold()
                    }
                },
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        val size = (maxHeight.value * 0.35f).coerceIn(16f, 48f)
        Text(
            text = if (isDelete) "⌫" else key,
            fontSize = textSize(if (isDelete) size * 0.8f else size, most = 1.4f),
            color = if (isDelete) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
            fontFamily = SpaceGrotesk,
            fontWeight = FontWeight.Normal,
            modifier = when (key) {
                KEY_DELETE -> Modifier.semantics { contentDescription = "Delete the last digit" }
                "." -> Modifier.semantics { contentDescription = "Decimal point" }
                else -> Modifier
            }
        )
    }
}
