package com.rork.foreheadz.ui.components

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rork.foreheadz.services.Haptics
import com.rork.foreheadz.ui.theme.Palette
import com.rork.foreheadz.ui.theme.hex
import com.rork.foreheadz.ui.theme.rounded

/**
 * Soft glow drawn only outside a rounded tile. An elevation shadow would show through
 * the translucent fill as a dark box behind the text. Below Android 9 there is no glow.
 */
private fun Modifier.outerGlow(color: Color, corner: Dp, radius: Dp): Modifier = drawBehind {
    val r = corner.toPx()
    val outline = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(r))) }
    val paint = Paint().apply {
        asFrameworkPaint().apply {
            this.color = android.graphics.Color.TRANSPARENT
            setShadowLayer(radius.toPx(), 0f, 0f, color.toArgb())
        }
    }
    clipPath(outline, ClipOp.Difference) {
        drawIntoCanvas { it.drawRoundRect(0f, 0f, size.width, size.height, r, r, paint) }
    }
}

private enum class TileState { Idle, Correct, Wrong, Dimmed }

/** 2×2 multiple-choice answers with A/B/C/D badges. */
@Composable
fun AnswerGrid(
    options: List<String>,
    correctName: String?,
    selected: String?,
    disabled: Boolean,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    tileHeight: Dp = 64.dp,
) {
    val labels = listOf("A", "B", "C", "D")
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        options.chunked(2).forEachIndexed { rowIndex, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEachIndexed { col, option ->
                    val index = rowIndex * 2 + col
                    val state = when {
                        correctName == null || (selected == null && !disabled) -> TileState.Idle
                        option == correctName && selected != null -> TileState.Correct
                        option == selected -> TileState.Wrong
                        selected == null -> TileState.Idle
                        else -> TileState.Dimmed
                    }
                    AnswerTile(
                        label = labels[index % 4],
                        text = option,
                        state = state,
                        height = tileHeight,
                        enabled = !disabled,
                        onClick = {
                            Haptics.tap()
                            onSelect(option)
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun AnswerTile(
    label: String,
    text: String,
    state: TileState,
    height: Dp,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val textSize = if (height > 76.dp) 19f else 15f
    val tint by animateColorAsState(
        when (state) {
            TileState.Idle, TileState.Dimmed -> Palette.Indigo
            TileState.Correct -> Palette.Emerald
            TileState.Wrong -> Palette.Red
        },
        tween(200),
        label = "tileTint",
    )
    val idle = state == TileState.Idle
    val alpha by animateFloatAsState(if (state == TileState.Dimmed) 0.4f else 1f, tween(200), label = "tileAlpha")
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = modifier
            .heightIn(min = height)
            .graphicsLayer { this.alpha = alpha }
            .pressable(enabled = enabled, onClick = onClick)
            .background(
                Brush.linearGradient(listOf(tint.copy(alpha = if (idle) 0.16f else 0.35f), tint.copy(alpha = if (idle) 0.08f else 0.2f))),
                shape,
            )
            .border(if (idle) 1.dp else 2.dp, tint.copy(alpha = if (idle) 0.3f else 0.8f), shape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(26.dp)
                .background(tint.copy(alpha = if (idle) 0.35f else 0.8f), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(label, style = rounded(12f, FontWeight.Black), color = if (idle) hex(0xA5B4FC) else Color.White)
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text,
            style = rounded(textSize, FontWeight.Bold),
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            lineHeight = rounded(textSize).fontSize * 1.15f,
        )
    }
}

/** Four hint slots that flip open as time passes (or stay blurred in Gauntlet). */
@Composable
fun HintGrid(hints: List<String>, revealed: Int, modifier: Modifier = Modifier, blurred: Boolean = false, tileHeight: Dp = 66.dp) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        hints.take(4).chunked(2).forEachIndexed { rowIndex, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEachIndexed { col, hint ->
                    val index = rowIndex * 2 + col
                    HintTile(hint, isRevealed = !blurred && index < revealed, isBlurred = blurred, height = tileHeight, modifier = Modifier.weight(1f))
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun HintTile(hint: String, isRevealed: Boolean, isBlurred: Boolean, height: Dp, modifier: Modifier = Modifier) {
    val textSize = if (height > 76.dp) 17f else 13f
    val scale by animateFloatAsState(if (isRevealed) 1f else 0.98f, spring(dampingRatio = 0.55f, stiffness = 300f), label = "hint")
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .height(height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(if (isRevealed) Modifier.outerGlow(Palette.Amber.copy(alpha = 0.18f), 18.dp, 12.dp) else Modifier)
            .background(
                if (isRevealed) {
                    Brush.linearGradient(listOf(hex(0xF59E0B, 0.2f), hex(0xD97706, 0.1f)))
                } else Brush.linearGradient(listOf(Color.White.copy(alpha = 0.05f), Color.White.copy(alpha = 0.05f))),
                shape,
            )
            .border(1.dp, if (isRevealed) Palette.Amber.copy(alpha = 0.4f) else Color.White.copy(alpha = 0.06f), shape)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = isRevealed,
            transitionSpec = { (scaleIn(initialScale = 0.7f) + fadeIn()) togetherWith fadeOut() },
            label = "hintReveal",
        ) { open ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                when {
                    open -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Filled.Lightbulb, null, tint = Palette.Amber, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.height(3.dp))
                        Text(
                            hint,
                            style = rounded(textSize, FontWeight.Bold),
                            color = hex(0xFEF3C7),
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = rounded(textSize).fontSize * 1.1f,
                        )
                    }
                    isBlurred -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Outlined.Lightbulb, null, tint = Color.White.copy(alpha = 0.15f), modifier = Modifier.size(14.dp))
                        Spacer(Modifier.height(3.dp))
                        // Blur is only supported on Android 12+; older devices get a scrambled line instead.
                        val canBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                        Text(
                            if (canBlur) hint else hint.map { if (it == ' ') ' ' else '•' }.joinToString(""),
                            style = rounded(13f, FontWeight.Bold),
                            color = Color.White.copy(alpha = if (canBlur) 0.6f else 0.2f),
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = if (canBlur) Modifier.blur(5.dp) else Modifier,
                        )
                    }
                    else -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Lightbulb, null, tint = Color.White.copy(alpha = 0.2f), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("???", style = rounded(14f, FontWeight.Bold), color = Color.White.copy(alpha = 0.2f))
                    }
                }
            }
        }
    }
}

