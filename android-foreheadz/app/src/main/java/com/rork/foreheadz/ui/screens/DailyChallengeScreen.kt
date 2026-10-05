package com.rork.foreheadz.ui.screens

import android.Manifest
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rork.foreheadz.services.DailyReminder
import com.rork.foreheadz.services.DailyRule
import com.rork.foreheadz.services.DailyStore
import com.rork.foreheadz.services.Haptics
import com.rork.foreheadz.ui.components.AnswerFlashView
import androidx.compose.material3.Text as M3Text
import com.rork.foreheadz.ui.components.AnswerGrid
import com.rork.foreheadz.ui.components.ArcadeButton
import com.rork.foreheadz.ui.components.ArcadeStyle
import com.rork.foreheadz.ui.components.CircleIconButton
import com.rork.foreheadz.ui.components.Confetti
import com.rork.foreheadz.ui.components.DailyShine
import com.rork.foreheadz.ui.components.ForeheadCard
import com.rork.foreheadz.ui.components.GameBackground
import com.rork.foreheadz.ui.components.RollingNumber
import com.rork.foreheadz.ui.components.StatPill
import com.rork.foreheadz.ui.components.TimerBar
import com.rork.foreheadz.ui.components.pressable
import com.rork.foreheadz.ui.theme.Palette
import com.rork.foreheadz.ui.theme.display
import com.rork.foreheadz.ui.theme.glow
import com.rork.foreheadz.ui.theme.hex
import com.rork.foreheadz.ui.theme.rounded
import com.rork.foreheadz.viewmodel.DailyGameViewModel
import com.rork.foreheadz.viewmodel.DailyPhase
import com.rork.foreheadz.viewmodel.DailyUiState
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Locale

/** Hosts the whole daily ritual: ready → 3-2-1 → the 7-second face → result. */
@Composable
fun DailyChallengeScreen(onHome: () -> Unit, onScores: () -> Unit) {
    val vm: DailyGameViewModel = viewModel { DailyGameViewModel() }
    val s by vm.state.collectAsStateWithLifecycle()
    var confirmLeave by remember { mutableStateOf(false) }
    var shakeTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) { vm.prepare() }
    LaunchedEffect(s.timeLeft) {
        if (s.phase == DailyPhase.Playing && s.timeLeft <= 3) shakeTick++
    }
    DisposableEffect(Unit) {
        onDispose {
            vm.abandonIfUnfinished()
            vm.stop()
        }
    }

    Box(Modifier.fillMaxSize()) {
        GameBackground()

        AnimatedContent(
            // Playing and Resolving share one playfield so the flash doesn't re-animate it.
            targetState = if (s.phase == DailyPhase.Resolving) DailyPhase.Playing else s.phase,
            transitionSpec = {
                (fadeIn(tween(260)) + scaleIn(tween(260), initialScale = 0.96f)) togetherWith fadeOut(tween(200))
            },
            label = "dailyPhase",
        ) { phase ->
            when (phase) {
                DailyPhase.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Palette.Amber, strokeWidth = 4.dp)
                }
                DailyPhase.Ready -> DailyReady(vm, s, onHome)
                DailyPhase.Countdown -> DailyCountdown(s.countdown)
                DailyPhase.Playing, DailyPhase.Resolving ->
                    DailyPlayfield(
                        vm,
                        s,
                        onLeave = { confirmLeave = true },
                        modifier = Modifier.shake(shakeTick, s.phase == DailyPhase.Playing && s.timeLeft <= 3),
                    )
                DailyPhase.Result -> DailyResult(vm, s, onHome, onScores)
            }
        }

        Confetti(trigger = s.confettiTrigger)

        AnimatedVisibility(s.flash != null, enter = fadeIn(tween(150)), exit = fadeOut(tween(150))) {
            val flash = s.flash
            if (flash != null) AnswerFlashView(flash)
        }
    }

    if (confirmLeave) {
        QuitDialog(
            title = "Leave now and today's attempt is spent.",
            onQuit = {
                confirmLeave = false
                onHome()
            },
            onDismiss = { confirmLeave = false },
        )
    }
}

// MARK: Ready

