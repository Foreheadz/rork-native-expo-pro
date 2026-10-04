package com.rork.foreheadz.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rork.foreheadz.model.ForeheadLook
import com.rork.foreheadz.services.AdsService
import com.rork.foreheadz.ui.components.AnswerFlashView
import com.rork.foreheadz.ui.components.AnswerGrid
import com.rork.foreheadz.ui.components.ArcadeButton
import com.rork.foreheadz.ui.components.ArcadeStyle
import com.rork.foreheadz.ui.components.CircleIconButton
import com.rork.foreheadz.ui.components.Confetti
import com.rork.foreheadz.ui.components.ForeheadCard
import com.rork.foreheadz.ui.components.GameBackground
import com.rork.foreheadz.ui.components.HintGrid
import com.rork.foreheadz.ui.components.MilestoneBanner
import com.rork.foreheadz.ui.components.RollingNumber
import com.rork.foreheadz.ui.components.TimerBar
import com.rork.foreheadz.ui.components.UrgencyVignette
import com.rork.foreheadz.ui.theme.Palette
import com.rork.foreheadz.ui.theme.display
import com.rork.foreheadz.ui.theme.glow
import com.rork.foreheadz.ui.theme.rounded
import com.rork.foreheadz.viewmodel.TeamGameViewModel
import com.rork.foreheadz.viewmodel.TeamPhase
import com.rork.foreheadz.viewmodel.TeamUiState

private val TeamColors = listOf(Palette.Purple, Palette.TeamPink)

@Composable
fun TeamGameScreen(team1: String, team2: String, rounds: Int, onHome: () -> Unit) {
    val vm: TeamGameViewModel = viewModel(key = "team_${team1}_${team2}_$rounds") { TeamGameViewModel(team1, team2, rounds) }
    val s by vm.state.collectAsStateWithLifecycle()
    var confirmQuit by remember { mutableStateOf(false) }
    var shakeTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(s.timeLeft) { if (s.isUrgent) shakeTick++ }
    DisposableEffect(Unit) { onDispose { vm.stop() } }
    BackHandler(enabled = s.phase != TeamPhase.GameOver) { confirmQuit = true }

    Box(Modifier.fillMaxSize()) {
        GameBackground(mood = s.mood)

        AnimatedContent(
            targetState = s.phase,
            transitionSpec = {
                (scaleIn(spring(dampingRatio = 0.8f, stiffness = 220f), initialScale = 0.9f) + fadeIn()) togetherWith fadeOut(tween(150))
            },
            label = "teamPhase",
        ) { phase ->
            Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
                when (phase) {
                    TeamPhase.Preparing -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Palette.Purple)
                    }
                    TeamPhase.Handoff -> Handoff(vm, s, onQuit = { confirmQuit = true })
                    TeamPhase.Playing -> Playfield(vm, s, onQuit = { confirmQuit = true }, modifier = Modifier.shake(shakeTick, s.isUrgent))
                    TeamPhase.TurnResult -> TurnResultView(vm, s)
                    TeamPhase.GameOver -> GameOver(
                        vm,
                        s,
                        onRematch = { AdsService.maybeShowInterstitial { vm.rematch() } },
                        onHome = { AdsService.maybeShowInterstitial(onHome) },
                    )
                }
            }
        }

        if (s.isUrgent) UrgencyVignette()
        Confetti(trigger = s.confettiTrigger)
        AnimatedVisibility(s.flash != null, enter = fadeIn(tween(150)), exit = fadeOut(tween(150))) {
            val flash = s.flash
            if (flash != null) AnswerFlashView(flash)
        }
        s.milestone?.let { MilestoneBanner(it, onDone = vm::dismissMilestone) }
    }

    if (confirmQuit) {
        QuitDialog(
            title = "Quit this battle?",
            onQuit = {
                confirmQuit = false
                vm.stop()
                onHome()
            },
            onDismiss = { confirmQuit = false },
        )
    }
}

@Composable
private fun PhaseColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .widthIn(max = 460.dp)
            .fillMaxSize()
            .padding(horizontal = 24.dp)
            .padding(bottom = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) { content() }
}

