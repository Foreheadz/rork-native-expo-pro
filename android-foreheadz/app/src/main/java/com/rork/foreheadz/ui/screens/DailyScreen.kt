package com.rork.foreheadz.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rork.foreheadz.services.DailyChallengeService
import com.rork.foreheadz.ui.components.DailyChallengeButton
import com.rork.foreheadz.ui.components.FloatingLogo
import com.rork.foreheadz.ui.components.GameBackground
import com.rork.foreheadz.ui.components.homeLogoSize
import com.rork.foreheadz.ui.theme.Palette
import com.rork.foreheadz.ui.theme.display
import com.rork.foreheadz.ui.theme.glow
import com.rork.foreheadz.ui.theme.hex
import com.rork.foreheadz.ui.theme.rounded
import kotlinx.coroutines.delay

/**
 * The Daily tab: logo and title at Single Player size and height, the gold button right
 * below and the countdown to the next face under it. Playing pushes the full-screen
 * game; the back button returns here.
 */
@Composable
fun DailyScreen(onPlay: () -> Unit) {
    val daily by DailyChallengeService.state.collectAsStateWithLifecycle()
    var countdown by remember { mutableStateOf(DailyChallengeService.countdownText()) }

    // Flip the button to a fresh face exactly at the next local noon.
    LaunchedEffect(Unit) {
        DailyChallengeService.refresh()
        while (true) {
            val untilNoon = DailyChallengeService.nextNoonMillis() - System.currentTimeMillis()
            delay(untilNoon.coerceAtLeast(1000L) + 1000L)
            DailyChallengeService.refresh()
        }
    }
    // Keep the countdown text ticking.
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            countdown = DailyChallengeService.countdownText()
        }
    }

    Box(Modifier.fillMaxSize()) {
        GameBackground()
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp)
                    .padding(bottom = 30.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    Modifier.widthIn(max = 460.dp).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    FloatingLogo(size = homeLogoSize())
                    Text(
                        "DAILY CHALLENGE",
                        style = display(36f, 3f).copy(brush = Palette.TitleGradient, shadow = glow(hex(0xC084FA, 0.9f), 22f)),
                        maxLines = 1,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                    DailyChallengeButton(
                        onPlay = onPlay,
                        height = 96.dp,
                        modifier = Modifier
                            .padding(top = 24.dp)
                            .fillMaxWidth(),
                    )
                    Text(
                        if (daily.hasPlayedToday) "Next face in $countdown" else "A new forehead every day at 12:00 PM",
                        style = rounded(13f, FontWeight.SemiBold),
                        color = Color.White.copy(alpha = 0.5f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 18.dp),
                    )
                }
            }
        }
    }
}