@Composable
private fun DailyReady(vm: DailyGameViewModel, s: DailyUiState, onHome: () -> Unit) {
    Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .widthIn(max = 440.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                CircleIconButton(onClick = onHome, back = true)
            }
            Column(
                Modifier.padding(top = 8.dp, bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("TODAY'S CHALLENGE", style = rounded(12f, FontWeight.Bold, 3f), color = Palette.Amber)
                    Text(
                        "DAILY #${s.face?.day ?: DailyRule.dayNumber()}",
                        style = display(40f).copy(brush = Palette.TitleGradient, shadow = glow(Palette.Amber.copy(alpha = 0.5f), 18f)),
                        maxLines = 1,
                    )
                    Text(dayText(s.face?.date), style = rounded(13f, FontWeight.SemiBold), color = Color.White.copy(alpha = 0.45f))
                }

                // The face hides behind this frosted card until Start lifts it away.
                val shape = RoundedCornerShape(28.dp)
                Box(
                    Modifier
                        .size(200.dp)
                        .clip(shape)
                        .background(Color.White.copy(alpha = 0.05f), shape)
                        .border(1.5.dp, Palette.Amber.copy(alpha = 0.4f), shape),
                    contentAlignment = Alignment.Center,
                ) {
                    DailyShine(Modifier.matchParentSize())
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Filled.VisibilityOff, null, tint = Color.White.copy(alpha = 0.25f), modifier = Modifier.size(46.dp))
                        M3Text("WHO'S THE FACE?", style = rounded(11f, FontWeight.ExtraBold, 2f), color = Color.White.copy(alpha = 0.4f))
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RulePill(Icons.Filled.Timer, "7 SECONDS")
                    RulePill(Icons.Filled.PanTool, "ONE ATTEMPT")
                    RulePill(Icons.Filled.Public, "SAME FOR ALL")
                }

                if (s.isUnavailable) {
                    Text(
                        "Couldn't load today's face. Check your connection and try again.",
                        style = rounded(14f, FontWeight.Medium),
                        color = Color.White.copy(alpha = 0.6f),
                        textAlign = TextAlign.Center,
                    )
                    ArcadeButton(
                        "Try Again",
                        onClick = { Haptics.tap(); vm.retry() },
                        style = ArcadeStyle.Gold,
                        height = 52.dp,
                        modifier = Modifier.widthIn(max = 260.dp),
                    )
                } else {
                    ArcadeButton(
                        "Start",
                        onClick = { Haptics.thump(); vm.start() },
                        style = ArcadeStyle.Gold,
                        icon = Icons.Filled.PlayArrow,
                        height = 58.dp,
                        modifier = Modifier.widthIn(max = 300.dp),
                    )
                }

                Text(
                    "Everyone worldwide gets the same face. A new one lands at midnight UTC.",
                    style = rounded(12f, FontWeight.Medium),
                    color = Color.White.copy(alpha = 0.35f),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

private fun dayText(date: String?): String {
    val parsed = date
        ?.let { runCatching { SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(it) }.getOrNull() }
        ?: return date.orEmpty()
    return SimpleDateFormat("MMMM d, yyyy", Locale.US).format(parsed)
}

@Composable
private fun RulePill(icon: ImageVector, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .background(Palette.Amber.copy(alpha = 0.1f), CircleShape)
            .border(1.dp, Palette.Amber.copy(alpha = 0.25f), CircleShape)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Icon(icon, null, tint = Palette.Amber.copy(alpha = 0.9f), modifier = Modifier.size(13.dp))
        Text(text, style = rounded(11f, FontWeight.ExtraBold, 0.5f), color = Palette.Amber.copy(alpha = 0.9f), maxLines = 1)
    }
}

// MARK: Countdown

@Composable
private fun DailyCountdown(count: Int) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        AnimatedContent(
            targetState = count,
            transitionSpec = {
                (scaleIn(spring(dampingRatio = 0.6f, stiffness = 200f), initialScale = 1.7f) + fadeIn()) togetherWith
                    (scaleOut(targetScale = 0.5f) + fadeOut())
            },
            label = "count",
        ) { value ->
            Text(
                "$value",
                style = display(140f).copy(brush = Palette.GoldGradient, shadow = glow(Palette.Amber.copy(alpha = 0.7f), 40f)),
            )
        }
    }
}

// MARK: Play

@Composable
private fun DailyPlayfield(
    vm: DailyGameViewModel,
    s: DailyUiState,
    onLeave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .widthIn(max = 460.dp)
            .fillMaxSize()
            .padding(horizontal = 18.dp)
            .padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            CircleIconButton(onClick = onLeave)
            Spacer(Modifier.size(6.dp))
            Column {
                Text("DAILY #${s.face?.day ?: 0}", style = rounded(13f, FontWeight.ExtraBold, 1.5f), color = Color.White)
                Text("ONE SHOT", style = rounded(9f, FontWeight.ExtraBold, 2f), color = Palette.Amber.copy(alpha = 0.8f))
            }
            Spacer(Modifier.weight(1f))
            val low = s.timeLeft <= 3
            RollingNumber(
                value = s.timeLeft,
                style = display(36f),
                color = if (low) hex(0xF87171) else Color.White,
            )
        }
        TimerBar(timeLeft = s.timeLeft, totalTime = DailyGameViewModel.ROUND_SECONDS, modifier = Modifier.padding(horizontal = 4.dp))

        val round = s.round
        if (round != null) {
            ForeheadCard(
                portrait = round.portrait,
                look = round.look,
                label = "DAILY FACE",
                modifier = Modifier.widthIn(max = 250.dp).fillMaxWidth(0.7f).padding(top = 4.dp),
            )
            AnswerGrid(
                options = round.options,
                correctName = round.celebrity.name,
                selected = s.selectedOption,
                disabled = s.phase != DailyPhase.Playing,
                onSelect = vm::answer,
            )
        } else {
            Spacer(Modifier.weight(1f))
            CircularProgressIndicator(color = Palette.Amber, strokeWidth = 4.dp)
            Spacer(Modifier.weight(1f))
        }
    }
}

