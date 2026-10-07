package com.rork.foreheadz.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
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
import com.rork.foreheadz.services.CelebrityCatalog
import com.rork.foreheadz.services.DailyChallengeService
import com.rork.foreheadz.services.ScoreStore
import com.rork.foreheadz.services.StoreService
import com.rork.foreheadz.ui.components.DailyChallengeButton
import com.rork.foreheadz.ui.components.FloatingLogo
import com.rork.foreheadz.ui.components.GameBackground
import com.rork.foreheadz.ui.components.StatPill
import com.rork.foreheadz.ui.theme.Palette
import com.rork.foreheadz.ui.theme.display
import com.rork.foreheadz.ui.theme.glow
import com.rork.foreheadz.ui.theme.hex
import com.rork.foreheadz.ui.theme.rounded
import kotlinx.coroutines.delay

/**
 * The Daily tab: today's one-gold-element ritual with your stats and the countdown
 * to the next face. Playing pushes the full-screen game; the back button returns here.
 */
@Composable
fun DailyScreen(onPlay: () -> Unit) {
    val highScore by ScoreStore.highScore.collectAsStateWithLifecycle()
    val roster by CelebrityCatalog.celebrities.collectAsStateWithLifecycle()
    val store by StoreService.state.collectAsStateWithLifecycle()
    val daily by DailyChallengeService.state.collectAsStateWithLifecycle()
    val unlocked = remember(roster, store.ownedPacks) { roster.count { StoreService.isUnlocked(it, store.ownedPacks) } }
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
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            countdown = DailyChallengeService.countdownText()
        }
    }

    Box(Modifier.fillMaxSize()) {
        GameBackground()
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
            Column(
                Modifier
                    .fillMaxSize()
                    .widthIn(max = 480.dp)
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(Modifier.height(88.dp * 1.35f), contentAlignment = Alignment.Center) {
                    FloatingLogo(size = 88.dp, modifier = Modifier.wrapContentHeight(unbounded = true))
                }
                Text(
                    "DAILY CHALLENGE",
                    style = display(24f, 4f).copy(brush = Palette.TitleGradient, shadow = glow(hex(0xC084FA, 0.9f), 22f)),
                    maxLines = 1,
                    modifier = Modifier.padding(top = 8.dp),
                )

                DailyChallengeButton(
                    onPlay = onPlay,
                    height = 96.dp,
                    modifier = Modifier
                        .padding(top = 36.dp)
                        .fillMaxWidth(),
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(top = 18.dp),
                ) {
                    if (highScore > 0) {
                        StatPill("Best: $highScore pts", icon = Icons.Filled.EmojiEvents, tint = Palette.Amber)
                    }
                    StatPill("$unlocked / ${roster.size} Foreheadz", icon = Icons.Filled.Groups, tint = Palette.Emerald)
                }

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
