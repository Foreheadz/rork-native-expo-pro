@file:OptIn(ExperimentalTextApi::class)

package com.rork.foreheadz.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.rork.foreheadz.R

/** Builds an opaque color from a 0xRRGGBB value, optionally with alpha. */
fun hex(value: Long, alpha: Float = 1f): Color = Color(0xFF000000L or value).copy(alpha = alpha)

/** Design tokens mirrored from the iOS app. */
object Palette {
    val Night = hex(0x0F0A1E)
    val IndigoNight = hex(0x1A1035)
    val NavyNight = hex(0x0D1B2A)

    val Pink = hex(0xFF006E)
    val Violet = hex(0x8338EC)
    val Blue = hex(0x3A86FF)
    val Purple = hex(0xA855F7)
    val Indigo = hex(0x6366F1)
    val Amber = hex(0xFBBF24)
    val Coral = hex(0xFB7185)
    val Orange = hex(0xEA580C)
    val Emerald = hex(0x34D399)
    val Red = hex(0xEF4444)
    val TeamPink = hex(0xEC4899)

    val Neon: Brush = Brush.horizontalGradient(listOf(Pink, Violet, Blue))
    val TitleGradient: Brush = Brush.verticalGradient(listOf(Color.White, hex(0xE9D5FF), hex(0xC4B5FD)))
    val GoldGradient: Brush = Brush.horizontalGradient(listOf(hex(0xFCD34D), Color.White, hex(0xFDE047)))
}

private fun nunito(weight: FontWeight): Font = Font(
    R.font.nunito,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

/** Rounded, chunky display family standing in for SF Rounded. */
val Nunito: FontFamily = FontFamily(
    nunito(FontWeight.Medium),
    nunito(FontWeight.SemiBold),
    nunito(FontWeight.Bold),
    nunito(FontWeight.ExtraBold),
    nunito(FontWeight.Black),
)

/** Heavy arcade display text. */
fun display(size: Float, tracking: Float = 0f): TextStyle = TextStyle(
    fontFamily = Nunito,
    fontWeight = FontWeight.Black,
    fontSize = size.sp,
    letterSpacing = tracking.sp,
)

/** Rounded body text at a given weight. */
fun rounded(size: Float, weight: FontWeight = FontWeight.Bold, tracking: Float = 0f): TextStyle = TextStyle(
    fontFamily = Nunito,
    fontWeight = weight,
    fontSize = size.sp,
    letterSpacing = tracking.sp,
)

/** Soft neon glow behind text. Radius is in points like the iOS source. */
fun glow(color: Color, radius: Float, y: Float = 0f): Shadow =
    Shadow(color = color, offset = Offset(0f, y), blurRadius = radius * 2.6f)

private val Scheme = darkColorScheme(
    primary = hex(0xC084FC),
    onPrimary = Color.White,
    background = Palette.Night,
    onBackground = Color.White,
    surface = Palette.IndigoNight,
    onSurface = Color.White,
    surfaceContainerHigh = Palette.IndigoNight,
    onSurfaceVariant = Color.White.copy(alpha = 0.7f),
    error = Palette.Red,
)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val base = Typography()
    val typography = base.copy(
        headlineSmall = base.headlineSmall.copy(fontFamily = Nunito, fontWeight = FontWeight.Black),
        titleLarge = base.titleLarge.copy(fontFamily = Nunito, fontWeight = FontWeight.ExtraBold),
        bodyMedium = base.bodyMedium.copy(fontFamily = Nunito, fontWeight = FontWeight.SemiBold),
        bodyLarge = base.bodyLarge.copy(fontFamily = Nunito, fontWeight = FontWeight.SemiBold),
        labelLarge = base.labelLarge.copy(fontFamily = Nunito, fontWeight = FontWeight.ExtraBold),
    )
    // Very large system text would clip the fixed game layouts, so it stops growing here.
    val density = LocalDensity.current
    val capped = Density(density.density, density.fontScale.coerceAtMost(1.15f))
    CompositionLocalProvider(LocalDensity provides capped) {
        MaterialTheme(colorScheme = Scheme, typography = typography, content = content)
    }
}
