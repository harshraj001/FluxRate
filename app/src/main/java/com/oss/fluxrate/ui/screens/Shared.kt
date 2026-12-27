package com.oss.fluxrate.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.oss.fluxrate.data.repository.RateItem
import com.oss.fluxrate.data.repository.RateType
import com.oss.fluxrate.ui.theme.MetalGold
import com.oss.fluxrate.ui.theme.MetalGoldLight
import com.oss.fluxrate.ui.theme.SpaceGrotesk
import com.oss.fluxrate.ui.theme.TextMainLight
import com.oss.fluxrate.ui.util.FlagMapper

@Composable
internal fun isLightTheme(): Boolean = MaterialTheme.colorScheme.background.luminance() > 0.5f

/**
 * A text size that grows with the text size of the phone, but at most [most] times.
 * For places that have only so much room, where bigger text would be cut off.
 */
@Composable
internal fun textSize(size: Float, most: Float = 1f): TextUnit =
    with(LocalDensity.current) { (size * fontScale.coerceAtMost(most)).dp.toSp() }

@Composable
internal fun typeColor(type: RateType): Color = when (type) {
    RateType.CRYPTO -> MaterialTheme.colorScheme.secondary
    RateType.METAL -> if (isLightTheme()) MetalGoldLight else MetalGold
    RateType.FIAT -> MaterialTheme.colorScheme.primary
}

private val METALS = mapOf(
    "XAU" to ("Au" to Color(0xFFF2C230)),
    "XAG" to ("Ag" to Color(0xFFC4C8CE)),
    "XPT" to ("Pt" to Color(0xFFD9DCE1)),
    "XPD" to ("Pd" to Color(0xFFCFC9C0))
)

/** The flag, coin or metal, or the first letter if there is no picture. The code is always next to it, so TalkBack skips it. */
@Composable
internal fun CurrencyIcon(rate: RateItem?, size: Dp, corner: Dp = 8.dp) {
    val metal = METALS[rate?.code]
    val picture = if (metal != null || rate == null) 0 else FlagMapper.getFlagResId(rate.code)
    val shape = Modifier.size(size).clip(RoundedCornerShape(corner))
    if (metal != null) {
        val (symbol, color) = metal
        Box(Modifier.size(size).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
            Text(symbol, color = TextMainLight, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = textSize(size.value * 0.42f), lineHeight = 1.2.em)
        }
    } else if (picture != 0) {
        Image(painterResource(picture), contentDescription = null, modifier = shape, contentScale = ContentScale.Crop)
    } else {
        val color = typeColor(rate?.type ?: RateType.FIAT)
        Box(shape.background(color.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
            Text(
                text = rate?.code?.take(1) ?: "?",
                color = color,
                fontWeight = FontWeight.Bold,
                fontSize = textSize(size.value * 0.5f),
                lineHeight = 1.2.em
            )
        }
    }
}

/** A sheet is its own window and follows the theme of the phone. The clock and battery have to follow the theme of the app. */
@Composable
internal fun SheetSystemBars() {
    val view = LocalView.current
    val light = isLightTheme()
    SideEffect {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = light
            isAppearanceLightNavigationBars = light
        }
    }
}
