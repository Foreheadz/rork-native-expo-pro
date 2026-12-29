package com.rork.foreheadz.ui.screens

import com.rork.foreheadz.services.OfferCenter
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
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import com.rork.foreheadz.services.OrientationController
import com.rork.foreheadz.ui.components.AnswerFlashView
import com.rork.foreheadz.ui.components.AnswerGrid
import com.rork.foreheadz.ui.components.ArcadeButton
import com.rork.foreheadz.ui.components.ArcadeStyle
import com.rork.foreheadz.ui.components.BigScreenButton
import com.rork.foreheadz.ui.components.BigScreenEffect
import com.rork.foreheadz.ui.components.MirrorTip
import com.rork.foreheadz.ui.components.WideMetrics
import com.rork.foreheadz.ui.components.isWideLayout
import com.rork.foreheadz.ui.components.CircleIconButton
import com.rork.foreheadz.ui.components.Confetti
import com.rork.foreheadz.ui.components.FitScreen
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
    val isWide = isWideLayout()

    BigScreenEffect()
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
                    TeamPhase.Handoff -> if (isWide) WideHandoff(vm, s, onQuit = { confirmQuit = true }) else Handoff(vm, s, onQuit = { confirmQuit = true })
                    TeamPhase.Playing -> if (isWide) {
                        WidePlayfield(vm, s, onQuit = { confirmQuit = true }, modifier = Modifier.shake(shakeTick, s.isUrgent))
                    } else {
                        FitScreen(Modifier.fillMaxSize(), minScale = 0.6f, topAligned = true) {
                            Playfield(vm, s, onQuit = { confirmQuit = true }, modifier = Modifier.shake(shakeTick, s.isUrgent))
                        }
                    }
                    TeamPhase.TurnResult -> if (isWide) WideTurnResult(vm, s) else TurnResultView(vm, s)
                    TeamPhase.GameOver -> GameOver(
                        vm,
                        s,
                        isWide = isWide,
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
        MirrorTip(isWide)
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
        Row(Modifier.fillMaxWidth()) {
            CircleIconButton(onClick = onQuit)
            TvButton()
        }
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
private fun TvButton() {
    val tvOn by OrientationController.isLandscapeLocked.collectAsStateWithLifecycle()
    BigScreenButton(isOn = tvOn)
}

@Composable
private fun WideHandoff(vm: TeamGameViewModel, s: TeamUiState, onQuit: () -> Unit) {
    val tint = TeamColors[s.activeTeam]
    Column(Modifier.widthIn(max = 1000.dp).fillMaxSize().padding(horizontal = 24.dp).padding(bottom = 12.dp)) {
        Row(Modifier.fillMaxWidth()) {
            CircleIconButton(onClick = onQuit)
            TvButton()
        }
        Row(
            Modifier.fillMaxWidth().weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(40.dp),
        ) {
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("ROUND ${s.currentRound} OF ${vm.totalRounds}", style = rounded(14f, FontWeight.Black, 3f), color = Color.White.copy(alpha = 0.5f))
                Text("PASS THE PHONE TO", style = rounded(16f, FontWeight.Bold, 2f), color = Color.White.copy(alpha = 0.7f))
                Text(
                    vm.teams[s.activeTeam],
                    style = display(56f).copy(shadow = glow(tint.copy(alpha = 0.8f), 24f)),
                    color = tint,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(Modifier.widthIn(max = 380.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(22.dp)) {
                Scoreboard(vm.teams, s.scores, TeamColors, s.activeTeam)
                ArcadeButton(
                    "Go! 30 seconds",
                    onClick = vm::startTurn,
                    style = if (s.activeTeam == 0) ArcadeStyle.Purple else ArcadeStyle.Coral,
                    icon = Icons.Filled.Bolt,
                )
            }
        }
    }
}

@Composable
private fun PlayHeader(vm: TeamGameViewModel, s: TeamUiState, onQuit: () -> Unit, modifier: Modifier = Modifier) {
    val tint = TeamColors[s.activeTeam]
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        CircleIconButton(onClick = onQuit)
        TvButton()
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
}

/** Both team totals, always visible on the big screen. */
@Composable
private fun MiniScores(vm: TeamGameViewModel, s: TeamUiState) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        vm.teams.forEachIndexed { index, name ->
            val active = index == s.activeTeam
            Row(
                Modifier
                    .background(TeamColors[index].copy(alpha = if (active) 0.22f else 0.07f), CircleShape)
                    .border(1.dp, TeamColors[index].copy(alpha = if (active) 0.7f else 0.2f), CircleShape)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(8.dp).background(TeamColors[index], CircleShape))
                Spacer(Modifier.width(6.dp))
                Text(
                    name,
                    style = rounded(12f, FontWeight.ExtraBold),
                    color = Color.White.copy(alpha = 0.75f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 90.dp),
                )
                Spacer(Modifier.width(6.dp))
                RollingNumber(value = s.scores[index], style = rounded(15f, FontWeight.Black), color = Color.White)
            }
        }
    }
}

