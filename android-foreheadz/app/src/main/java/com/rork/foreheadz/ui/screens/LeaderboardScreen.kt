package com.rork.foreheadz.ui.screens

import android.text.format.DateUtils
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rork.foreheadz.model.GameMode
import com.rork.foreheadz.model.ScoreEntry
import com.rork.foreheadz.services.DailyChallengeService
import com.rork.foreheadz.services.DailyResult
import com.rork.foreheadz.services.Haptics
import com.rork.foreheadz.services.ScoreStore
import com.rork.foreheadz.ui.components.pressable
import com.rork.foreheadz.ui.theme.Palette
import com.rork.foreheadz.ui.theme.display
import com.rork.foreheadz.ui.theme.glow
import com.rork.foreheadz.ui.theme.rounded
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LeaderboardScreen(onBack: (() -> Unit)? = null) {
    val all by ScoreStore.entries.collectAsStateWithLifecycle()
    val daily by DailyChallengeService.state.collectAsStateWithLifecycle()
    var filter by remember { mutableStateOf<GameMode?>(null) }
    val entries = remember(all, filter) { ScoreStore.top(all, filter) }

    ScreenScaffold(onBack, maxContentWidth = 480.dp, horizontalPadding = 18.dp) {
        Text(
            "LEADERBOARD",
            style = display(36f, 2f).copy(brush = Palette.TitleGradient, shadow = glow(Palette.Purple.copy(alpha = 0.8f), 20f)),
            maxLines = 1,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .padding(top = 18.dp)
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        ) {
            FilterChip("All", filter == null) { filter = null }
            GameMode.entries.forEach { mode ->
                FilterChip("${mode.emoji} ${mode.label}", filter == mode) { filter = mode }
            }
        }

        Column(Modifier.padding(top = 18.dp).fillMaxWidth().animateContentSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (entries.isEmpty()) {
                Column(
                    Modifier.fillMaxWidth().padding(top = 60.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Outlined.EmojiEvents, null, tint = Color.White.copy(alpha = 0.25f), modifier = Modifier.size(48.dp))
                    Text("No scores yet", style = rounded(17f, FontWeight.Bold), color = Color.White.copy(alpha = 0.6f))
                    Text(
                        "Play a round to claim the top spot.",
                        style = rounded(14f, FontWeight.Medium),
                        color = Color.White.copy(alpha = 0.4f),
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                entries.forEachIndexed { index, entry -> ScoreRow(index + 1, entry) }
            }
        }

        if (daily.history.isNotEmpty()) {
            Column(Modifier.padding(top = 24.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "DAILY HISTORY",
                    style = rounded(12f, FontWeight.Bold, 3f),
                    color = Color.White.copy(alpha = 0.6f),
                    modifier = Modifier.padding(start = 4.dp),
                )
                daily.history.reversed().forEach { result -> DailyHistoryRow(result) }
            }
        }
    }
}

@Composable
private fun FilterChip(title: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        title,
        style = rounded(13f, FontWeight.ExtraBold),
        color = if (selected) Color.White else Color.White.copy(alpha = 0.6f),
        maxLines = 1,
        modifier = Modifier
            .pressable {
                Haptics.tap()
                onClick()
            }
            .background(if (selected) Palette.Purple.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.08f), CircleShape)
            .border(1.dp, if (selected) Palette.Purple else Color.Transparent, CircleShape)
            .padding(horizontal = 14.dp, vertical = 9.dp),
    )
}

/** One past Daily attempt in the history section. */
@Composable
private fun DailyHistoryRow(result: DailyResult) {
    val shape = RoundedCornerShape(16.dp)
    val date = SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(result.dateMillis))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White.copy(alpha = 0.04f), shape)
            .border(1.dp, Color.White.copy(alpha = 0.06f), shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(if (result.correct) "✅" else "❌", style = rounded(22f))
        Column(Modifier.weight(1f)) {
            Text(
                "Daily #${result.number} · ${result.celebrityName}",
                style = rounded(16f, FontWeight.ExtraBold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                if (result.correct) {
                    "Got it in ${String.format(Locale.US, "%.1f", result.seconds)}s · $date"
                } else {
                    "Missed · $date"
                },
                style = rounded(11f, FontWeight.Medium),
                color = Color.White.copy(alpha = 0.45f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            "${result.points}",
            style = rounded(20f, FontWeight.Black),
            color = if (result.correct) Palette.Amber else Color.White.copy(alpha = 0.4f),
        )
    }
}

@Composable
private fun ScoreRow(rank: Int, entry: ScoreEntry) {
    val medal = when (rank) {
        1 -> "🥇"
        2 -> "🥈"
        3 -> "🥉"
        else -> null
    }
    val top = rank <= 3
    val shape = RoundedCornerShape(16.dp)
    val mode = entry.gameMode
    val relative = DateUtils.getRelativeTimeSpanString(
        entry.dateMillis,
        System.currentTimeMillis(),
        DateUtils.MINUTE_IN_MILLIS,
    ).toString()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White.copy(alpha = if (top) 0.08f else 0.04f), shape)
            .border(1.dp, if (top) Palette.Amber.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.06f), shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Box(Modifier.width(34.dp), contentAlignment = Alignment.Center) {
            if (medal != null) {
                Text(medal, style = rounded(24f))
            } else {
                Text("$rank", style = rounded(16f, FontWeight.Black), color = Color.White.copy(alpha = 0.5f))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(entry.playerName, style = rounded(16f, FontWeight.ExtraBold), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${mode.emoji} ${mode.label} · ${entry.correct} correct · $relative",
                style = rounded(11f, FontWeight.Medium),
                color = Color.White.copy(alpha = 0.45f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text("${entry.score}", style = rounded(20f, FontWeight.Black), color = if (top) Palette.Amber else Color.White)
    }
}
