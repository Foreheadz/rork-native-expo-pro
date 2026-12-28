package com.rork.foreheadz.ui.screens

import com.rork.foreheadz.services.OfferCenter
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SportsKabaddi
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.FavoriteBorder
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rork.foreheadz.model.ForeheadLook
import com.rork.foreheadz.model.GameMode
import com.rork.foreheadz.model.Pack
import com.rork.foreheadz.model.Round
import com.rork.foreheadz.services.AdsService
import com.rork.foreheadz.services.Haptics
import com.rork.foreheadz.services.ScoreStore
import com.rork.foreheadz.services.SneakPeekPolicy
import com.rork.foreheadz.services.SoundEngine
import com.rork.foreheadz.services.StoreService
import com.rork.foreheadz.services.StoreState
import com.rork.foreheadz.ui.components.AnswerFlashView
import com.rork.foreheadz.ui.components.AnswerGrid
import com.rork.foreheadz.ui.components.ArcadeButton
import com.rork.foreheadz.ui.components.BigScreenEffect
import com.rork.foreheadz.ui.components.CircleIconButton
import com.rork.foreheadz.ui.components.MirrorTip
import com.rork.foreheadz.ui.components.WideMetrics
import com.rork.foreheadz.ui.components.isWideLayout
import com.rork.foreheadz.ui.components.ArcadeStyle
import com.rork.foreheadz.ui.components.Confetti
import com.rork.foreheadz.ui.components.ExtraLifeOffer
import com.rork.foreheadz.ui.components.FitScreen
import com.rork.foreheadz.ui.components.ForeheadCard
import com.rork.foreheadz.ui.components.GameBackground
import com.rork.foreheadz.ui.components.HighScoreBanner
import com.rork.foreheadz.ui.components.HintGrid
import com.rork.foreheadz.ui.components.MilestoneBanner
import com.rork.foreheadz.ui.components.RollingNumber
import com.rork.foreheadz.ui.components.StatPill
import com.rork.foreheadz.ui.components.pressable
import com.rork.foreheadz.ui.components.TimerBar
import com.rork.foreheadz.ui.components.UrgencyVignette
import com.rork.foreheadz.ui.theme.Palette
import com.rork.foreheadz.ui.theme.display
import com.rork.foreheadz.ui.theme.glow
import com.rork.foreheadz.ui.theme.hex
import com.rork.foreheadz.ui.theme.rounded
import com.rork.foreheadz.viewmodel.SoloGameViewModel
import com.rork.foreheadz.viewmodel.SoloPhase
import com.rork.foreheadz.viewmodel.SoloUiState

