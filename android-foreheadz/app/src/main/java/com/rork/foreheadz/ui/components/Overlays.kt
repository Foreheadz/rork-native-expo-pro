package com.rork.foreheadz.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rork.foreheadz.model.AnswerFlash
import com.rork.foreheadz.model.FlashKind
import com.rork.foreheadz.model.StreakMilestone
import com.rork.foreheadz.services.AdsService
import com.rork.foreheadz.services.Haptics
import com.rork.foreheadz.ui.theme.Palette
import com.rork.foreheadz.ui.theme.display
import com.rork.foreheadz.ui.theme.glow
import com.rork.foreheadz.ui.theme.hex
import com.rork.foreheadz.ui.theme.rounded
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** CORRECT! / WRONG! / TIME'S UP! flash revealing the answer by name only. */
@Composable
fun AnswerFlashView(flash: AnswerFlash, modifier: Modifier = Modifier) {
    val isCorrect = flash.kind == FlashKind.Correct
    val tint = if (isCorrect) Palette.Emerald else Palette.Red
    val title = when (flash.kind) {
        FlashKind.Correct -> "CORRECT!"
        FlashKind.Wrong -> "WRONG!"
        FlashKind.Timeout -> "TIME'S UP!"
    }
    val appear = remember(flash.id) { Animatable(0f) }
    LaunchedEffect(flash.id) { appear.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 320f)) }

    Box(
        modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    listOf(tint.copy(alpha = 0.45f), (if (isCorrect) hex(0x001E0A) else hex(0x1E0000)).copy(alpha = 0.88f)),
                    radius = 1100f,
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier
                .padding(horizontal = 32.dp)
                .graphicsLayer {
                    val s = 0.6f + 0.4f * appear.value
                    scaleX = s
                    scaleY = s
                    translationY = (1 - appear.value) * 30.dp.toPx()
                },
        ) {
            Box(
                Modifier
                    .size(108.dp)
                    .shadow(30.dp, CircleShape, ambientColor = tint, spotColor = tint)
                    .background(
                        Brush.linearGradient(
                            if (isCorrect) listOf(Palette.Emerald, hex(0x059669)) else listOf(hex(0xF87171), hex(0xDC2626)),
                        ),
                        CircleShape,
                    )
                    .border(4.dp, Color.White.copy(alpha = 0.9f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(if (isCorrect) Icons.Filled.Check else Icons.Filled.Close, null, tint = Color.White, modifier = Modifier.size(52.dp))
            }
            Text(title, style = display(46f).copy(shadow = glow(tint, 24f)), color = Color.White)
            Text(
                flash.name,
                style = rounded(30f, FontWeight.Black).copy(shadow = glow(tint, 14f)),
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
            if (isCorrect && flash.points > 0) {
                Row(
                    Modifier
                        .background(Palette.Amber.copy(alpha = 0.18f), CircleShape)
                        .border(1.dp, Palette.Amber.copy(alpha = 0.35f), CircleShape)
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.EmojiEvents, null, tint = Palette.Amber, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("+${flash.points} pts", style = rounded(24f, FontWeight.Black), color = Palette.Amber)
                }
            } else if (flash.points < 0) {
                Text("${flash.points} pts", style = rounded(18f, FontWeight.Black), color = hex(0xFCA5A5))
            }
        }
    }
}

/** "3 STREAK! +50" style banner. */
@Composable
fun MilestoneBanner(milestone: StreakMilestone, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val emoji = when (milestone.streak) {
        7 -> "👑"
        5 -> "⚡️"
        else -> "🔥"
    }
    val appear = remember(milestone.id) { Animatable(0f) }
    LaunchedEffect(milestone.id) {
        appear.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 260f))
        delay(2200)
        appear.animateTo(0f, tween(250))
        onDone()
    }
    val shape = RoundedCornerShape(26.dp)
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .graphicsLayer {
                    val s = 0.4f + 0.6f * appear.value
                    scaleX = s
                    scaleY = s
                    rotationZ = -8f * (1 - appear.value)
                    alpha = appear.value.coerceIn(0f, 1f)
                }
                .shadow(30.dp, shape, ambientColor = Palette.Amber, spotColor = Palette.Amber)
                .background(hex(0x1A1005, 0.92f), shape)
                .border(1.5.dp, Palette.Amber.copy(alpha = 0.5f), shape)
                .padding(horizontal = 28.dp, vertical = 18.dp),
        ) {
            Text(emoji, style = rounded(44f))
            Text(
                "${milestone.streak} STREAK!",
                style = display(32f).copy(brush = Brush.verticalGradient(listOf(Palette.Amber, hex(0xF97316)))),
            )
            Text("+${milestone.bonus} BONUS", style = rounded(14f, FontWeight.ExtraBold, 2f), color = Color.White.copy(alpha = 0.85f))
        }
    }
}