/** Landscape / TV layout: picture on the left, hints and answers on the right. */
@Composable
private fun WidePlayfield(vm: TeamGameViewModel, s: TeamUiState, onQuit: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .widthIn(max = 1100.dp)
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .padding(top = 4.dp, bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            PlayHeader(vm, s, onQuit, Modifier.weight(1f))
            Spacer(Modifier.width(16.dp))
            MiniScores(vm, s)
        }
        TimerBar(timeLeft = s.timeLeft, totalTime = TeamGameViewModel.TURN_TIME, modifier = Modifier.padding(horizontal = 4.dp))
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val metrics = WideMetrics(maxWidth, maxHeight)
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                AnimatedContent(
                    targetState = s.round,
                    transitionSpec = { (scaleIn(spring(dampingRatio = 0.8f, stiffness = 260f), initialScale = 0.85f) + fadeIn()) togetherWith fadeOut() },
                    contentKey = { it?.id },
                    label = "wideTeamCard",
                ) { round ->
                    ForeheadCard(
                        portrait = round?.portrait,
                        look = round?.look ?: ForeheadLook.Original,
                        isLoading = round == null || (s.isAdvancing && s.flash == null),
                        modifier = Modifier.size(metrics.cardSide).padding(bottom = 14.dp),
                    )
                }
                Spacer(Modifier.width(24.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val round = s.round
                    if (round != null) {
                        HintGrid(hints = round.hints, revealed = if (s.isAdvancing) 0 else s.revealedHints, tileHeight = metrics.tileHeight)
                        AnswerGrid(
                            options = round.options,
                            correctName = round.celebrity.name,
                            selected = null,
                            disabled = s.isAdvancing,
                            onSelect = vm::answer,
                            tileHeight = metrics.tileHeight,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Playfield(vm: TeamGameViewModel, s: TeamUiState, onQuit: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .widthIn(max = 480.dp)
            .fillMaxSize()
            .padding(horizontal = 18.dp)
            .padding(top = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        PlayHeader(vm, s, onQuit, Modifier.fillMaxWidth())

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

        ResultsList(s, Modifier.weight(1f, fill = false).heightIn(max = 260.dp))

        Scoreboard(vm.teams, s.scores, TeamColors, s.activeTeam)
        ArcadeButton(nextLabel, onClick = { nextTurnTapped(vm, s) })
    }
}

/** Next Round after Team 2 finished a round shows an ad first (both teams done), then the next round starts. */
private fun nextTurnTapped(vm: TeamGameViewModel, s: TeamUiState) {
    val roundBoundary = s.activeTeam == 1 && s.currentRound < vm.totalRounds
    if (roundBoundary) AdsService.showInterstitialNow { vm.nextTurn() } else vm.nextTurn()
}

private fun nextTurnLabel(vm: TeamGameViewModel, s: TeamUiState): String = when {
    s.activeTeam == 0 -> "${vm.teams[1]}'s Turn"
    s.currentRound >= vm.totalRounds -> "See Results"
    else -> "Next Round"
}

@Composable
private fun ResultsList(s: TeamUiState, modifier: Modifier = Modifier) {
    Column(
        modifier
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
}

@Composable
private fun WideTurnResult(vm: TeamGameViewModel, s: TeamUiState) {
    val tint = TeamColors[s.activeTeam]
    Row(
        Modifier.widthIn(max = 1000.dp).fillMaxSize().padding(horizontal = 28.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(36.dp),
    ) {
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("TIME'S UP!", style = display(44f).copy(shadow = glow(tint.copy(alpha = 0.8f), 20f)), color = Color.White)
            Text(vm.teams[s.activeTeam], style = rounded(22f, FontWeight.Black), color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(if (s.turnScore >= 0) "+${s.turnScore}" else "${s.turnScore}", style = display(64f), color = Color.White)
                Spacer(Modifier.size(6.dp))
                Text("pts", style = rounded(22f, FontWeight.Bold), color = Color.White.copy(alpha = 0.5f), modifier = Modifier.padding(bottom = 12.dp))
            }
            Scoreboard(vm.teams, s.scores, TeamColors, s.activeTeam)
        }
        Column(
            Modifier.widthIn(max = 380.dp).fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
        ) {
            ResultsList(s, Modifier.weight(1f, fill = false))
            ArcadeButton(nextTurnLabel(vm, s), onClick = { nextTurnTapped(vm, s) })
        }
    }
}

@Composable
private fun GameOver(vm: TeamGameViewModel, s: TeamUiState, isWide: Boolean, onRematch: () -> Unit, onHome: () -> Unit) {
    LaunchedEffect(Unit) { OfferCenter.offerBundleAfterGame(hasSneakPeek = false) }
    val winner = s.winnerIndex
    val bounce = rememberBounce()
    if (isWide) {
        Row(
            Modifier.widthIn(max = 1000.dp).fillMaxSize().padding(horizontal = 28.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(40.dp),
        ) {
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (winner == null) "🤝" else "👑",
                    style = rounded(64f).copy(shadow = glow(Palette.Amber.copy(alpha = 0.7f), 30f)),
                    modifier = Modifier.graphicsLayer {
                        scaleX = bounce
                        scaleY = bounce
                    },
                )
                if (winner != null) {
                    Text(
                        vm.teams[winner],
                        style = display(48f).copy(shadow = glow(TeamColors[winner].copy(alpha = 0.8f), 24f)),
                        color = TeamColors[winner],
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text("WINS!", style = display(40f).copy(brush = Palette.GoldGradient))
                } else {
                    Text("IT'S A TIE!", style = display(48f), color = Color.White)
                }
            }
            Column(Modifier.widthIn(max = 380.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Scoreboard(vm.teams, s.scores, TeamColors, activeTeam = winner ?: -1)
                ArcadeButton("Rematch", onClick = onRematch, style = ArcadeStyle.Coral, icon = Icons.Filled.Refresh)
                HomeLink(onClick = onHome)
            }
        }
        return
    }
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
