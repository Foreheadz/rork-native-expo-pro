package com.rork.foreheadz.ui.screens

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.AlertDialog
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rork.foreheadz.model.ForeheadLook
import com.rork.foreheadz.model.Portrait
import com.rork.foreheadz.services.CelebrityCatalog
import com.rork.foreheadz.services.DailyChallengeService
import com.rork.foreheadz.services.DailyResult
import com.rork.foreheadz.services.Haptics
import com.rork.foreheadz.services.OrientationController
import com.rork.foreheadz.services.PortraitService
import com.rork.foreheadz.services.ScoreStore
import com.rork.foreheadz.services.WorldBoardService
import com.rork.foreheadz.ui.components.WorldStandingCard
import com.rork.foreheadz.ui.components.pressable
import com.rork.foreheadz.ui.components.AnswerFlashView
import com.rork.foreheadz.ui.components.AnswerGrid
import com.rork.foreheadz.ui.components.ArcadeButton
import com.rork.foreheadz.ui.components.ArcadeStyle
import com.rork.foreheadz.ui.components.BigScreenButton
import com.rork.foreheadz.ui.components.BigScreenEffect
import com.rork.foreheadz.ui.components.CircleIconButton
import com.rork.foreheadz.ui.components.Confetti
import com.rork.foreheadz.ui.components.FitScreen
import com.rork.foreheadz.ui.components.ForeheadCard
import com.rork.foreheadz.ui.components.GameBackground
import com.rork.foreheadz.ui.components.HintGrid
import com.rork.foreheadz.ui.components.MirrorTip
import com.rork.foreheadz.ui.components.TimerBar
import com.rork.foreheadz.ui.components.UrgencyVignette
import com.rork.foreheadz.ui.components.WideMetrics
import com.rork.foreheadz.ui.components.isWideLayout
import com.rork.foreheadz.ui.theme.Palette
import com.rork.foreheadz.ui.theme.display
import com.rork.foreheadz.ui.theme.glow
import com.rork.foreheadz.ui.theme.hex
import com.rork.foreheadz.ui.theme.rounded
import com.rork.foreheadz.viewmodel.DailyGameViewModel
import com.rork.foreheadz.viewmodel.DailyPhase
import com.rork.foreheadz.viewmodel.DailyUiState
import kotlinx.coroutines.delay
import java.util.Locale