@Composable
fun SoloGameScreen(mode: GameMode, playerName: String, onHome: () -> Unit, onHeadToHead: () -> Unit) {
    val vm: SoloGameViewModel = viewModel(key = "solo_${mode.raw}_$playerName") { SoloGameViewModel(mode, playerName) }
    val s by vm.state.collectAsStateWithLifecycle()
    val store by StoreService.state.collectAsStateWithLifecycle()
    var confirmQuit by remember { mutableStateOf(false) }
    var shakeTick by remember { mutableIntStateOf(0) }
    val urgent = vm.isUrgent(s)
    val isWide = isWideLayout()

    BigScreenEffect()
    LaunchedEffect(s.timeLeft) { if (vm.isUrgent(s)) shakeTick++ }
    DisposableEffect(Unit) { onDispose { vm.stop() } }
    BackHandler(enabled = s.phase != SoloPhase.GameOver) { confirmQuit = true }

    Box(Modifier.fillMaxSize()) {
        GameBackground(mood = vm.mood(s))

        AnimatedContent(
            targetState = s.phase == SoloPhase.GameOver,
            transitionSpec = { (scaleIn(initialScale = 0.92f) + fadeIn()) togetherWith fadeOut() },
            label = "soloPhase",
        ) { over ->
            if (over) {
                SoloGameOver(
                    s = s,
                    playerName = vm.playerName,
                    isWide = isWide,
                    sneakPeek = s.sneakPeek,
                    store = store,
                    onSneakDecline = { vm.declineSneakPeek() },
                    onPlayAgain = { Haptics.thump(); AdsService.maybeShowInterstitial { vm.restart() } },
                    onHeadToHead = { AdsService.maybeShowInterstitial(onHeadToHead) },
                    onHome = { AdsService.maybeShowInterstitial(onHome) },
                )
            } else {
                Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
                    if (isWide) {
                        WidePlayfield(vm, s, onQuit = { confirmQuit = true }, modifier = Modifier.shake(shakeTick, urgent))
                    } else {
                        FitScreen(Modifier.fillMaxSize(), minScale = 0.6f, topAligned = true) {
                            Playfield(vm, s, onQuit = { confirmQuit = true }, modifier = Modifier.shake(shakeTick, urgent))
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
        s.milestone?.let { MilestoneBanner(it, onDone = vm::dismissMilestone) }
        if (s.showHighScoreBanner) {
            Box(Modifier.safeDrawingPadding()) { HighScoreBanner(onDone = vm::dismissHighScoreBanner) }
        }

        AnimatedVisibility(s.phase == SoloPhase.ContinueOffer, enter = fadeIn(), exit = fadeOut()) {
            ExtraLifeOffer(
                isBeatTheClock = mode == GameMode.BeatTheClock,
                secondsLeft = s.offerSecondsLeft,
                totalSeconds = SoloGameViewModel.OFFER_DURATION,
                livesLeftToday = AdsService.extraLivesLeftToday,
                isWatching = s.isWatchingAd,
                adsRemoved = store.hasRemoveAds,
                bonusSeconds = SoloGameViewModel.BONUS_SECONDS,
                onWatch = vm::acceptExtraLife,
                onDecline = vm::declineExtraLife,
            )
        }
        MirrorTip(isWide)
    }

    if (confirmQuit) {
        QuitDialog(
            title = "Quit this game?",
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
private fun Playfield(vm: SoloGameViewModel, s: SoloUiState, onQuit: () -> Unit, modifier: Modifier = Modifier) {
    val mode = vm.mode
    Column(
        modifier
            .widthIn(max = 480.dp)
            .fillMaxSize()
            .padding(horizontal = 18.dp)
            .padding(top = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Header(vm, s, onQuit)

        AnimatedContent(
            targetState = s.round,
            transitionSpec = { (scaleIn(spring(dampingRatio = 0.8f, stiffness = 260f), initialScale = 0.85f) + fadeIn()) togetherWith fadeOut() },
            contentKey = { it?.id },
            label = "card",
        ) { round ->
            ForeheadCard(
                portrait = round?.portrait,
                look = round?.look ?: ForeheadLook.Original,
                isLoading = s.phase == SoloPhase.Loading,
                modifier = Modifier.widthIn(max = 270.dp).fillMaxWidth(0.72f).padding(top = 4.dp, bottom = 14.dp),
            )
        }

        if (mode != GameMode.BeatTheClock) {
            Row(Modifier.padding(horizontal = 4.dp)) {
                TimerBar(timeLeft = s.timeLeft, totalTime = vm.totalTime, modifier = Modifier.weight(1f))
            }
        }

        val round = s.round
        if (round != null) {
            HintGrid(hints = round.hints, revealed = vm.revealedHints(s), blurred = mode == GameMode.Gauntlet)
            AnswerGrid(
                options = round.options,
                correctName = round.celebrity.name,
                selected = s.selectedOption,
                disabled = s.phase != SoloPhase.Playing,
                onSelect = vm::answer,
            )
        } else {
            Spacer(Modifier.weight(1f))
            Text("Loading round…", style = rounded(14f, FontWeight.Medium), color = Color.White.copy(alpha = 0.5f))
            Spacer(Modifier.weight(1f))
        }
    }
}

/** Landscape / TV layout: picture on the left, hints and answers on the right. */
@Composable
private fun WidePlayfield(vm: SoloGameViewModel, s: SoloUiState, onQuit: () -> Unit, modifier: Modifier = Modifier) {
    val mode = vm.mode
    Column(
        modifier
            .widthIn(max = 1100.dp)
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .padding(top = 4.dp, bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Header(vm, s, onQuit)

        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val metrics = WideMetrics(maxWidth, maxHeight)
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    AnimatedContent(
                        targetState = s.round,
                        transitionSpec = { (scaleIn(spring(dampingRatio = 0.8f, stiffness = 260f), initialScale = 0.85f) + fadeIn()) togetherWith fadeOut() },
                        contentKey = { it?.id },
                        label = "wideCard",
                    ) { round ->
                        ForeheadCard(
                            portrait = round?.portrait,
                            look = round?.look ?: ForeheadLook.Original,
                            isLoading = s.phase == SoloPhase.Loading,
                            modifier = Modifier.size(metrics.cardSide),
                        )
                    }
                    if (mode != GameMode.BeatTheClock) {
                        TimerBar(timeLeft = s.timeLeft, totalTime = vm.totalTime, modifier = Modifier.width(metrics.cardSide))
                    }
                }
                Spacer(Modifier.width(24.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val round = s.round
                    if (round != null) {
                        HintGrid(hints = round.hints, revealed = vm.revealedHints(s), blurred = mode == GameMode.Gauntlet, tileHeight = metrics.tileHeight)
                        AnswerGrid(
                            options = round.options,
                            correctName = round.celebrity.name,
                            selected = s.selectedOption,
                            disabled = s.phase != SoloPhase.Playing,
                            onSelect = vm::answer,
                            tileHeight = metrics.tileHeight,
                        )
                    } else {
                        Text("Loading round…", style = rounded(16f, FontWeight.Medium), color = Color.White.copy(alpha = 0.5f))
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(vm: SoloGameViewModel, s: SoloUiState, onQuit: () -> Unit) {
    val mode = vm.mode
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            CircleIconButton(onClick = onQuit)
            Spacer(Modifier.size(6.dp))
            if (mode == GameMode.BeatTheClock) {
                val low = s.timeLeft <= 10
                val color = if (low) hex(0xF87171) else Color.White
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Timer, null, tint = color, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.size(4.dp))
                    RollingNumber(
                        value = s.timeLeft,
                        style = rounded(20f, FontWeight.Black).copy(shadow = if (low) glow(Palette.Red.copy(alpha = 0.8f), 10f) else null),
                        color = color,
                        suffix = "s",
                    )
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    repeat(3) { index -> Heart(filled = index < s.lives) }
                }
            }
        }

        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                RollingNumber(value = s.score, style = rounded(22f, FontWeight.Black), color = Color.White)
                if (s.streak >= 2) {
                    Text("🔥 ${s.streak}", style = rounded(11f, FontWeight.ExtraBold), color = Palette.Amber)
                } else {
                    Text("PTS", style = rounded(10f, FontWeight.Bold), color = Color.White.copy(alpha = 0.45f))
                }
            }
        }

        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            val max = mode.maxRounds
            Text(
                if (max != null) "ROUND ${s.roundNumber}/$max" else "ROUND ${s.roundNumber}",
                style = rounded(10f, FontWeight.Bold, 1f),
                color = Color.White.copy(alpha = 0.45f),
            )
        }
    }
}

@Composable
private fun Heart(filled: Boolean) {
    val scale by animateFloatAsState(if (filled) 1f else 0.85f, spring(dampingRatio = 0.4f, stiffness = 500f), label = "heart")
    Icon(
        if (filled) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
        contentDescription = null,
        tint = if (filled) hex(0xF43F5E) else Color.White.copy(alpha = 0.25f),
        modifier = Modifier.size(20.dp).graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
    )
}

@Composable
private fun SoloGameOver(
    s: SoloUiState,
    playerName: String,
    isWide: Boolean,
    sneakPeek: Round?,
    store: StoreState,
    onSneakDecline: () -> Unit,
    onPlayAgain: () -> Unit,
    onHeadToHead: () -> Unit,
    onHome: () -> Unit,
) {
    LaunchedEffect(Unit) { OfferCenter.offerBundleAfterGame(hasSneakPeek = sneakPeek != null) }
    val highScore by ScoreStore.highScore.collectAsStateWithLifecycle()
    val bounce = rememberBounce()
    val shape = RoundedCornerShape(24.dp)
    if (isWide) {
        WideSoloGameOver(s, playerName, highScore, bounce, sneakPeek, store, onSneakDecline, onPlayAgain, onHeadToHead, onHome)
        return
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
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Text(
                    "🏆",
                    style = rounded(76f).copy(shadow = glow(Palette.Amber.copy(alpha = 0.7f), 30f)),
                    modifier = Modifier.padding(top = 12.dp).graphicsLayer {
                        scaleX = bounce
                        scaleY = bounce
                    },
                )
                Text(
                    "GAME OVER",
                    style = display(48f).copy(brush = Palette.GoldGradient, shadow = glow(Palette.Amber.copy(alpha = 0.5f), 24f)),
                    maxLines = 1,
                )
                Text(
                    playerName,
                    style = rounded(13f, FontWeight.Bold, 1f),
                    color = Color.White.copy(alpha = 0.5f),
                    maxLines = 1,
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .background(Color.White.copy(alpha = 0.05f), shape)
                        .border(1.dp, Color.White.copy(alpha = 0.1f), shape)
                        .padding(horizontal = 40.dp, vertical = 18.dp),
                ) {
                    Text("FINAL SCORE", style = rounded(11f, FontWeight.Bold, 3f), color = Color.White.copy(alpha = 0.45f))
                    RollingNumber(value = s.score, style = display(54f), color = Color.White)
                    Text("pts", style = rounded(12f, FontWeight.Medium), color = Color.White.copy(alpha = 0.35f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatPill("${s.correctCount} correct", icon = Icons.Filled.CheckCircle, tint = Palette.Emerald)
                    StatPill("Best streak ${s.bestStreak}", icon = Icons.Filled.LocalFireDepartment, tint = Palette.Amber)
                }
                if (s.isNewHighScore && s.score > 0) {
                    Text("🎉 NEW HIGH SCORE!", style = rounded(15f, FontWeight.Black, 1.5f), color = Palette.Amber)
                } else if (highScore > 0) {
                    Text("Best: $highScore pts", style = rounded(13f, FontWeight.Bold), color = Color.White.copy(alpha = 0.4f))
                }
                sneakPeek?.sneakPack?.let { SneakPeekCard(it, sneakPeek.celebrity.name, store, onSneakDecline) }

                Column(
                    Modifier.padding(top = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    ArcadeButton("Play Again", onClick = onPlayAgain, icon = Icons.Filled.Refresh)
                    Box(
                        Modifier
                            .padding(vertical = 2.dp)
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.08f)))),
                    )
                    ArcadeButton("Head to Head", onClick = onHeadToHead, style = ArcadeStyle.Coral, icon = Icons.Filled.SportsKabaddi)
                    HomeLink(onClick = onHome)
                }
            }
        }
    }
}

/** Landscape game over: trophy and score on the left, stats and buttons on the right. */
@Composable
private fun WideSoloGameOver(
    s: SoloUiState,
    playerName: String,
    highScore: Int,
    bounce: Float,
    sneakPeek: Round?,
    store: StoreState,
    onSneakDecline: () -> Unit,
    onPlayAgain: () -> Unit,
    onHeadToHead: () -> Unit,
    onHome: () -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.Center) {
        Row(
            Modifier.widthIn(max = 1000.dp).fillMaxSize().padding(horizontal = 32.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(40.dp),
        ) {
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "🏆",
                    style = rounded(60f).copy(shadow = glow(Palette.Amber.copy(alpha = 0.7f), 30f)),
                    modifier = Modifier.graphicsLayer {
                        scaleX = bounce
                        scaleY = bounce
                    },
                )
                Text("GAME OVER", style = display(40f).copy(brush = Palette.GoldGradient, shadow = glow(Palette.Amber.copy(alpha = 0.5f), 24f)), maxLines = 1)
                Text(playerName, style = rounded(13f, FontWeight.Bold, 1f), color = Color.White.copy(alpha = 0.5f), maxLines = 1)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .background(Color.White.copy(alpha = 0.05f), shape)
                        .border(1.dp, Color.White.copy(alpha = 0.1f), shape)
                        .padding(horizontal = 40.dp, vertical = 12.dp),
                ) {
                    Text("FINAL SCORE", style = rounded(11f, FontWeight.Bold, 3f), color = Color.White.copy(alpha = 0.45f))
                    RollingNumber(value = s.score, style = display(54f), color = Color.White)
                }
            }
            Column(
                Modifier.widthIn(max = 380.dp).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatPill("${s.correctCount} correct", icon = Icons.Filled.CheckCircle, tint = Palette.Emerald)
                    StatPill("Best streak ${s.bestStreak}", icon = Icons.Filled.LocalFireDepartment, tint = Palette.Amber)
                }
                if (s.isNewHighScore && s.score > 0) {
                    Text("🎉 NEW HIGH SCORE!", style = rounded(15f, FontWeight.Black, 1.5f), color = Palette.Amber)
                } else if (highScore > 0) {
                    Text("Best: $highScore pts", style = rounded(13f, FontWeight.Bold), color = Color.White.copy(alpha = 0.4f))
                }
                sneakPeek?.sneakPack?.let { SneakPeekCard(it, sneakPeek.celebrity.name, store, onSneakDecline) }
                ArcadeButton("Play Again", onClick = onPlayAgain, icon = Icons.Filled.Refresh)
                ArcadeButton("Head to Head", onClick = onHeadToHead, style = ArcadeStyle.Coral, icon = Icons.Filled.SportsKabaddi)
                HomeLink(onClick = onHome)
            }
        }
    }
}

