package com.rork.foreheadz.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rork.foreheadz.services.DailyChallengeService
import com.rork.foreheadz.ui.components.DailyChallengeButton
import com.rork.foreheadz.ui.components.FloatingLogo
import com.rork.foreheadz.ui.components.GameBackground
import com.rork.foreheadz.ui.components.homeLogoSize
import com.rork.foreheadz.ui.theme.Palette
import com.rork.foreheadz.ui.theme.display
import com.rork.foreheadz.ui.theme.glow
import com.rork.foreheadz.ui.theme.hex
import kotlinx.coroutines.delay

/**
 * The Daily tab: logo and title at Single Player size, the one gold button below.
 * The button carries the try info, the reminder bell and the countdown to the next
 * face. Playing pushes the full-screen game; the back button returns here.
 */
@Composable
fun DailyScreen(onPlay: () -> Unit) {
    // Flip the button to a fresh face exactly at the next local noon.
    LaunchedEffect(Unit) {
        DailyChallengeService.refresh()
        while (true) {
            val untilNoon = DailyChallengeService.nextNoonMillis() - System.currentTimeMillis()
            delay(untilNoon.coerceAtLeast(1000L) + 1000L)
            DailyChallengeService.refresh()
        }
    }

    Box(Modifier.fillMaxSize()) {
        GameBackground()
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
            Column(
                Modifier
                    .fillMaxSize()
                    .widthIn(max = 480.dp)
                    .padding(horizontal = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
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
            }
        }
    }
}