/** The Daily Challenge round: same playfield as Single Player, one face, 8 seconds. */
@Composable
fun DailyGameScreen(onHome: () -> Unit, onBoard: () -> Unit = onHome) {
    val vm: DailyGameViewModel = viewModel { DailyGameViewModel() }
    val s by vm.state.collectAsStateWithLifecycle()
    var confirmQuit by remember { mutableStateOf(false) }
    var askName by rememberSaveable { mutableStateOf(ScoreStore.playerName.value.isBlank()) }
    var nameDraft by rememberSaveable { mutableStateOf("") }
    // The name is asked before the round, so the clock and today's try haven't started yet.
    LaunchedEffect(askName) { if (!askName) vm.start() }
    var shakeTick by remember { mutableIntStateOf(0) }
    val urgent = vm.isUrgent(s)
    val isWide = isWideLayout()
    val context = LocalContext.current

    // After the first Daily finishes, quietly ask for the noon reminder.
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        DailyChallengeService.markNotificationPermissionAsked()
        if (granted) DailyChallengeService.setReminders(context, true)
    }
    LaunchedEffect(s.phase) {
        if (s.phase == DailyPhase.Result && DailyChallengeService.shouldAskNotificationPermission()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                DailyChallengeService.markNotificationPermissionAsked()
                DailyChallengeService.setReminders(context, true)
            }
        }
    }

    BigScreenEffect()
    LaunchedEffect(s.timeLeft) { if (vm.isUrgent(s)) shakeTick++ }
    DisposableEffect(Unit) { onDispose { vm.abandon() } }
    BackHandler(enabled = s.phase != DailyPhase.Result) { confirmQuit = true }

    Box(Modifier.fillMaxSize()) {
        GameBackground(mood = vm.mood(s))

        AnimatedContent(
            targetState = s.phase == DailyPhase.Result,
            transitionSpec = { (scaleIn(initialScale = 0.92f) + fadeIn()) togetherWith fadeOut() },
            label = "dailyPhase",
        ) { over ->
            if (over) {
                val result = s.result
                val puzzle = s.puzzle
                if (result != null && puzzle != null) {
                    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                        Row(Modifier.padding(horizontal = 8.dp, vertical = 2.dp)) {
                            CircleIconButton(onClick = onHome, back = true)
                        }
                        DailyResultContent(
                            result = result,
                            portrait = s.round?.portrait,
                            look = puzzle.look,
                            onHome = onHome,
                            onBoard = onBoard,
                        )
                    }
                }
            } else {
                Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
                    if (isWide) {
                        DailyWidePlayfield(vm, s, onQuit = { confirmQuit = true }, modifier = Modifier.shake(shakeTick, urgent))
                    } else {
                        FitScreen(Modifier.fillMaxSize(), minScale = 0.6f, topAligned = true) {
                            DailyPlayfield(vm, s, onQuit = { confirmQuit = true }, modifier = Modifier.shake(shakeTick, urgent))
                        }
                    }
                }
            }
        }

        if (vm.showVignette(s)) UrgencyVignette()
        Confetti(trigger = s.confettiTrigger)

        AnimatedVisibility(s.flash != null, enter = fadeIn(tween(150)), exit = fadeOut(tween(150))) {
            val flash = s.flash
            if (flash != null) AnswerFlashView(flash)
        }
        MirrorTip(isWide)
    }

    if (askName) {
        AlertDialog(
            onDismissRequest = onHome,
            title = { Text("Your name on the board") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Everyone sees this next to your Daily score. Keep it friendly.")
                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = { nameDraft = it.take(20) },
                        singleLine = true,
                        placeholder = { Text("Name") },
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    ScoreStore.setPlayerName(nameDraft.trim())
                    askName = false
                }) { Text("Play") }
            },
            dismissButton = { TextButton(onClick = { askName = false }) { Text("Skip") } },
        )
    }

    if (confirmQuit) {
        QuitDialog(
            title = "Quit the Daily? Today's try will be used.",
            onQuit = {
                confirmQuit = false
                vm.abandon()
                onHome()
            },
            onDismiss = { confirmQuit = false },
        )
    }
}

/** Route entry: shows today's stored result (from the Daily button or the noon reminder). */
@Composable
fun DailyResultScreen(onHome: () -> Unit, onBoard: () -> Unit = onHome) {
    val daily by DailyChallengeService.state.collectAsStateWithLifecycle()
    val result = daily.todayResult
    var portrait by remember { mutableStateOf<Portrait?>(null) }
    var look by remember { mutableStateOf(ForeheadLook.Original) }

    LaunchedEffect(result?.dayKey) {
        if (result != null && portrait == null) {
            val celebrity = CelebrityCatalog.celebrities.value.firstOrNull { it.id == result.celebrityId }
            portrait = celebrity?.let { PortraitService.portrait(it) }
            look = DailyChallengeService.makePuzzle()?.look ?: ForeheadLook.Original
        }
    }

    Box(Modifier.fillMaxSize()) {
        GameBackground()
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(Modifier.padding(horizontal = 8.dp, vertical = 2.dp)) {
                CircleIconButton(onClick = onHome, back = true)
            }
            if (result != null) {
                DailyResultContent(result = result, portrait = portrait, look = look, onHome = onHome, onBoard = onBoard)
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "No Daily played yet today.",
                        style = rounded(15f, FontWeight.Bold),
                        color = Color.White.copy(alpha = 0.6f),
                    )
                }
            }
        }
    }
}

