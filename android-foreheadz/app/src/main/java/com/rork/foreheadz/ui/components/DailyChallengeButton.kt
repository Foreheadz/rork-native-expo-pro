package com.rork.foreheadz.ui.components

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rork.foreheadz.services.DailyChallengeService
import com.rork.foreheadz.services.Haptics
import com.rork.foreheadz.ui.theme.Palette
import com.rork.foreheadz.ui.theme.display
import com.rork.foreheadz.ui.theme.hex
import com.rork.foreheadz.ui.theme.rounded
import kotlinx.coroutines.delay

private val goldBrush = Brush.verticalGradient(listOf(hex(0xFBBF24), hex(0xD97706)))
private val mutedGoldBrush = Brush.verticalGradient(listOf(hex(0xFBBF24, 0.45f), hex(0xD97706, 0.45f)))

/**
 * The one gold element on Home: today's Daily Challenge. [compact] renders the
 * single-line chip used in the sideways (TV) footer.
 */
@Composable
fun DailyChallengeButton(
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 108.dp,
    scale: Float = 1f,
    compact: Boolean = false,
) {
    val state by DailyChallengeService.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        DailyChallengeService.markNotificationPermissionAsked()
        DailyChallengeService.setReminders(context, granted)
    }
    val onToggleReminders = {
        Haptics.tap()
        if (state.remindersEnabled) {
            DailyChallengeService.setReminders(context, false)
        } else if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            DailyChallengeService.setReminders(context, true)
        }
        Unit
    }

    val shape = if (compact) RoundedCornerShape(50) else RoundedCornerShape(20.dp)
    val shine by rememberInfiniteTransition(label = "shine").animateFloat(
        -0.9f, 1.4f, infiniteRepeatable(tween(2800, easing = LinearEasing)), label = "shine",
    )
    val played = state.hasPlayedToday
    val titleSize = if (compact) 13f else (20f * scale).coerceAtLeast(16f)

    Row(
        modifier = modifier
            .height(height)
            .shadow(if (played) 8.dp else 18.dp, shape, ambientColor = Palette.Amber, spotColor = Palette.Amber)
            .clip(shape)
            .drawWithContent {
                drawContent()
                // Slow shine sweep while today's try is still available.
                if (!played) {
                    val bandWidth = size.width * 0.5f
                    val x = shine * size.width
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.3f), Color.Transparent),
                            startX = x - bandWidth / 2,
                            endX = x + bandWidth / 2,
                        ),
                    )
                }
            }
            .background(if (played) mutedGoldBrush else goldBrush)
            .border(1.dp, Color.White.copy(alpha = 0.25f), shape)
            .pressable {
                Haptics.thump()
                onPlay()
            }
            .padding(horizontal = if (compact) 14.dp else 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else (4 * scale).dp),
        ) {
            Text(
                "DAILY CHALLENGE",
                style = display(titleSize, 2f),
                color = Color.White,
                maxLines = 1,
            )

            if (played) {
                val result = state.todayResult
                if (result != null) {
                    Text(
                        if (result.correct) {
                            "✅ ${result.points} pts · Daily #${result.number}"
                        } else {
                            "❌ Missed it · Daily #${result.number}"
                        },
                        style = rounded(if (compact) 12f else 14f * scale, FontWeight.ExtraBold),
                        color = Color.White.copy(alpha = 0.95f),
                        maxLines = 1,
                    )
                } else {
                    Text(
                        "Today's try is used",
                        style = rounded(if (compact) 12f else 14f * scale, FontWeight.ExtraBold),
                        color = Color.White.copy(alpha = 0.95f),
                        maxLines = 1,
                    )
                }
                CountdownText(compact)
            } else {
                Text(
                    "Daily #${state.number} · 5 seconds · one try",
                    style = rounded(if (compact) 12f else 14f * scale, FontWeight.ExtraBold),
                    color = Color.White.copy(alpha = 0.95f),
                    maxLines = 1,
                )
                if (!compact) {
                    Text(
                        "Same face for everyone, everywhere",
                        style = rounded(12f * scale, FontWeight.SemiBold),
                        color = Color.White.copy(alpha = 0.65f),
                        maxLines = 1,
                    )
                }
            }
        }

        BellIcon(enabled = state.remindersEnabled, compact = compact, onToggle = onToggleReminders)
    }
}

@Composable
private fun CountdownText(compact: Boolean) {
    var text by remember { mutableStateOf(DailyChallengeService.countdownText()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            text = DailyChallengeService.countdownText()
        }
    }
    Text(
        "Next face in $text",
        style = rounded(if (compact) 11f else 12f, FontWeight.SemiBold),
        color = Color.White.copy(alpha = 0.6f),
        maxLines = 1,
    )
}

@Composable
private fun BellIcon(enabled: Boolean, compact: Boolean, onToggle: () -> Unit) {
    Box(
        Modifier
            .size(if (compact) 34.dp else 44.dp)
            .background(Color.Black.copy(alpha = 0.18f), CircleShape)
            .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
            .pressable(onClick = onToggle),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (enabled) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsOff,
            contentDescription = if (enabled) "Daily reminders on" else "Daily reminders off",
            tint = Color.White.copy(alpha = if (enabled) 1f else 0.6f),
            modifier = Modifier.size(if (compact) 16.dp else 20.dp),
        )
    }
}
