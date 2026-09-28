package com.rork.foreheadz.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.rork.foreheadz.model.BackgroundMood
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private class Seed(val x: Float, val speed: Float, val offset: Float, val size: Float)

/** Deep gradient backdrop with drifting particles and a mood-tinted glow. */
@Composable
fun GameBackground(modifier: Modifier = Modifier, mood: BackgroundMood = BackgroundMood.Normal) {
    val spec = tween<Color>(800)
    val c0 by animateColorAsState(mood.colors[0], spec, label = "bg0")
    val c1 by animateColorAsState(mood.colors[1], spec, label = "bg1")
    val c2 by animateColorAsState(mood.colors[2], spec, label = "bg2")
    val glow by animateColorAsState(mood.glow, spec, label = "glow")
    val seeds = remember {
        List(26) { Seed(Random.nextFloat(), 0.04f + Random.nextFloat() * 0.08f, Random.nextFloat(), 1.5f + Random.nextFloat() * 2f) }
    }
    val time = rememberFrameTime()

    Canvas(modifier.fillMaxSize()) {
        drawRect(Brush.linearGradient(listOf(c0, c1, c2), start = Offset.Zero, end = Offset(size.width, size.height)))
        drawRect(
            Brush.radialGradient(
                colors = listOf(glow.copy(alpha = 0.22f), Color.Transparent),
                center = Offset(size.width / 2, 0f),
                radius = 420.dp.toPx(),
            ),
        )
        val t = time.value
        for (seed in seeds) {
            val progress = (t * seed.speed + seed.offset) % 1f
            val y = size.height * (1 - progress)
            val x = size.width * seed.x + sin(t * 0.6f + seed.offset * 10f) * 10.dp.toPx()
            val alpha = sin(progress * PI.toFloat()) * 0.55f
            drawCircle(glow.copy(alpha = alpha.coerceIn(0f, 1f)), radius = seed.size.dp.toPx() / 2, center = Offset(x, y))
        }
    }
}
