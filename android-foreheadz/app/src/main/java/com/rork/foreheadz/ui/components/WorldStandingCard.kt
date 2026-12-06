package com.rork.foreheadz.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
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
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rork.foreheadz.services.WorldBoardService
import com.rork.foreheadz.services.WorldStanding
import com.rork.foreheadz.ui.theme.Palette
import com.rork.foreheadz.ui.theme.rounded
import java.text.NumberFormat

private enum class CardState { Standing, Sending, Offline }

/** Result-screen card: "You beat 87% of players · #412 of 9,830 worldwide" plus the streak. */
@Composable
fun WorldStandingCard(daily: Int, modifier: Modifier = Modifier) {
    val standings by WorldBoardService.standings.collectAsStateWithLifecycle()
    val sending by WorldBoardService.sending.collectAsStateWithLifecycle()
    val standing = standings[daily]
    val state = when {
        standing != null -> CardState.Standing
        daily in sending -> CardState.Sending
        else -> CardState.Offline
    }
    LaunchedEffect(daily) { WorldBoardService.flush() }

    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier
            .fillMaxWidth()
            .shadow(18.dp, shape, ambientColor = Palette.Purple.copy(alpha = 0.35f), spotColor = Palette.Purple.copy(alpha = 0.35f))
            .background(Brush.linearGradient(listOf(Palette.Purple.copy(alpha = 0.28f), Palette.Indigo.copy(alpha = 0.18f))), shape)
            .background(Color(0xFF140C28).copy(alpha = 0.55f), shape)
            .border(1.dp, Palette.Purple.copy(alpha = 0.5f), shape)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedContent(
            targetState = state,
            transitionSpec = { (scaleIn(spring(dampingRatio = 0.8f), initialScale = 0.9f) + fadeIn()) togetherWith fadeOut() },
            label = "standing",
        ) { current ->
            when (current) {
                CardState.Standing -> if (standing != null) StandingContent(standing)
                CardState.Sending -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(vertical = 6.dp),
                ) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    Text("Ranking you worldwide…", style = rounded(15f, FontWeight.Bold), color = Color.White.copy(alpha = 0.7f))
                }
                CardState.Offline -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(vertical = 6.dp),
                ) {
                    Icon(Icons.Filled.WifiOff, null, tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(18.dp))
                    Text("Ranking when you're back online", style = rounded(14f, FontWeight.Bold), color = Color.White.copy(alpha = 0.6f))
                }
            }
        }
    }
}

@Composable
private fun StandingContent(s: WorldStanding) {
    val fmt = NumberFormat.getIntegerInstance()
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val beaten = s.percentBeaten
        if (s.correct == true && beaten != null) {
            Text(
                if (s.total <= 1) "First to solve it worldwide!" else "You beat $beaten% of players",
                style = rounded(19f, FontWeight.Black),
                color = Color.White,
                textAlign = TextAlign.Center,
            )
        } else {
            Text("${s.solvedPercent}% of players got it today", style = rounded(17f, FontWeight.Black), color = Color.White, textAlign = TextAlign.Center)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val rank = s.rank
            if (s.correct == true && rank != null) {
                Text("#${fmt.format(rank)} of ${fmt.format(s.total)} worldwide", style = rounded(14f, FontWeight.ExtraBold), color = Palette.Amber, maxLines = 1)
            } else {
                Text("${fmt.format(s.total)} players worldwide", style = rounded(14f, FontWeight.ExtraBold), color = Color.White.copy(alpha = 0.6f), maxLines = 1)
            }
            if (s.streak > 0) {
                Text("🔥 ${s.streak}-day streak", style = rounded(14f, FontWeight.ExtraBold), color = Palette.Coral, maxLines = 1)
            }
        }
    }
}
