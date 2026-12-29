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
import androidx.compose.ui.text.style.TextOverflow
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
 * chip under the sideways (TV) Home buttons; [mini] is its shorter form for
 * narrow columns.
 */
@Composable
fun DailyChallengeButton(
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 108.dp,
    scale: Float = 1f,
    compact: Boolean = false,
    mini: Boolean = false,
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

    val shape = if (compact || mini) RoundedCornerShape(50) else RoundedCornerShape(14.dp)
    val shine by rememberInfiniteTransition(label = "shine").animateFloat(
        -0.9f, 1.4f, infiniteRepeatable(tween(2800, easing = LinearEasing)), label = "shine",
    )
    val played = state.hasPlayedToday
    val titleSize = when {
        compact -> 13f
        mini -> 12f
        else -> (17f * scale).coerceAtLeast(15f)
    }

    Row(
        modifier = modifier
            .height(height)
            .shadow(if (played) 6.dp else if (mini) 8.dp else 12.dp, shape, ambientColor = Palette.Amber, spotColor = Palette.Amber)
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
            .padding(horizontal = if (mini) 12.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else (3 * scale).dp),
        ) {
            Text(
                "DAILY CHALLENGE",
                style = display(titleSize, if (compact || mini) 1.5f else 2f),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            if (mini) {
                if (played) {
                    val result = state.todayResult
                    if (result != null) {
                        Text(
                            if (result.correct) "✓ ${result.points} pts" else "✗ Missed",
                            style = rounded(11f, FontWeight.ExtraBold),
                            color = Color.White.copy(alpha = 0.95f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            } else if (played) {
                val result = state.todayResult
                if (result != null) {
                    Text(
                        if (result.correct) {
                            "✅ ${result.points} pts · Daily #${result.number}"
                        } else {
                            "❌ Missed it · Daily #${result.number}"
                        },
                        style = rounded(if (compact) 12f else 13f * scale, FontWeight.ExtraBold),
                        color = Color.White.copy(alpha = 0.95f),
                        maxLines = 1,
                    )
                } else {
                    Text(
                        "Today's try is used",
                        style = rounded(if (compact) 12f else 13f * scale, FontWeight.ExtraBold),
                        color = Color.White.copy(alpha = 0.95f),
                        maxLines = 1,
                    )
                }
                CountdownText(compact)
            } else {
                Text(
                    "Daily #${state.number} · 8 seconds · one try · same for everyone",
                    style = rounded(if (compact) 12f else 13f * scale, FontWeight.ExtraBold),
                    color = Color.White.copy(alpha = 0.95f),
                    maxLines = if (compact) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        BellIcon(enabled = state.remindersEnabled, compact = compact, mini = mini, onToggle = onToggleReminders)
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
        "Next forehead in $text",
        style = rounded(if (compact) 11f else 11f, FontWeight.SemiBold),
        color = Color.White.copy(alpha = 0.6f),
        maxLines = 1,
    )
}

@Composable
private fun BellIcon(enabled: Boolean, compact: Boolean, mini: Boolean, onToggle: () -> Unit) {
    Box(
        Modifier
            .size(if (mini) 24.dp else if (compact) 32.dp else 38.dp)
            .background(Color.Black.copy(alpha = 0.18f), CircleShape)
            .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
            .pressable(onClick = onToggle),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (enabled) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsOff,
            contentDescription = if (enabled) "Daily reminders on" else "Daily reminders off",
            tint = Color.White.copy(alpha = if (enabled) 1f else 0.6f),
            modifier = Modifier.size(if (mini) 12.dp else if (compact) 15.dp else 16.dp),
        )
    }
}
