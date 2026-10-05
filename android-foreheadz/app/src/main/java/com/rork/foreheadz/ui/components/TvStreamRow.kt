package com.rork.foreheadz.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rork.foreheadz.services.Haptics
import com.rork.foreheadz.services.TvDisplayMonitor
import com.rork.foreheadz.ui.theme.Palette
import com.rork.foreheadz.ui.theme.rounded

/**
 * Slim "Stream to TV" pill under the Play button on both setup screens. Reads "Stream to TV"
 * normally and turns green with the receiver's name while casting.
 */
@Composable
fun TvStreamRow(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val connected = rememberTvConnected()
    val deviceName by TvDisplayMonitor.deviceName.collectAsStateWithLifecycle()
    val fill by animateColorAsState(
        if (connected) Palette.Emerald.copy(alpha = 0.1f) else Color.White.copy(alpha = 0.05f),
        label = "streamFill",
    )
    val stroke by animateColorAsState(
        if (connected) Palette.Emerald.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.1f),
        label = "streamStroke",
    )

    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 46.dp)
                .pressable { Haptics.tap(); openCastSettings(context) }
                .background(fill, RoundedCornerShape(16.dp))
                .border(1.dp, stroke, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                if (connected) Icons.Filled.Tv else Icons.Filled.Cast,
                contentDescription = null,
                tint = if (connected) Palette.Emerald else Color.White.copy(alpha = 0.7f),
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.size(10.dp))
            Text(
                when {
                    !connected -> "Stream to TV"
                    deviceName != null -> "Streaming to $deviceName"
                    else -> "Streaming to TV"
                },
                style = rounded(14f, FontWeight.ExtraBold),
                color = if (connected) Palette.Emerald else Color.White.copy(alpha = 0.85f),
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.35f),
                modifier = Modifier.size(16.dp),
            )
        }
        AnimatedVisibility(visible = !connected, enter = fadeIn(), exit = fadeOut()) {
            Text(
                "Play on a TV so the whole room can see",
                style = rounded(11f, FontWeight.Medium),
                color = Color.White.copy(alpha = 0.35f),
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}
