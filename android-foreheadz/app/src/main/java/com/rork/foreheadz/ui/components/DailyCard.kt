package com.rork.foreheadz.ui.components

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rork.foreheadz.model.DailyRecord
import com.rork.foreheadz.services.DailyReminder
import com.rork.foreheadz.services.DailyRule
import com.rork.foreheadz.services.DailyStore
import com.rork.foreheadz.services.Haptics
import com.rork.foreheadz.ui.theme.Palette
import com.rork.foreheadz.ui.theme.hex
import com.rork.foreheadz.ui.theme.rounded
import com.rork.foreheadz.viewmodel.DailyGameViewModel

private val cardShape = RoundedCornerShape(20.dp)

/** Gold Daily Challenge card for the portrait Home — the one golden element on the screen. */
@Composable
fun DailyHomeCard(onPlay: () -> Unit, modifier: Modifier = Modifier) {
    val playedKey by DailyStore.playedDayKey.collectAsStateWithLifecycle()
    val history by DailyStore.history.collectAsStateWithLifecycle()
    val remindersEnabled by DailyStore.remindersEnabled.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        DailyStore.setRemindersAsked()
        if (granted) DailyReminder.setEnabled(context, true)
    }
    val hasPlayed = playedKey == DailyRule.dayKey()
    val todayKey = DailyRule.dayKey()
    val todayRecord = remember(history, todayKey) { history.firstOrNull { it.dayKey == todayKey } }

    Box(
        modifier
            .fillMaxWidth()
            .clip(cardShape)
            .pressable {
                Haptics.tap()
                onPlay()
            },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(hex(0x2A1A05), hex(0x1A1008))))
                .border(1.5.dp, Palette.Amber.copy(alpha = if (hasPlayed) 0.25f else 0.55f), cardShape)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .background(Brush.verticalGradient(listOf(hex(0xFCD34D), Palette.Amber)), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text("DAILY", style = rounded(10f, FontWeight.Black, 1.5f), color = hex(0x2A1A05))
                Text("#${DailyRule.dayNumber()}", style = rounded(15f, FontWeight.Black), color = hex(0x2A1A05))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    if (hasPlayed) "Today's face is done" else "Play Today's Face",
                    style = rounded(16f, FontWeight.ExtraBold),
                    color = Color.White,
                    maxLines = 1,
                )
                Text(
                    cardSubtitle(hasPlayed, todayRecord),
                    style = rounded(12f, FontWeight.SemiBold),
                    color = Color.White.copy(alpha = 0.6f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.07f))
                    .pressable {
                        Haptics.tap()
                        if (remindersEnabled) {
                            DailyReminder.setEnabled(context, false)
                        } else if (DailyReminder.needsPermission(context)) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            DailyReminder.setEnabled(context, true)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (remindersEnabled) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsOff,
                    contentDescription = if (remindersEnabled) "Reminder on" else "Reminder off",
                    tint = if (remindersEnabled) Palette.Amber else Color.White.copy(alpha = 0.45f),
                    modifier = Modifier.size(17.dp),
                )
            }
            Icon(
                Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.35f),
                modifier = Modifier.size(15.dp),
            )
        }
        if (!hasPlayed) DailyShine(Modifier.matchParentSize())
    }
}

private fun cardSubtitle(hasPlayed: Boolean, record: DailyRecord?): String = when {
    !hasPlayed -> "One face · 7 seconds · same for everyone"
    record != null && record.solved ->
        "Solved · ${record.score} pts · next in ${DailyGameViewModel.nextFaceCountdownText()}"
    record != null -> "Missed · it was ${record.faceName}"
    else -> "Come back tomorrow for a new face"
}

/** Compact gold pill for the sideways (TV) Home stats row. */
@Composable
fun DailyWideChip(compact: Boolean, onPlay: () -> Unit, modifier: Modifier = Modifier) {
    val playedKey by DailyStore.playedDayKey.collectAsStateWithLifecycle()
    val hasPlayed = playedKey == DailyRule.dayKey()
    Row(
        modifier
            .pressable {
                Haptics.tap()
                onPlay()
            }
            .background(Palette.Amber.copy(alpha = 0.12f), CircleShape)
            .border(1.dp, Palette.Amber.copy(alpha = 0.4f), CircleShape)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            if (hasPlayed) Icons.Filled.Verified else Icons.Filled.AutoAwesome,
            contentDescription = null,
            tint = Palette.Amber,
            modifier = Modifier.size(14.dp),
        )
        Text(
            when {
                compact && hasPlayed -> "Daily ✓"
                compact -> "Daily"
                hasPlayed -> "Daily done"
                else -> "Daily face"
            },
            style = rounded(13f, FontWeight.ExtraBold),
            color = Palette.Amber,
            maxLines = 1,
        )
    }
}

/** Slow diagonal shine sweep for unplayed gold surfaces. */
@Composable
fun DailyShine(modifier: Modifier = Modifier) {
    val progress by rememberInfiniteTransition(label = "shine").animateFloat(
        -0.7f, 1.7f, infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "sweep",
    )
    Box(modifier) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.6f)
                .graphicsLayer { translationX = size.width * progress }
                .background(Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.13f), Color.Transparent))),
        )
    }
}
