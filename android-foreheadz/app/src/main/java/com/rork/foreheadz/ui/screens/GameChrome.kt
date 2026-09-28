package com.rork.foreheadz.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rork.foreheadz.ui.components.pressable
import com.rork.foreheadz.ui.theme.Palette
import com.rork.foreheadz.ui.theme.rounded

/** Horizontal jitter that fires each time [trigger] changes while [active]. */
@Composable
fun Modifier.shake(trigger: Int, active: Boolean): Modifier {
    val offset = remember { Animatable(0f) }
    LaunchedEffect(trigger) {
        if (!active) return@LaunchedEffect
        offset.animateTo(
            0f,
            keyframes {
                durationMillis = 400
                3f at 50
                -3f at 100
                3f at 150
                -3f at 200
                2f at 250
                -2f at 300
                1f at 350
            },
        )
    }
    return this.graphicsLayer { translationX = offset.value * density }
}

/** "Quit this game?" confirmation, the Android twin of the iOS confirmation dialog. */
@Composable
fun QuitDialog(title: String, onQuit: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.IndigoNight,
        title = { Text(title, style = rounded(20f, FontWeight.Black), color = Color.White) },
        text = { Text("Your progress in this game will be lost.", style = rounded(14f, FontWeight.Medium), color = Color.White.copy(alpha = 0.6f)) },
        confirmButton = {
            TextButton(onClick = onQuit) { Text("Quit", style = rounded(15f, FontWeight.ExtraBold), color = Palette.Red) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Keep Playing", style = rounded(15f, FontWeight.ExtraBold), color = Color.White) }
        },
    )
}

/** Text-only "Home" link under the big game-over buttons. */
@Composable
fun HomeLink(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Text(
        "Home",
        style = rounded(15f, FontWeight.Bold),
        color = Color.White.copy(alpha = 0.6f),
        modifier = modifier
            .heightIn(min = 44.dp)
            .pressable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 12.dp),
    )
}

/** Gentle breathing scale for trophies and crowns. */
@Composable
fun rememberBounce(): Float {
    val value by rememberInfiniteTransition(label = "bounce").animateFloat(
        0.94f, 1.06f, infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Reverse), label = "bounceValue",
    )
    return value
}

/** Two-column team scoreboard; the active team is highlighted. */
@Composable
fun Scoreboard(teams: List<String>, scores: List<Int>, colors: List<Color>, activeTeam: Int, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        teams.forEachIndexed { index, name ->
            val active = index == activeTeam
            val shape = RoundedCornerShape(18.dp)
            androidx.compose.foundation.layout.Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .background(colors[index].copy(alpha = if (active) 0.18f else 0.06f), shape)
                    .border(1.5.dp, colors[index].copy(alpha = if (active) 0.7f else 0.2f), shape)
                    .padding(vertical = 14.dp, horizontal = 8.dp),
            ) {
                Text(name, style = rounded(13f, FontWeight.ExtraBold), color = colors[index], maxLines = 1)
                com.rork.foreheadz.ui.components.RollingNumber(
                    value = scores[index],
                    style = com.rork.foreheadz.ui.theme.display(28f),
                    color = Color.White,
                )
            }
        }
    }
}
