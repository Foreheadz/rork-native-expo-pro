package com.rork.foreheadz.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rork.foreheadz.services.Haptics
import com.rork.foreheadz.services.TvDisplayMonitor
import com.rork.foreheadz.ui.theme.Palette
import com.rork.foreheadz.ui.theme.rounded

/**
 * Slim "Stream to TV" row under the Play button on setup screens: opens the phone's
 * Cast / Smart View screen. Turns green and names the TV while connected.
 */
@Composable
fun StreamToTvRow(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val connected = rememberTvConnected()
    val deviceName by TvDisplayMonitor.deviceName.collectAsStateWithLifecycle()
    val pulse by rememberInfiniteTransition(label = "tvRow").animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "tvPulse",
    )
    val shape = RoundedCornerShape(14.dp)
    val fill by animateColorAsState(
        if (connected) Palette.Emerald.copy(alpha = 0.1f) else Color.White.copy(alpha = 0.05f),
        label = "tvRowFill",
    )
    val stroke by animateColorAsState(
        if (connected) Palette.Emerald.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.12f),
        label = "tvRowStroke",
    )
    val label = if (connected) {
        deviceName?.let { "Streaming to $it" } ?: "Streaming to TV"
    } else {
        "Stream to TV"
    }

    Column(
        modifier
            .fillMaxWidth()
            .semantics { contentDescription = if (connected) "Streaming to TV. Open cast settings" else "Stream to TV" }
            .clip(shape)
            .background(fill, shape)
            .border(1.dp, stroke, shape)
            .pressable {
                Haptics.tap()
                openCastSettings(context)
            }
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(
                if (connected) Icons.Filled.Tv else Icons.Filled.Cast,
                contentDescription = null,
                tint = if (connected) Palette.Emerald else Color.White.copy(alpha = 0.75f),
                modifier = Modifier
                    .size(18.dp)
                    .graphicsLayer { alpha = if (connected) pulse else 1f },
            )
            Text(
                label,
                style = rounded(14f, FontWeight.Bold),
                color = if (connected) Palette.Emerald else Color.White.copy(alpha = 0.85f),
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.3f),
                modifier = Modifier.size(14.dp),
            )
        }
        if (!connected) {
            Text(
                "Play on a TV so the whole room can see",
                style = rounded(12f, FontWeight.Medium),
                color = Color.White.copy(alpha = 0.4f),
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}
