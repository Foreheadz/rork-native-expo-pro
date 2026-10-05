package com.rork.foreheadz.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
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
import kotlinx.coroutines.delay

/** True while the phone is casting or mirroring to a TV (see [TvDisplayMonitor]). */
@Composable
fun rememberTvConnected(): Boolean {
    val connected by TvDisplayMonitor.isConnected.collectAsStateWithLifecycle()
    return connected
}

/** Corner cast icon for Home: opens Google Cast / Smart View and shows an ON TV badge while connected. */
@Composable
fun TvCastButton(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val connected = rememberTvConnected()
    val tint by animateColorAsState(if (connected) Palette.Emerald else Color.White.copy(alpha = 0.8f), label = "castTint")
    val fill by animateColorAsState(
        if (connected) Palette.Emerald.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.07f),
        label = "castFill",
    )
    val stroke by animateColorAsState(
        if (connected) Palette.Emerald.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.12f),
        label = "castStroke",
    )

    Row(
        modifier
            .semantics { contentDescription = if (connected) "Connected to TV. Open cast settings" else "Play on TV" }
            .shadow(if (connected) 12.dp else 0.dp, CircleShape, ambientColor = Palette.Emerald, spotColor = Palette.Emerald)
            .background(fill, CircleShape)
            .border(1.dp, stroke, CircleShape)
            .pressable {
                Haptics.tap()
                openCastSettings(context)
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedVisibility(
            visible = connected,
            enter = expandHorizontally() + fadeIn(),
            exit = shrinkHorizontally() + fadeOut(),
        ) {
            Text(
                "ON TV",
                style = rounded(11f, FontWeight.Black, 1.2f),
                color = Palette.Emerald,
                modifier = Modifier.padding(start = 14.dp),
            )
        }
        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
            Icon(
                if (connected) Icons.Filled.CastConnected else Icons.Filled.Cast,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** App-wide "Switched to TV mode" pill that slides in from the top each time a TV connects. */
@Composable
fun TvModeToast() {
    val connectCount by TvDisplayMonitor.connectCount.collectAsStateWithLifecycle()
    val connected by TvDisplayMonitor.isConnected.collectAsStateWithLifecycle()
    val deviceName by TvDisplayMonitor.deviceName.collectAsStateWithLifecycle()
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(connectCount) {
        if (connectCount == 0) return@LaunchedEffect
        Haptics.success()
        delay(500)
        visible = true
        delay(3500)
        visible = false
    }
    LaunchedEffect(connected) { if (!connected) visible = false }

    Box(Modifier.fillMaxSize().safeDrawingPadding().padding(top = 8.dp), contentAlignment = Alignment.TopCenter) {
        AnimatedVisibility(
            visible,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
        ) {
            Row(
                Modifier
                    .shadow(16.dp, CircleShape, ambientColor = Palette.Emerald, spotColor = Palette.Emerald)
                    .background(Palette.IndigoNight.copy(alpha = 0.95f), CircleShape)
                    .border(1.dp, Palette.Emerald.copy(alpha = 0.5f), CircleShape)
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Tv, null, tint = Palette.Emerald, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("SWITCHED TO TV MODE", style = rounded(11f, FontWeight.Black, 1.4f), color = Palette.Emerald)
                    deviceName?.let {
                        Text(it, style = rounded(13f, FontWeight.Bold), color = Color.White.copy(alpha = 0.85f), maxLines = 1)
                    }
                }
            }
        }
    }
}