// MARK: Result

@Composable
private fun DailyResult(vm: DailyGameViewModel, s: DailyUiState, onHome: () -> Unit, onScores: () -> Unit) {
    val context = LocalContext.current
    val remindersEnabled by DailyStore.remindersEnabled.collectAsStateWithLifecycle()
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        DailyStore.setRemindersAsked()
        if (granted) DailyReminder.setEnabled(context, true)
    }
    val solved = s.result?.solved == true
    val faceName = s.face?.name.orEmpty()
    val shareText = vm.shareText(s)

    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                if (solved) "NAILED IT!" else "MISSED IT!",
                style = display(40f).copy(
                    brush = if (solved) {
                        Palette.GoldGradient
                    } else {
                        Brush.verticalGradient(listOf(hex(0xFDA4AF), Palette.Coral))
                    },
                    shadow = glow(
                        (if (solved) Palette.Amber else Palette.Coral).copy(alpha = 0.6f),
                        22f,
                    ),
                ),
                maxLines = 1,
            )
            Text(
                if (solved) "You named today's face." else "The face is revealed below.",
                style = rounded(15f, FontWeight.SemiBold),
                color = Color.White.copy(alpha = 0.6f),
            )
        }

        s.round?.portrait?.let { portrait ->
            Image(
                bitmap = portrait.image,
                contentDescription = faceName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(170.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(24.dp)),
            )
        }
        if (faceName.isNotEmpty()) {
            Text(
                faceName,
                style = display(26f).copy(shadow = glow(Palette.Purple.copy(alpha = 0.6f), 14f)),
                color = Color.White,
                maxLines = 1,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            s.result?.let { record ->
                StatPill("${record.score} pts", icon = Icons.Filled.EmojiEvents, tint = Palette.Amber)
                if (record.solved) {
                    StatPill(DailyGameViewModel.reactionText(record.reactionSeconds), icon = Icons.Filled.Bolt, tint = Palette.Emerald)
                }
            }
        }

        if (shareText != null) {
            ArcadeButton(
                "Share",
                onClick = {
                    Haptics.tap()
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, shareText)
                    }
                    context.startActivity(Intent.createChooser(send, null))
                },
                icon = Icons.Filled.Share,
                modifier = Modifier.widthIn(max = 300.dp),
            )
        }

        ReminderRow(enabled = remindersEnabled) {
            Haptics.tap()
            if (remindersEnabled) {
                DailyReminder.setEnabled(context, false)
            } else {
                DailyStore.setRemindersAsked()
                if (DailyReminder.needsPermission(context)) {
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    DailyReminder.setEnabled(context, true)
                }
            }
        }

        // Re-read every 30s so the countdown stays fresh without a per-second recomposition.
        val minuteRefresh by produceState(0) {
            while (true) {
                delay(30_000)
                value++
            }
        }
        val countdown = remember(minuteRefresh) { DailyGameViewModel.nextFaceCountdownText() }
        Text(
            "Next face in $countdown".uppercase(),
            style = rounded(12f, FontWeight.ExtraBold, 1f),
            color = Color.White.copy(alpha = 0.45f),
        )

        ArcadeButton(
            "Home",
            onClick = { Haptics.tap(); onHome() },
            style = ArcadeStyle.Coral,
            icon = Icons.Filled.Home,
            modifier = Modifier.widthIn(max = 300.dp),
        )
        ArcadeButton(
            "Scores",
            onClick = { Haptics.tap(); onScores() },
            modifier = Modifier.widthIn(max = 300.dp),
        )
    }
}

@Composable
private fun ReminderRow(enabled: Boolean, onToggle: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .pressable(onClick = onToggle)
            .background(Color.White.copy(alpha = 0.05f), shape)
            .border(1.dp, Color.White.copy(alpha = 0.1f), shape)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Icon(
            if (enabled) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsOff,
            contentDescription = null,
            tint = Palette.Amber,
            modifier = Modifier.size(20.dp),
        )
        Column(Modifier.weight(1f)) {
            Text("Daily reminder", style = rounded(14f, FontWeight.ExtraBold), color = Color.White)
            Text(
                if (enabled) "On — 9:00 AM every day" else "Off — miss days quietly",
                style = rounded(12f, FontWeight.Medium),
                color = Color.White.copy(alpha = 0.5f),
            )
        }
        Text(
            if (enabled) "ON" else "OFF",
            style = rounded(11f, FontWeight.ExtraBold, 1f),
            color = if (enabled) Palette.Emerald else Color.White.copy(alpha = 0.4f),
        )
    }
}
