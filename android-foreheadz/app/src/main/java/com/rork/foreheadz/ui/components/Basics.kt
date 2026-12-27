package com.rork.foreheadz.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rork.foreheadz.R
import com.rork.foreheadz.services.Haptics
import com.rork.foreheadz.ui.theme.Palette
import com.rork.foreheadz.ui.theme.display
import com.rork.foreheadz.ui.theme.hex
import com.rork.foreheadz.ui.theme.rounded
import androidx.compose.ui.text.font.FontWeight

/** Seconds since first composition, advanced every frame. Read only inside draw lambdas. */
@Composable
fun rememberFrameTime(): State<Float> {
    val time = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = androidx.compose.runtime.withFrameNanos { it }
        while (true) {
            androidx.compose.runtime.withFrameNanos { time.floatValue = (it - start) / 1_000_000_000f }
        }
    }
    return time
}

/** Soft press-scale feedback for cards and chips. */
fun Modifier.pressable(
    enabled: Boolean = true,
    pressedScale: Float = 0.95f,
    onClick: () -> Unit,
): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 700f),
        label = "press",
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            role = Role.Button,
            onClick = onClick,
        )
}

/** Colors for the chunky arcade button. */
data class ArcadeStyle(val top: Color, val bottom: Color, val lip: Color, val glow: Color) {
    companion object {
        val Purple = ArcadeStyle(Palette.Purple, hex(0x4F46E5), hex(0x3730A3), Palette.Purple)
        val Coral = ArcadeStyle(Palette.Coral, Palette.Orange, hex(0x9A3412), Palette.Coral)
        val Disabled = ArcadeStyle(hex(0x6B7280), hex(0x4B5563), hex(0x374151), Color.Transparent)
    }
}

/** Chunky arcade button with glow and a pressed "lip". */
@Composable
fun ArcadeButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ArcadeStyle = ArcadeStyle.Purple,
    icon: ImageVector? = null,
    height: Dp = 58.dp,
    enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = 800f), label = "arcade")
    val s = if (enabled) style else ArcadeStyle.Disabled
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height + 4.dp)
            .graphicsLayer {
                val scale = 1f - 0.03f * press
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.55f
            }
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(height)
                .offset(y = 4.dp - 3.dp * press)
                .background(s.lip, shape),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .offset(y = 3.dp * press)
                .then(
                    if (s.glow.alpha > 0f) {
                        Modifier.shadow(elevation = 18.dp - 8.dp * press, shape = shape, ambientColor = s.glow, spotColor = s.glow)
                    } else Modifier,
                )
                .background(Brush.verticalGradient(listOf(s.top, s.bottom)), shape)
                .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.Transparent)), shape),
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                leading?.invoke()
                if (icon != null) {
                    Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                }
                if (icon != null || leading != null) Box(Modifier.width(8.dp))
                // Shrink long labels (e.g. "Add to My Foreheadz") to fit instead of
                // ellipsizing them when the button is narrow or the font scale is large.
                var textScale by remember(text) { mutableFloatStateOf(1f) }
                Text(
                    text = text.uppercase(),
                    color = Color.White,
                    style = display(18f, 2.5f).copy(
                        fontSize = (18f * textScale).sp,
                        letterSpacing = (2.5f * textScale).sp,
                        shadow = Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 2f), 4f),
                    ),
                    maxLines = 1,
                    softWrap = false,
                    onTextLayout = { layout ->
                        if (layout.hasVisualOverflow && textScale > 0.55f) {
                            textScale = (textScale * 0.92f).coerceAtLeast(0.55f)
                        }
                    },
                )
            }
        }
    }
}

/** Height scale (0.78–1.2) shared by logo sizing and section spacing so screens fill small and large phones alike. */
@Composable
fun screenHeightScale(): Float {
    val density = LocalDensity.current
    val bars = WindowInsets.systemBars.getTop(density) + WindowInsets.systemBars.getBottom(density)
    val height = LocalConfiguration.current.screenHeightDp - with(density) { bars.toDp().value }
    return (height / 780f).coerceIn(0.78f, 1.2f)
}

/** Logo size matching the home screen's HomeMetrics scale so every screen shows the same logo. */
@Composable
fun homeLogoSize(): Dp = 128.dp * screenHeightScale()

/** Floating logo with pulsing halo. */
@Composable
fun FloatingLogo(modifier: Modifier = Modifier, size: Dp = 116.dp, glow: Color = Palette.Purple) {
    val transition = rememberInfiniteTransition(label = "logo")
    val float by transition.animateFloat(-8f, 4f, infiniteRepeatable(tween(3000), RepeatMode.Reverse), label = "float")
    val pulse by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(2000), RepeatMode.Reverse), label = "pulse")
    val shape = RoundedCornerShape(size * 0.24f)
    Box(
        modifier = modifier
            .size(size * 1.7f)
            .graphicsLayer { translationY = float * density },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(size * 1.7f)
                .graphicsLayer {
                    val scale = 0.95f + 0.15f * pulse
                    scaleX = scale
                    scaleY = scale
                    alpha = 0.5f + 0.45f * pulse
                }
                .drawBehind {
                    drawCircle(Brush.radialGradient(listOf(glow.copy(alpha = 0.55f), Color.Transparent), radius = size.toPx() * 0.85f))
                },
        )
        Image(
            painter = painterResource(R.drawable.logo),
            contentDescription = "Foreheadz logo",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .shadow(24.dp, shape, ambientColor = glow, spotColor = glow)
                .clip(shape)
                .border(2.dp, glow.copy(alpha = 0.6f), shape),
        )
    }
}

/** Pill with a subtle border, used for header stats. */
@Composable
fun StatPill(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, tint: Color = Color.White) {
    Row(
        modifier = modifier
            .background(tint.copy(alpha = 0.1f), CircleShape)
            .border(1.dp, tint.copy(alpha = 0.25f), CircleShape)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
            Box(Modifier.width(6.dp))
        }
        Text(text, color = tint, style = rounded(13f, FontWeight.ExtraBold))
    }
}

/** Number that rolls when it changes. */
@Composable
fun RollingNumber(value: Int, style: TextStyle, color: Color, modifier: Modifier = Modifier, prefix: String = "", suffix: String = "") {
    AnimatedContent(
        targetState = value,
        transitionSpec = {
            val up = targetState > initialState
            (slideInVertically { if (up) it else -it } + fadeIn()) togetherWith (slideOutVertically { if (up) -it else it } + fadeOut())
        },
        label = "rolling",
        modifier = modifier,
    ) { number ->
        Text("$prefix$number$suffix", style = style, color = color, maxLines = 1)
    }
}

/** Circular translucent close/back button with a 44dp touch target. */
@Composable
fun CircleIconButton(onClick: () -> Unit, modifier: Modifier = Modifier, back: Boolean = false) {
    Box(
        modifier = modifier
            .size(44.dp)
            .pressable {
                Haptics.tap()
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(36.dp)
                .background(Color.White.copy(alpha = 0.08f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (back) Icons.AutoMirrored.Filled.ArrowBack else Icons.Filled.Close,
                contentDescription = if (back) "Back" else "Quit",
                tint = Color.White.copy(alpha = 0.75f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