/** Draining timer bar that shifts green → amber → red. */
@Composable
fun TimerBar(timeLeft: Int, totalTime: Int, modifier: Modifier = Modifier) {
    val target = (timeLeft.toFloat() / totalTime.coerceAtLeast(1)).coerceIn(0f, 1f)
    val fraction by animateFloatAsState(target, tween(1000, easing = androidx.compose.animation.core.LinearEasing), label = "timer")
    val colors = when {
        target > 0.6f -> listOf(Palette.Emerald, hex(0x10B981))
        target > 0.3f -> listOf(Palette.Amber, hex(0xF97316))
        else -> listOf(hex(0xF87171), Palette.Red)
    }
    val start by animateColorAsState(colors[0], tween(400), label = "t0")
    val end by animateColorAsState(colors[1], tween(400), label = "t1")
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .weight(1f)
                .height(10.dp)
                .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(50)),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(fraction)
                    .height(10.dp)
                    .shadow(8.dp, RoundedCornerShape(50), ambientColor = end, spotColor = end)
                    .background(Brush.horizontalGradient(listOf(start, end)), RoundedCornerShape(50)),
            )
        }
        Spacer(Modifier.width(10.dp))
        RollingNumber(
            value = timeLeft,
            style = rounded(18f, FontWeight.Black),
            color = if (target <= 0.3f) hex(0xF87171) else Color.White,
            modifier = Modifier.width(30.dp).padding(start = 2.dp),
        )
    }
}