@Composable
private fun DailyPlayfield(vm: DailyGameViewModel, s: DailyUiState, onQuit: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .widthIn(max = 480.dp)
            .fillMaxSize()
            .padding(horizontal = 18.dp)
            .padding(top = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        DailyHeader(vm, s, onQuit)
        TimerBar(timeLeft = s.timeLeft, totalTime = vm.totalTime, modifier = Modifier.padding(horizontal = 4.dp))

        AnimatedContent(
            targetState = s.round,
            transitionSpec = { (scaleIn(spring(dampingRatio = 0.8f, stiffness = 260f), initialScale = 0.85f) + fadeIn()) togetherWith fadeOut() },
            contentKey = { it?.id },
            label = "dailyCard",
        ) { round ->
            ForeheadCard(
                portrait = round?.portrait,
                look = round?.look ?: ForeheadLook.Original,
                isLoading = s.phase == DailyPhase.Loading,
                modifier = Modifier.widthIn(max = 270.dp).fillMaxWidth(0.72f).padding(top = 4.dp, bottom = 18.dp),
            )
        }

        val round = s.round
        if (round != null) {
            HintGrid(hints = round.hints, revealed = vm.revealedHints(s))
            AnswerGrid(
                options = round.options,
                correctName = round.celebrity.name,
                selected = s.selectedOption,
                disabled = s.phase != DailyPhase.Playing,
                onSelect = vm::answer,
            )
        } else {
            Spacer(Modifier.weight(1f))
            Text("Loading today's forehead…", style = rounded(14f, FontWeight.Medium), color = Color.White.copy(alpha = 0.5f))
            Spacer(Modifier.weight(1f))
        }
    }
}

