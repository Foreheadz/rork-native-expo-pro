package com.rork.foreheadz.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rork.foreheadz.services.CoinEconomy
import com.rork.foreheadz.services.CoinService
import com.rork.foreheadz.services.Haptics
import com.rork.foreheadz.services.SoundEngine
import com.rork.foreheadz.ui.theme.Palette
import com.rork.foreheadz.ui.theme.display
import com.rork.foreheadz.ui.theme.glow
import com.rork.foreheadz.ui.theme.hex
import com.rork.foreheadz.ui.theme.rounded
import kotlinx.coroutines.delay

/** Drawn gold coin: gradient face, deep amber rim, glint, and an optional shimmer sweep.
 *  Replaces the plain coin emoji everywhere coins appear. */
@Composable
fun GoldCoin(size: Dp, modifier: Modifier = Modifier, shimmer: Boolean = false) {
    val face = Brush.verticalGradient(listOf(hex(0xFFF3B0), hex(0xFFC53D), hex(0xE8940A)))
    val rim = Brush.verticalGradient(listOf(hex(0xB9770E), hex(0x8F5706)))
    Box(
        modifier
            .size(size)
            .shadow((size.value * 0.14f).dp, CircleShape, clip = false, ambientColor = Palette.Amber, spotColor = Palette.Amber)
            .clip(CircleShape)
            .background(face)
            .border((size.value * 0.085f).dp, rim, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .padding((size.value * 0.17f).dp)
                .border((size.value * 0.035f).dp, Color.White.copy(alpha = 0.35f), CircleShape),
        )
        // Glint highlight
        Box(
            Modifier
                .offset(x = -size * 0.17f, y = -size * 0.26f)
                .size(width = size * 0.26f, height = size * 0.13f)
                .graphicsLayer { rotationZ = -28f }
                .background(Color.White.copy(alpha = 0.8f), RoundedCornerShape(50)),
        )
        if (shimmer) {
            val sweep by rememberInfiniteTransition(label = "coinShimmer").animateFloat(
                initialValue = -1.1f,
                targetValue = 1.6f,
                animationSpec = infiniteRepeatable(tween(2600, delayMillis = 800, easing = LinearEasing)),
                label = "sweep",
            )
            Box(Modifier.fillMaxSize().clip(CircleShape)) {
                Box(
                    Modifier
                        .offset(x = size * sweep)
                        .fillMaxHeight()
                        .width(size * 0.3f)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.9f), Color.Transparent))),
                )
            }
        }
    }
}

/** Gold coin counter pill. Bounces whenever the balance changes; `glow` makes it
 *  stand out on the game screen. */
@Composable
fun CoinCounter(modifier: Modifier = Modifier, compact: Boolean = false, glow: Boolean = false) {
    val balance by CoinService.balance.collectAsStateWithLifecycle()
    // A fresh Animatable per balance change: starts bumped, springs back to rest.
    val bump = remember(balance) { Animatable(if (balance == 0) 1f else 1.18f) }
    LaunchedEffect(balance) {
        Haptics.tick(false)
        bump.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 400f))
    }
    Row(
        modifier
            .shadow(if (glow) 18.dp else 0.dp, RoundedCornerShape(50), clip = false, ambientColor = Palette.Amber, spotColor = Palette.Amber)
            .clip(RoundedCornerShape(50))
            .background(Palette.Amber.copy(alpha = 0.14f))
            .border(1.dp, Palette.Amber.copy(alpha = if (glow) 0.7f else 0.45f), RoundedCornerShape(50))
            .padding(horizontal = if (compact) 10.dp else 14.dp, vertical = if (compact) 5.dp else 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        GoldCoin(size = if (compact) 14.dp else 17.dp, shimmer = !compact)
        Text(
            "$balance",
            style = rounded(if (compact) 13f else 16f, FontWeight.Black),
            color = Color.White,
            modifier = Modifier.graphicsLayer {
                scaleX = bump.value
                scaleY = bump.value
            },
        )
    }
}

/** Gold "+3s" pill next to the timer: buys extra seconds with coins, once per round.
 *  Shows a one-time tooltip the first time it is usable. */