/** Drop-down "NEW HIGH SCORE!" pill. */
@Composable
fun HighScoreBanner(onDone: () -> Unit, modifier: Modifier = Modifier) {
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        appear.animateTo(1f, spring(dampingRatio = 0.65f, stiffness = 220f))
        delay(2400)
        appear.animateTo(0f, tween(300))
        onDone()
    }
    Box(modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.TopCenter) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .graphicsLayer { translationY = (appear.value - 1f) * 160.dp.toPx() }
                .shadow(24.dp, CircleShape, ambientColor = Palette.Amber, spotColor = Palette.Amber)
                .background(hex(0x1A1005, 0.95f), CircleShape)
                .border(1.5.dp, Palette.Amber.copy(alpha = 0.6f), CircleShape)
                .padding(horizontal = 22.dp, vertical = 14.dp),
        ) {
            Text("🏆", style = rounded(26f))
            Spacer(Modifier.size(10.dp))
            Text(
                "NEW HIGH SCORE!",
                style = display(20f, 1f).copy(brush = Brush.verticalGradient(listOf(hex(0xFDE68A), Palette.Amber))),
            )
        }
    }
}

/** Pulsing red vignette when the clock is nearly out. */
@Composable
fun UrgencyVignette(modifier: Modifier = Modifier) {
    val pulse by rememberInfiniteTransition(label = "vignette").animateFloat(
        0.4f, 0.9f, infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "vig",
    )
    Canvas(modifier.fillMaxSize()) {
        val radius = size.maxDimension * 0.75f
        drawRect(
            Brush.radialGradient(
                0.3f to Color.Transparent,
                1f to Palette.Red.copy(alpha = 0.35f * pulse / 0.9f),
                center = center,
                radius = radius,
            ),
        )
    }
}

private class Piece(val angle: Float, val speed: Float, val spin: Float, val color: Color, val w: Float, val h: Float)

/** Lightweight confetti burst fired whenever `trigger` changes. */
@Composable
fun Confetti(trigger: Int, modifier: Modifier = Modifier) {
    val palette = listOf(Palette.Emerald, Palette.Purple, Palette.Amber, Palette.Pink, Palette.Blue)
    var pieces by remember { mutableStateOf<List<Piece>>(emptyList()) }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(trigger) {
        if (trigger == 0) return@LaunchedEffect
        pieces = List(70) {
            Piece(
                angle = (-Math.PI * (0.05 + Random.nextDouble() * 0.9)).toFloat(),
                speed = 220f + Random.nextFloat() * 400f,
                spin = -12f + Random.nextFloat() * 24f,
                color = palette.random(),
                w = 6f + Random.nextFloat() * 4f,
                h = 10f + Random.nextFloat() * 6f,
            )
        }
        launch {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(2200, easing = androidx.compose.animation.core.LinearEasing))
        }
    }
    Canvas(modifier.fillMaxSize()) {
        val t = progress.value * 2.2f
        if (progress.value >= 1f || pieces.isEmpty()) return@Canvas
        val d = density
        val origin = Offset(size.width / 2, size.height * 0.42f)
        val alpha = (1 - t / 2.2f).coerceIn(0f, 1f)
        for (p in pieces) {
            val dx = cos(p.angle) * p.speed * t * d
            val dy = (sin(p.angle) * p.speed * t + 520 * t * t) * d
            translate(origin.x + dx, origin.y + dy) {
                rotate(Math.toDegrees((p.spin * t).toDouble()).toFloat(), pivot = Offset.Zero) {
                    drawRoundRect(
                        color = p.color.copy(alpha = alpha),
                        topLeft = Offset(-p.w * d / 2, -p.h * d / 2),
                        size = Size(p.w * d, p.h * d),
                        cornerRadius = CornerRadius(1.5f * d),
                    )
                }
            }
        }
    }
}