/** Game-over unlock card for the round's sneak peek: which pack, who they met, and the
 *  one-tap unlock. Quiet on purpose — no interruption during play. */
@Composable
private fun SneakPeekCard(pack: Pack, metName: String, store: StoreState, onDecline: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    val owned = pack.id in store.ownedPacks
    LaunchedEffect(pack.id) { Haptics.tap() }
    LaunchedEffect(owned) { if (owned) SneakPeekPolicy.recordPurchase() }
    Column(
        Modifier
            .fillMaxWidth()
            .background(Color.White.copy(alpha = 0.05f), shape)
            .border(1.dp, Palette.Amber.copy(alpha = 0.55f), shape)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            "SNEAK PEEK · ${pack.emoji} ${pack.title}",
            style = rounded(11f, FontWeight.Black, 2f),
            color = Palette.Amber,
        )
        Text(
            "You met $metName",
            style = rounded(18f, FontWeight.Black, 1f),
            color = Color.White,
            maxLines = 1,
        )
        if (owned) {
            Text("Unlocked ✓", style = rounded(16f, FontWeight.Black, 2f), color = Palette.Emerald)
        } else {
            ArcadeButton(
                "Unlock all ${pack.names.size} faces",
                onClick = { StoreService.purchase(pack.id) },
                style = ArcadeStyle.Coral,
                icon = Icons.Filled.Lock,
                enabled = !store.isPurchasing,
            )
            Text(
                StoreService.priceText(pack.id, store.offerings, "$0.99"),
                style = rounded(12f, FontWeight.Bold, 1f),
                color = Color.White.copy(alpha = 0.45f),
            )
        }
        Text(
            "Not now",
            style = rounded(13f, FontWeight.Bold),
            color = Color.White.copy(alpha = 0.45f),
            modifier = Modifier.pressable { onDecline() }.padding(horizontal = 16.dp, vertical = 4.dp),
        )
    }
}