@Composable
fun TimeBoostPill(
    canBuy: Boolean,
    onBuy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(50)
    var showTip by remember { mutableStateOf(false) }
    LaunchedEffect(canBuy) {
        if (!canBuy || CoinService.hasSeenTimeBoostTip) return@LaunchedEffect
        delay(1200)
        showTip = true
        delay(5000)
        showTip = false
        CoinService.hasSeenTimeBoostTip = true
    }
    Box(modifier) {
        Column(
            modifier = Modifier
                .clip(shape)
                .background(Palette.Amber.copy(alpha = if (canBuy) 0.16f else 0.05f), shape)
                .border(1.dp, Palette.Amber.copy(alpha = if (canBuy) 0.5f else 0.12f), shape)
                .pressable(enabled = canBuy, onClick = {
                    showTip = false
                    CoinService.hasSeenTimeBoostTip = true
                    onBuy()
                })
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "+${CoinEconomy.TIME_BOOST_SECONDS}s",
                style = rounded(16f, FontWeight.Black),
                color = if (canBuy) Palette.Amber else Color.White.copy(alpha = 0.3f),
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                GoldCoin(10.dp)
                Text(
                    "${CoinEconomy.TIME_BOOST_COST} coins",
                    style = rounded(10f, FontWeight.ExtraBold),
                    color = if (canBuy) Palette.Amber else Color.White.copy(alpha = 0.3f),
                )
            }
        }
        AnimatedVisibility(
            visible = showTip,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Text(
                "Tap to spend ${CoinEconomy.TIME_BOOST_COST} coins for +${CoinEconomy.TIME_BOOST_SECONDS} seconds",
                style = rounded(11f, FontWeight.Bold),
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .offset(y = 48.dp)
                    .widthIn(max = 230.dp)
                    .pressable { showTip = false }
                    .background(Color.Black.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
                    .border(1.dp, Palette.Amber.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
    }
}

/** "+25 coins" style count-up row for the game-over screen. */
@Composable
fun CoinsEarnedRow(earned: Int, modifier: Modifier = Modifier) {
    var shown by remember { mutableIntStateOf(0) }
    val shape = RoundedCornerShape(50)
    LaunchedEffect(earned) {
        if (earned <= 0) return@LaunchedEffect
        SoundEngine.milestone()
        val steps = earned.coerceAtMost(30)
        for (i in 1..steps) {
            shown = (earned.toDouble() / steps * i).toInt().coerceAtMost(earned)
            delay(30)
        }
        shown = earned
    }
    Row(
        modifier
            .background(Palette.Amber.copy(alpha = 0.12f), shape)
            .border(1.dp, Palette.Amber.copy(alpha = 0.4f), shape)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        GoldCoin(19.dp, shimmer = true)
        Text("+$shown coins", style = rounded(16f, FontWeight.Black), color = Palette.Amber)
    }
}

/** "Free coins" secondary button: watch a short video for +25 coins. */
@Composable
fun FreeCoinsButton(onWatch: () -> Unit, modifier: Modifier = Modifier) {
    val usedToday by CoinService.coinVideosUsedToday.collectAsStateWithLifecycle()
    val left = (CoinEconomy.VIDEOS_PER_DAY - usedToday).coerceAtLeast(0)
    val hasVideos = left > 0
    val shape = RoundedCornerShape(50)
    Row(
        modifier
            .clip(shape)
            .background(Palette.Amber.copy(alpha = if (hasVideos) 0.12f else 0.05f), shape)
            .border(1.dp, Palette.Amber.copy(alpha = if (hasVideos) 0.35f else 0.12f), shape)
            .pressable(enabled = hasVideos, onClick = onWatch)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        GoldCoin(15.dp)
        Text(
            if (left > 0) "Free coins · $left left" else "No coins left today",
            style = rounded(15f, FontWeight.ExtraBold),
            color = if (hasVideos) Palette.Amber else Color.White.copy(alpha = 0.4f),
            maxLines = 1,
        )
    }
}

/** Once-a-day login bonus popup. */
@Composable
fun DailyBonusPopup(onDone: () -> Unit, modifier: Modifier = Modifier) {
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        SoundEngine.milestone()
        Haptics.success()
        appear.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 260f))
        delay(2200)
        appear.animateTo(0f, tween(250))
        onDone()
    }
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .padding(horizontal = 40.dp)
                .graphicsLayer {
                    val s = 0.7f + 0.3f * appear.value
                    scaleX = s
                    scaleY = s
                    alpha = appear.value.coerceIn(0f, 1f)
                }
                .background(hex(0x1A1005, 0.95f), shape)
                .border(1.5.dp, Palette.Amber.copy(alpha = 0.55f), shape)
                .padding(horizontal = 40.dp, vertical = 30.dp),
        ) {
            GoldCoin(54.dp, shimmer = true)
            Text(
                "DAILY BONUS!",
                style = display(26f).copy(brush = androidx.compose.ui.graphics.Brush.verticalGradient(listOf(hex(0xFDE68A), Palette.Amber))),
            )
            Text("+${CoinEconomy.DAILY_BONUS} coins", style = rounded(18f, FontWeight.Black), color = Color.White)
            Text("Come back tomorrow for more", style = rounded(12f, FontWeight.SemiBold), color = Color.White.copy(alpha = 0.5f))
        }
    }
}