/** "Out of lives" card offering a rewarded video — or coins — for one more life. */
@Composable
fun ExtraLifeOffer(
    isBeatTheClock: Boolean,
    secondsLeft: Int,
    totalSeconds: Int,
    livesLeftToday: Int,
    isWatching: Boolean,
    adsRemoved: Boolean,
    bonusSeconds: Int,
    coinsBalance: Int,
    extraLifeCost: Int,
    onWatch: () -> Unit,
    onUseCoins: () -> Unit,
    onDecline: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val beat by rememberInfiniteTransition(label = "heart").animateFloat(
        0.94f, 1.12f, infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "beat",
    )
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = 260f)) }
    val ring by androidx.compose.animation.core.animateFloatAsState(
        secondsLeft.toFloat() / totalSeconds.coerceAtLeast(1), tween(1000), label = "ring",
    )
    val subtitle = when {
        adsRemoved && isBeatTheClock -> "Claim +$bonusSeconds seconds and keep your score."
        adsRemoved -> "Claim 1 extra life and keep your score."
        isBeatTheClock -> "Watch a short video to get +$bonusSeconds seconds and keep your score."
        else -> "Watch a short video to get 1 extra life and keep your score."
    }
    val rose = hex(0xF43F5E)
    val shape = RoundedCornerShape(30.dp)
    // Sideways phones (TV play) get a shorter card so everything fits on screen.
    val compact = isWideLayout()

    Box(
        modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .pressable(pressedScale = 1f) {},
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 20.dp),
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .widthIn(max = if (compact) 460.dp else 380.dp)
                .graphicsLayer {
                    val s = 0.85f + 0.15f * appear.value
                    scaleX = s
                    scaleY = s
                    alpha = appear.value.coerceIn(0f, 1f)
                }
                .shadow(40.dp, shape, ambientColor = rose, spotColor = rose)
                .background(Brush.verticalGradient(listOf(Palette.IndigoNight, Palette.Night)), shape)
                .border(1.5.dp, Brush.verticalGradient(listOf(rose.copy(alpha = 0.6f), Palette.Violet.copy(alpha = 0.4f))), shape)
                .padding(horizontal = 26.dp, vertical = if (compact) 12.dp else 30.dp),
        ) {
            Box(Modifier.size(if (compact) 64.dp else 128.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = 8.dp.toPx()
                    drawCircle(Color.White.copy(alpha = 0.08f), style = Stroke(stroke))
                    drawArc(
                        brush = Brush.sweepGradient(listOf(rose, Palette.Pink, rose)),
                        startAngle = -90f,
                        sweepAngle = 360f * ring,
                        useCenter = false,
                        style = Stroke(stroke, cap = StrokeCap.Round),
                        topLeft = Offset(stroke / 2, stroke / 2),
                        size = Size(size.width - stroke, size.height - stroke),
                    )
                }
                Icon(
                    if (isBeatTheClock) Icons.Filled.Timer else Icons.Filled.Favorite,
                    contentDescription = null,
                    tint = hex(0xFB7185),
                    modifier = Modifier.size(if (compact) 30.dp else 56.dp).graphicsLayer {
                        scaleX = beat
                        scaleY = beat
                    },
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    if (isBeatTheClock) "OUT OF TIME!" else "OUT OF LIVES!",
                    style = display(if (compact) 26f else 30f).copy(shadow = glow(rose, 16f)),
                    color = Color.White,
                )
                Spacer(Modifier.height(6.dp))
                Text(subtitle, style = rounded(15f, FontWeight.SemiBold), color = Color.White.copy(alpha = 0.7f), textAlign = TextAlign.Center)
            }
            ArcadeButton(
                text = if (isWatching) "Loading…" else if (adsRemoved) "Claim Extra Life" else "Watch Video",
                onClick = onWatch,
                style = ArcadeStyle.Coral,
                enabled = !isWatching,
                icon = if (isWatching) null else if (adsRemoved) Icons.Filled.CardGiftcard else Icons.Filled.SmartDisplay,
                leading = if (isWatching) {
                    { CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp)) }
                } else null,
            )
            Text(
                "$livesLeftToday OF ${AdsService.EXTRA_LIVES_PER_DAY} LEFT TODAY",
                style = rounded(12f, FontWeight.ExtraBold, 1f),
                color = Palette.Amber.copy(alpha = 0.85f),
            )
            // Coins work even after the free video lives are used up.
            val canAffordCoins = coinsBalance >= extraLifeCost
            val coinShape = RoundedCornerShape(14.dp)
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .clip(coinShape)
                        .background(Palette.Amber.copy(alpha = if (canAffordCoins) 0.14f else 0.05f), coinShape)
                        .border(1.dp, Palette.Amber.copy(alpha = if (canAffordCoins) 0.45f else 0.12f), coinShape)
                        .pressable(enabled = !isWatching && canAffordCoins, pressedScale = 0.97f, onClick = { Haptics.thump(); onUseCoins() }),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("🪙", style = rounded(15f))
                    Spacer(Modifier.size(7.dp))
                    Text(
                        "Use $extraLifeCost Coins",
                        style = rounded(15f, FontWeight.ExtraBold),
                        color = if (canAffordCoins) Palette.Amber else Color.White.copy(alpha = 0.35f),
                    )
                }
                if (!canAffordCoins) {
                    Text(
                        "Need ${extraLifeCost - coinsBalance} more coins — watch coin videos or visit the Store",
                        style = rounded(11f, FontWeight.SemiBold),
                        color = Color.White.copy(alpha = 0.45f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
            Box(
                Modifier
                    .heightIn(min = 44.dp)
                    .pressable(enabled = !isWatching, onClick = onDecline)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("No thanks ($secondsLeft)", style = rounded(15f, FontWeight.Bold), color = Color.White.copy(alpha = 0.55f))
            }
        }
    }
}
