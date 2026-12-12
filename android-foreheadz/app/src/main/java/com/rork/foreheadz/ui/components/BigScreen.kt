package com.rork.foreheadz.ui.components

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rork.foreheadz.services.Haptics
import com.rork.foreheadz.services.OrientationController
import com.rork.foreheadz.ui.theme.Palette
import com.rork.foreheadz.ui.theme.rounded
import kotlinx.coroutines.delay

/** True when the screen is wider than tall — the game switches to its big-screen layout. */
@Composable
fun isWideLayout(): Boolean = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

/**
 * Game-screen lifecycle for TV play: keeps the display awake, lets the round rotate sideways,
 * and puts the app back to portrait when the game closes.
 */
@Composable
fun BigScreenEffect() {
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        OrientationController.enterGame()
        onDispose {
            // While a TV is connected, TvDisplayMonitor keeps the window awake; setup screens return to portrait.
            view.keepScreenOn = false
            OrientationController.exitGame()
        }
    }
}

/** Round TV button for the game header: locks the round into the landscape big-screen layout. */
@Composable
fun BigScreenButton(isOn: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(44.dp)
            .semantics { contentDescription = if (isOn) "Exit big-screen mode" else "Play on TV" }
            .pressable {
                Haptics.tap()
                OrientationController.toggleLandscape()
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(36.dp)
                .background(if (isOn) Palette.Amber.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.08f), CircleShape)
                .border(1.dp, if (isOn) Palette.Amber.copy(alpha = 0.55f) else Color.Transparent, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (isOn) Icons.Filled.Tv else Icons.Outlined.Tv,
                contentDescription = null,
                tint = if (isOn) Palette.Amber else Color.White.copy(alpha = 0.75f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/** One-time tip shown the first time a game goes sideways: how to cast the phone to a TV. */
@Composable
fun MirrorTip(isWide: Boolean) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("foreheadz", Context.MODE_PRIVATE) }
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(isWide) {
        if (!isWide || prefs.getBoolean(TIP_KEY, false)) return@LaunchedEffect
        prefs.edit().putBoolean(TIP_KEY, true).apply()
        delay(400)
        visible = true
        delay(8000)
        visible = false
    }

    Box(Modifier.fillMaxSize().safeDrawingPadding().padding(top = 6.dp), contentAlignment = Alignment.TopCenter) {
        AnimatedVisibility(
            visible,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
        ) {
            Row(
                Modifier
                    .widthIn(max = 560.dp)
                    .shadow(16.dp, CircleShape, ambientColor = Palette.Amber, spotColor = Palette.Amber)
                    .background(Palette.IndigoNight.copy(alpha = 0.96f), CircleShape)
                    .border(1.dp, Palette.Amber.copy(alpha = 0.45f), CircleShape)
                    .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f, fill = false)) {
                    Text("PLAYING ON A TV?", style = rounded(10f, FontWeight.Black, 1.5f), color = Palette.Amber)
                    Text(
                        "Quick Settings → Cast / Smart View → pick your TV",
                        style = rounded(13f, FontWeight.Bold),
                        color = Color.White,
                        maxLines = 2,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Row(
                    Modifier
                        .background(Palette.Amber.copy(alpha = 0.2f), CircleShape)
                        .pressable { openCastSettings(context) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Cast, null, tint = Palette.Amber, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Cast", style = rounded(13f, FontWeight.ExtraBold), color = Palette.Amber)
                }
                Box(
                    Modifier.size(40.dp).pressable { visible = false },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Close, "Dismiss tip", tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

private const val TIP_KEY = "didShowMirrorTip"

/** Opens the system Cast screen; falls back to display settings on devices without it. */
internal fun openCastSettings(context: Context) {
    val intents = listOf(Intent("android.settings.CAST_SETTINGS"), Intent(Settings.ACTION_DISPLAY_SETTINGS))
    for (intent in intents) {
        val opened = runCatching {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.isSuccess
        if (opened) return
    }
}

/** Sizes for the landscape round: a square picture on the left, tiles sized to fill the right. */
class WideMetrics(width: Dp, height: Dp) {
    val cardSide: Dp = minOf(height - 20.dp, width * 0.44f, 560.dp).coerceAtLeast(120.dp)
    val tileHeight: Dp = ((height - 34.dp) / 4).coerceIn(48.dp, 92.dp)
}