/** Landscape / TV layout: picture on the left, hints and answers on the right. */
@Composable
private fun DailyWidePlayfield(vm: DailyGameViewModel, s: DailyUiState, onQuit: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .widthIn(max = 1100.dp)
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .padding(top = 4.dp, bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        DailyHeader(vm, s, onQuit)
        TimerBar(timeLeft = s.timeLeft, totalTime = vm.totalTime, modifier = Modifier.padding(horizontal = 4.dp))
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val metrics = WideMetrics(maxWidth, maxHeight)
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                AnimatedContent(
                    targetState = s.round,
                    transitionSpec = { (scaleIn(spring(dampingRatio = 0.8f, stiffness = 260f), initialScale = 0.85f) + fadeIn()) togetherWith fadeOut() },
                    contentKey = { it?.id },
                    label = "dailyWideCard",
                ) { round ->
                    ForeheadCard(
                        portrait = round?.portrait,
                        look = round?.look ?: ForeheadLook.Original,
                        isLoading = s.phase == DailyPhase.Loading,
                        modifier = Modifier.size(metrics.cardSide).padding(bottom = 14.dp),
                    )
                }
                Spacer(Modifier.width(24.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val round = s.round
                    if (round != null) {
                        HintGrid(hints = round.hints, revealed = vm.revealedHints(s), tileHeight = metrics.tileHeight)
                        AnswerGrid(
                            options = round.options,
                            correctName = round.celebrity.name,
                            selected = s.selectedOption,
                            disabled = s.phase != DailyPhase.Playing,
                            onSelect = vm::answer,
                            tileHeight = metrics.tileHeight,
                        )
                    } else {
                        Text("Loading today's forehead…", style = rounded(16f, FontWeight.Medium), color = Color.White.copy(alpha = 0.5f))
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyHeader(vm: DailyGameViewModel, s: DailyUiState, onQuit: () -> Unit) {
    val tvOn by OrientationController.isLandscapeLocked.collectAsStateWithLifecycle()
    val playerName by ScoreStore.playerName.collectAsStateWithLifecycle()
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        CircleIconButton(onClick = onQuit)
        BigScreenButton(isOn = tvOn)
        Spacer(Modifier.size(6.dp))
        Text(
            "DAILY #${s.puzzle?.number ?: 0}",
            style = rounded(12f, FontWeight.Black, 1.5f),
            color = Palette.Amber,
            modifier = Modifier
                .background(Palette.Amber.copy(alpha = 0.14f), RoundedCornerShape(50))
                .border(1.dp, Palette.Amber.copy(alpha = 0.35f), RoundedCornerShape(50))
                .padding(horizontal = 12.dp, vertical = 7.dp),
        )

        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                playerName.ifBlank { "Daily" },
                style = rounded(15f, FontWeight.Black).copy(shadow = glow(Palette.Purple.copy(alpha = 0.6f), 10f)),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text("8 SECONDS · ONE TRY", style = rounded(10f, FontWeight.Bold, 1f), color = Color.White.copy(alpha = 0.45f))
        }

        Column(horizontalAlignment = Alignment.End, modifier = Modifier.widthIn(min = 40.dp)) {
            Text("--", style = rounded(22f, FontWeight.Black), color = Color.White)
            Text("PTS", style = rounded(10f, FontWeight.Bold), color = Color.White.copy(alpha = 0.45f))
        }
    }
}

/** Daily result: verdict, the face still hidden with its name, points, Share and the next-noon countdown. */
@Composable
private fun DailyResultContent(result: DailyResult, portrait: Portrait?, look: ForeheadLook, onHome: () -> Unit, onBoard: () -> Unit) {
    val context = LocalContext.current
    val standings by WorldBoardService.standings.collectAsStateWithLifecycle()
    val standing = standings[result.number]
    var countdown by remember { mutableStateOf(DailyChallengeService.countdownText()) }
    LaunchedEffect(Unit) {
        if (!result.correct) Haptics.warning()
        while (true) {
            delay(30_000)
            countdown = DailyChallengeService.countdownText()
        }
    }

    val rank = standing?.rank
    val shareText = if (result.correct && rank != null && standing.total > 1) {
        "Foreheadz Daily #${result.number} — got it in ${String.format(Locale.US, "%.1f", result.seconds)}s, #$rank of ${standing.total} worldwide 🌍🧠 Can you beat that?"
    } else if (result.correct) {
        "Foreheadz Daily #${result.number} — got it in ${String.format(Locale.US, "%.1f", result.seconds)}s 🧠 Can you beat that?"
    } else {
        "Foreheadz Daily #${result.number} — missed it! Can you name today's forehead? 🧠"
    }

    Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        FitScreen(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Spacer(Modifier.height(4.dp))
            Text(
                if (result.correct) "GOT IT!" else "MISSED IT!",
                style = display(46f, 2f).copy(
                    brush = if (result.correct) Palette.GoldGradient else null,
                    shadow = glow(if (result.correct) Palette.Amber else hex(0x9CA3AF), 24f),
                ),
                color = if (result.correct) Color.Unspecified else Color.White.copy(alpha = 0.85f),
                maxLines = 1,
            )

            ForeheadCard(
                portrait = portrait,
                look = look,
                isLoading = portrait == null,
                label = if (result.correct) result.celebrityName else "IT WAS… ${result.celebrityName}",
                modifier = Modifier.widthIn(max = 240.dp).fillMaxWidth(0.62f),
            )

            if (result.correct) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .background(Palette.Amber.copy(alpha = 0.16f), RoundedCornerShape(50))
                        .border(1.dp, Palette.Amber.copy(alpha = 0.4f), RoundedCornerShape(50))
                        .padding(horizontal = 20.dp, vertical = 9.dp),
                ) {
                    Text(
                        "${result.points} pts · ${String.format(Locale.US, "%.1f", result.seconds)}s",
                        style = rounded(22f, FontWeight.Black),
                        color = Palette.Amber,
                    )
                }
            } else {
                Text(
                    "There's always tomorrow.",
                    style = rounded(15f, FontWeight.Bold),
                    color = Color.White.copy(alpha = 0.55f),
                )
            }

            WorldStandingCard(daily = result.number)

            Text(
                "Next forehead in $countdown",
                style = rounded(13f, FontWeight.ExtraBold, 1f),
                color = Color.White.copy(alpha = 0.5f),
            )

            Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ArcadeButton(
                    "Share",
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent.createChooser(
                                    Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, shareText)
                                    },
                                    null,
                                ),
                            )
                        }
                    },
                    icon = Icons.Filled.Share,
                    modifier = Modifier.weight(1f),
                )
                ArcadeButton(
                    "Done",
                    onClick = { Haptics.tap(); onHome() },
                    style = ArcadeStyle.Coral,
                    icon = Icons.Filled.Home,
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .pressable { Haptics.tap(); onBoard() }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Icon(Icons.Filled.Public, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(18.dp))
                Text("See worldwide board", style = rounded(15f, FontWeight.ExtraBold), color = Color.White.copy(alpha = 0.85f))
            }
        }
        }
    }
}