@Composable
private fun Handoff(vm: TeamGameViewModel, s: TeamUiState, onQuit: () -> Unit) {
    val tint = TeamColors[s.activeTeam]
    PhaseColumn {
        Row(Modifier.fillMaxWidth()) { CircleIconButton(onClick = onQuit) }
        Spacer(Modifier.weight(1f))
        Text("ROUND ${s.currentRound} OF ${vm.totalRounds}", style = rounded(13f, FontWeight.Black, 3f), color = Color.White.copy(alpha = 0.5f))
        Text("PASS THE PHONE TO", style = rounded(15f, FontWeight.Bold, 2f), color = Color.White.copy(alpha = 0.7f))
        Text(
            vm.teams[s.activeTeam],
            style = display(46f).copy(shadow = glow(tint.copy(alpha = 0.8f), 24f)),
            color = tint,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Scoreboard(vm.teams, s.scores, TeamColors, s.activeTeam)
        Spacer(Modifier.weight(1f))
        ArcadeButton(
            "Go! 30 seconds",
            onClick = vm::startTurn,
            style = if (s.activeTeam == 0) ArcadeStyle.Purple else ArcadeStyle.Coral,
            icon = Icons.Filled.Bolt,
        )
    }
}

@Composable
private fun Playfield(vm: TeamGameViewModel, s: TeamUiState, onQuit: () -> Unit, modifier: Modifier = Modifier) {
    val tint = TeamColors[s.activeTeam]
    Column(
        modifier
            .widthIn(max = 480.dp)
            .fillMaxSize()
            .padding(horizontal = 18.dp)
            .padding(top = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            CircleIconButton(onClick = onQuit)
            Spacer(Modifier.size(6.dp))
            Column(Modifier.weight(1f)) {
                Text(vm.teams[s.activeTeam], style = rounded(16f, FontWeight.Black), color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("ROUND ${s.currentRound}/${vm.totalRounds}", style = rounded(10f, FontWeight.Bold, 1f), color = Color.White.copy(alpha = 0.45f))
            }
            Column(horizontalAlignment = Alignment.End) {
                RollingNumber(value = s.scores[s.activeTeam], style = rounded(22f, FontWeight.Black), color = Color.White)
                Text(
                    if (s.streak >= 2) "🔥 ${s.streak}" else "PTS",
                    style = rounded(10f, FontWeight.ExtraBold),
                    color = if (s.streak >= 2) Palette.Amber else Color.White.copy(alpha = 0.45f),
                )
            }
        }

        TimerBar(timeLeft = s.timeLeft, totalTime = TeamGameViewModel.TURN_TIME, modifier = Modifier.padding(horizontal = 4.dp))

        AnimatedContent(
            targetState = s.round,
            transitionSpec = { (scaleIn(spring(dampingRatio = 0.8f, stiffness = 260f), initialScale = 0.85f) + fadeIn()) togetherWith fadeOut() },
            contentKey = { it?.id },
            label = "teamCard",
        ) { round ->
            ForeheadCard(
                portrait = round?.portrait,
                look = round?.look ?: ForeheadLook.Original,
                isLoading = round == null || (s.isAdvancing && s.flash == null),
                modifier = Modifier.widthIn(max = 270.dp).fillMaxWidth(0.72f).padding(top = 4.dp, bottom = 18.dp),
            )
        }

        val round = s.round
        if (round != null) {
            HintGrid(hints = round.hints, revealed = if (s.isAdvancing) 0 else s.revealedHints)
            AnswerGrid(
                options = round.options,
                correctName = round.celebrity.name,
                selected = null,
                disabled = s.isAdvancing,
                onSelect = vm::answer,
            )
        }
    }
}

@Composable
private fun TurnResultView(vm: TeamGameViewModel, s: TeamUiState) {
    val tint = TeamColors[s.activeTeam]
    val nextLabel = when {
        s.activeTeam == 0 -> "${vm.teams[1]}'s Turn"
        s.currentRound >= vm.totalRounds -> "See Results"
        else -> "Next Round"
    }
    Column(
        Modifier
            .widthIn(max = 460.dp)
            .fillMaxSize()
            .padding(horizontal = 24.dp)
            .padding(top = 10.dp, bottom = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Spacer(Modifier.size(10.dp))
        Text("TIME'S UP!", style = display(40f).copy(shadow = glow(tint.copy(alpha = 0.8f), 20f)), color = Color.White)
        Text(vm.teams[s.activeTeam], style = rounded(20f, FontWeight.Black), color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(if (s.turnScore >= 0) "+${s.turnScore}" else "${s.turnScore}", style = display(60f), color = Color.White)
            Spacer(Modifier.size(6.dp))
            Text("pts", style = rounded(22f, FontWeight.Bold), color = Color.White.copy(alpha = 0.5f), modifier = Modifier.padding(bottom = 12.dp))
        }

        Column(
            Modifier
                .weight(1f, fill = false)
                .heightIn(max = 260.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (s.turnResults.isEmpty()) {
                Text("No guesses this turn", style = rounded(14f, FontWeight.Medium), color = Color.White.copy(alpha = 0.4f))
            }
            s.turnResults.forEach { result ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        if (result.correct) Icons.Filled.CheckCircle else Icons.Filled.Cancel,
                        null,
                        tint = if (result.correct) Palette.Emerald else Palette.Red,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.size(10.dp))
                    Text(result.name, style = rounded(15f, FontWeight.SemiBold), color = Color.White.copy(alpha = 0.85f))
                }
            }
        }

        Scoreboard(vm.teams, s.scores, TeamColors, s.activeTeam)
        ArcadeButton(nextLabel, onClick = vm::nextTurn)
    }
}

@Composable
private fun GameOver(vm: TeamGameViewModel, s: TeamUiState, onRematch: () -> Unit, onHome: () -> Unit) {
    val winner = s.winnerIndex
    val bounce = rememberBounce()
    PhaseColumn {
        Spacer(Modifier.weight(1f))
        Text(
            if (winner == null) "🤝" else "👑",
            style = rounded(80f).copy(shadow = glow(Palette.Amber.copy(alpha = 0.7f), 30f)),
            modifier = Modifier.graphicsLayer {
                scaleX = bounce
                scaleY = bounce
            },
        )
        if (winner != null) {
            Text(
                vm.teams[winner],
                style = display(42f).copy(shadow = glow(TeamColors[winner].copy(alpha = 0.8f), 24f)),
                color = TeamColors[winner],
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text("WINS!", style = display(36f).copy(brush = Palette.GoldGradient))
        } else {
            Text("IT'S A TIE!", style = display(42f), color = Color.White)
        }
        Scoreboard(vm.teams, s.scores, TeamColors, activeTeam = winner ?: -1)
        Spacer(Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            ArcadeButton("Rematch", onClick = onRematch, style = ArcadeStyle.Coral, icon = Icons.Filled.Refresh)
            HomeLink(onClick = onHome)
        }
    }
}
