package com.rork.foreheadz.ui.screens

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.SportsKabaddi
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rork.foreheadz.services.CelebrityCatalog
import com.rork.foreheadz.services.Haptics
import com.rork.foreheadz.services.RoundProvider
import com.rork.foreheadz.services.ScoreStore
import com.rork.foreheadz.services.StoreService
import com.rork.foreheadz.services.TvDisplayMonitor
import com.rork.foreheadz.ui.components.ArcadeButton
import com.rork.foreheadz.ui.components.ArcadeStyle
import com.rork.foreheadz.ui.components.DailyHomeCard
import com.rork.foreheadz.ui.components.DailyWideChip
import com.rork.foreheadz.ui.components.FloatingLogo
import com.rork.foreheadz.ui.components.GameBackground
import com.rork.foreheadz.ui.components.StatPill
import com.rork.foreheadz.ui.components.TvOnTvBadge
import com.rork.foreheadz.ui.components.TvStreamPromoCard
import com.rork.foreheadz.ui.components.rememberTvConnected
import com.rork.foreheadz.ui.components.pressable
import com.rork.foreheadz.ui.theme.Palette
import com.rork.foreheadz.ui.theme.display
import com.rork.foreheadz.ui.theme.glow
import com.rork.foreheadz.ui.theme.hex
import com.rork.foreheadz.ui.theme.rounded
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** SharedPreferences key holding the last day the TV promo popup was shown. */
private const val TV_PROMO_DAY_KEY = "tv_promo_day"

private data class Feature(val emoji: String, val title: String, val subtitle: String)

private val homeFeatures = listOf(
    Feature("🧠", "Name it", "Guess the forehead"),
    Feature("💡", "Hints", "Clues tick in"),
    Feature("⚡", "Speed", "Faster = more pts"),
)

/** Size-dependent layout values so Home fills small and large phones alike (same math as iOS). */
private class HomeMetrics(maxWidth: Dp, maxHeight: Dp) {
    val scale: Float = (maxHeight.value / 780f).coerceIn(0.78f, 1.2f)
    val logoSize: Dp = 128.dp * scale
    val titleSize: Float = minOf(56f * scale, maxWidth.value * 0.14f)
    val buttonHeight: Dp = 60.dp * scale.coerceIn(0.9f, 1.12f)
    val buttonSpacing: Dp = 20.dp * scale
    val sectionGap: Dp = 32.dp * scale
    val topGap: Dp = 12.dp * scale
    val featureHeight: Dp = 108.dp * scale
    val horizontalPadding: Dp = if (maxWidth < 360.dp) 18.dp else 24.dp
}

@Composable
fun HomeScreen(
    onSolo: () -> Unit,
    onTeam: () -> Unit,
    onLeaderboard: () -> Unit,
    onStore: () -> Unit,
    onDaily: () -> Unit,
) {
    val highScore by ScoreStore.highScore.collectAsStateWithLifecycle()
    val roster by CelebrityCatalog.celebrities.collectAsStateWithLifecycle()
    val store by StoreService.state.collectAsStateWithLifecycle()
    val unlocked = remember(roster, store.ownedPacks) { roster.count { StoreService.isUnlocked(it, store.ownedPacks) } }
    val connected = rememberTvConnected()
    var showPromo by remember { mutableStateOf(false) }
    val prefs = LocalContext.current.getSharedPreferences("foreheadz", Context.MODE_PRIVATE)

    val featuresIn = remember { Animatable(0f) }
    val buttonsIn = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        CelebrityCatalog.refresh()
        RoundProvider.prefetch()
        delay(150)
        launch { featuresIn.animateTo(1f, spring(dampingRatio = 0.75f, stiffness = 170f)) }
        buttonsIn.animateTo(1f, spring(dampingRatio = 0.75f, stiffness = 170f))
    }

    // Daily TV popup: at most once per calendar day and never while a TV is connected.
    LaunchedEffect(Unit) {
        delay(1200)
        if (TvDisplayMonitor.isConnected.value) return@LaunchedEffect
        val today = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
        if (prefs.getString(TV_PROMO_DAY_KEY, null) == today) return@LaunchedEffect
        prefs.edit().putString(TV_PROMO_DAY_KEY, today).apply()
        Haptics.tap()
        showPromo = true
    }

    Box(Modifier.fillMaxSize()) {
        GameBackground()
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
            if (maxWidth > maxHeight) {
                WideHome(
                    m = WideHomeMetrics(maxWidth, maxHeight),
                    highScore = highScore,
                    unlocked = unlocked,
                    rosterSize = roster.size,
                    heroIn = featuresIn.value,
                    buttonsIn = buttonsIn.value,
                    onSolo = onSolo,
                    onTeam = onTeam,
                    onLeaderboard = onLeaderboard,
                    onStore = onStore,
                    onDaily = onDaily,
                )
                return@BoxWithConstraints
            }
            val m = HomeMetrics(maxWidth, maxHeight)
            FitToHeight(Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 480.dp)
                        .fillMaxWidth()
                        .padding(horizontal = m.horizontalPadding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.padding(top = m.topGap).height(m.logoSize * 1.45f),
                        contentAlignment = Alignment.Center,
                    ) {
                        FloatingLogo(size = m.logoSize, modifier = Modifier.wrapContentHeight(unbounded = true))
                    }
                    Text(
                        "FOREHEADZ",
                        style = display(m.titleSize, m.titleSize * 0.08f).copy(
                            brush = Palette.TitleGradient,
                            shadow = glow(hex(0xC084FA, 0.9f), 26f),
                        ),
                        maxLines = 1,
                        modifier = Modifier.padding(top = m.sectionGap * 0.35f),
                    )
                    Text(
                        "★ GUESSING GAME ★",
                        style = rounded(13f * m.scale, FontWeight.Black, 5f).copy(shadow = glow(Palette.Purple.copy(alpha = 0.5f), 8f)),
                        color = Palette.Purple.copy(alpha = 0.8f),
                        modifier = Modifier.padding(top = 6.dp),
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .padding(top = m.sectionGap)
                            .fillMaxWidth()
                            .height(m.featureHeight)
                            .graphicsLayer {
                                alpha = featuresIn.value.coerceIn(0f, 1f)
                                val s = 0.94f + 0.06f * featuresIn.value
                                scaleX = s
                                scaleY = s
                            },
                    ) {
                        homeFeatures.forEach { feature ->
                            FeatureTile(feature, m.scale, Modifier.weight(1f).fillMaxHeight())
                        }
                    }

                    if (highScore > 0) {
                        StatPill(
                            "Best: $highScore pts",
                            icon = Icons.Filled.EmojiEvents,
                            tint = Palette.Amber,
                            modifier = Modifier.padding(top = m.sectionGap * 0.6f),
                        )
                    }
                    StatPill(
                        "$unlocked / ${roster.size} Foreheadz",
                        icon = Icons.Filled.Groups,
                        tint = Palette.Emerald,
                        modifier = Modifier.padding(top = if (highScore > 0) 10.dp else m.sectionGap * 0.6f),
                    )

                    DailyHomeCard(
                        onPlay = onDaily,
                        modifier = Modifier.padding(top = m.sectionGap * 0.6f),
                    )

                    Column(
                        verticalArrangement = Arrangement.spacedBy(m.buttonSpacing),
                        modifier = Modifier
                            .padding(top = m.sectionGap)
                            .graphicsLayer {
                                alpha = buttonsIn.value.coerceIn(0f, 1f)
                                translationY = (1 - buttonsIn.value) * 30.dp.toPx()
                            },
                    ) {
                        ArcadeButton(
                            "Head to Head",
                            onClick = { Haptics.tap(); onTeam() },
                            style = ArcadeStyle.Coral,
                            icon = Icons.Filled.SportsKabaddi,
                            height = m.buttonHeight,
                        )
                        ArcadeButton(
                            "Single Player",
                            onClick = { Haptics.tap(); onSolo() },
                            icon = Icons.Filled.PlayArrow,
                            height = m.buttonHeight,
                        )
                        Box(
                            Modifier
                                .padding(vertical = m.buttonSpacing * 0.35f)
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(Color.White.copy(alpha = 0.08f)),
                        )
                        SecondaryButton(
                            text = "Leaderboard",
                            icon = Icons.Filled.Leaderboard,
                            tint = Color.White,
                            height = m.buttonHeight * 0.86f,
                            scale = m.scale,
                        ) { Haptics.tap(); onLeaderboard() }
                        SecondaryButton(
                            text = "Store",
                            icon = Icons.Filled.ShoppingCart,
                            tint = Palette.Amber,
                            height = m.buttonHeight * 0.86f,
                            scale = m.scale,
                        ) { Haptics.tap(); onStore() }
                    }

                    Text(
                        "Images are stylized artwork for entertainment. No endorsement or affiliation is implied.",
                        style = rounded(11f, FontWeight.Medium),
                        color = Color.White.copy(alpha = 0.25f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = m.sectionGap * 0.7f, bottom = 12.dp),
                    )
                }
            }
        }
        Box(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(top = 4.dp, end = 16.dp),
            contentAlignment = Alignment.TopEnd,
        ) {
            AnimatedVisibility(
                visible = connected,
                enter = slideInHorizontally { it } + fadeIn(),
                exit = slideOutHorizontally { it } + fadeOut(),
            ) {
                TvOnTvBadge()
            }
        }

        AnimatedVisibility(
            visible = showPromo,
            enter = fadeIn() + scaleIn(initialScale = 0.92f, animationSpec = spring(dampingRatio = 0.75f, stiffness = 220f)),
            exit = fadeOut(),
        ) {
            TvStreamPromoCard(
                onSetItUp = { showPromo = false },
                onDismiss = { showPromo = false },
            )
        }
    }
}

/** Layout values for the sideways (TV) Home, derived from the available landscape height. */
private class WideHomeMetrics(maxWidth: Dp, maxHeight: Dp) {
    private val scale: Float = (maxHeight.value / 340f).coerceIn(0.85f, 1.6f)
    val chipHeight: Dp = 34.dp * scale.coerceAtMost(1.2f)
    val gap: Dp = 12.dp * scale
    val topPadding: Dp = 8.dp * scale
    val buttonSpacing: Dp = 10.dp * scale
    private val rowHeight: Dp = maxHeight - chipHeight - 16.dp - gap - topPadding - 6.dp
    private val available: Dp = rowHeight - 32.dp - buttonSpacing * 3 - 16.dp - CAST_CLEARANCE
    val buttonHeight: Dp = (available * 0.36f).coerceIn(42.dp, 76.dp)
    val secondaryHeight: Dp = (available * 0.26f).coerceIn(38.dp, 60.dp)
    val logoSize: Dp = (rowHeight * 0.42f).coerceIn(56.dp, 200.dp)
    val taglineSize: Float = (12f * scale).coerceIn(11f, 18f)
    val buttonColumnWidth: Dp = minOf(maxWidth * 0.42f, 460.dp)
    val sidePadding: Dp = if (maxWidth > 900.dp) 48.dp else 28.dp
    private val heroWidth: Dp = minOf(maxWidth, 1200.dp) - sidePadding * 2 - buttonColumnWidth - gap * 1.6f
    /** "FOREHEADZ" in black rounded caps (with tracking) is ~7.6x its font size wide. */
    val titleSize: Float = minOf(rowHeight.value * 0.19f, heroWidth.value / 7.6f, 84f).coerceAtLeast(24f)
    /** Narrow button column: use short pill labels so both pills fit on one line. */
    val compactPills: Boolean = buttonColumnWidth < 320.dp

    companion object {
        /** Room reserved above the button column for the 44dp corner cast icon. */
        val CAST_CLEARANCE: Dp = 44.dp
    }
}

/** Sideways Home for TV play: brand on the left, big buttons on the right, chips along the bottom. */
@Composable
private fun WideHome(
    m: WideHomeMetrics,
    highScore: Int,
    unlocked: Int,
    rosterSize: Int,
    heroIn: Float,
    buttonsIn: Float,
    onSolo: () -> Unit,
    onTeam: () -> Unit,
    onLeaderboard: () -> Unit,
    onStore: () -> Unit,
    onDaily: () -> Unit,
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .widthIn(max = 1200.dp)
                .fillMaxSize()
                .padding(start = m.sidePadding, end = m.sidePadding, top = m.topPadding, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(m.gap),
        ) {
            Row(
                Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(m.gap * 1.6f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .graphicsLayer {
                            alpha = heroIn.coerceIn(0f, 1f)
                            val s = 0.94f + 0.06f * heroIn
                            scaleX = s
                            scaleY = s
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(Modifier.height(m.logoSize * 1.35f), contentAlignment = Alignment.Center) {
                        FloatingLogo(size = m.logoSize, modifier = Modifier.wrapContentHeight(unbounded = true))
                    }
                    Text(
                        "FOREHEADZ",
                        style = display(m.titleSize, m.titleSize * 0.08f).copy(
                            brush = Palette.TitleGradient,
                            shadow = glow(hex(0xC084FA, 0.9f), 26f),
                        ),
                        maxLines = 1,
                        modifier = Modifier.padding(top = m.gap * 0.4f),
                    )
                    Text(
                        "★ GUESSING GAME ★",
                        style = rounded(m.taglineSize, FontWeight.Black, 5f).copy(shadow = glow(Palette.Purple.copy(alpha = 0.5f), 8f)),
                        color = Palette.Purple.copy(alpha = 0.8f),
                        maxLines = 1,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }

                Column(
                    Modifier
                        .width(m.buttonColumnWidth)
                        // Keep the column clear of the corner cast icon (and its ON TV badge).
                        .padding(top = WideHomeMetrics.CAST_CLEARANCE)
                        .graphicsLayer {
                            alpha = buttonsIn.coerceIn(0f, 1f)
                            translationX = (1 - buttonsIn) * 40.dp.toPx()
                        },
                    verticalArrangement = Arrangement.spacedBy(m.buttonSpacing),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (highScore > 0) {
                            StatPill(
                                if (m.compactPills) "Best $highScore" else "Best: $highScore pts",
                                icon = Icons.Filled.EmojiEvents,
                                tint = Palette.Amber,
                            )
                        }
                        StatPill(
                            if (m.compactPills) "$unlocked / $rosterSize" else "$unlocked / $rosterSize Foreheadz",
                            icon = Icons.Filled.Groups,
                            tint = Palette.Emerald,
                        )
                        DailyWideChip(compact = m.compactPills, onPlay = onDaily)
                    }
                    ArcadeButton(
                        "Head to Head",
                        onClick = { Haptics.tap(); onTeam() },
                        style = ArcadeStyle.Coral,
                        icon = Icons.Filled.SportsKabaddi,
                        height = m.buttonHeight,
                    )
                    ArcadeButton(
                        "Single Player",
                        onClick = { Haptics.tap(); onSolo() },
                        icon = Icons.Filled.PlayArrow,
                        height = m.buttonHeight,
                    )
                    Row(
                        Modifier.padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(m.buttonSpacing * 0.8f),
                    ) {
                        SecondaryButton(
                            text = "Leaderboard",
                            icon = Icons.Filled.Leaderboard,
                            tint = Color.White,
                            height = m.secondaryHeight,
                            scale = 1f,
                            modifier = Modifier.weight(1f),
                        ) { Haptics.tap(); onLeaderboard() }
                        SecondaryButton(
                            text = "Store",
                            icon = Icons.Filled.ShoppingCart,
                            tint = Palette.Amber,
                            height = m.secondaryHeight,
                            scale = 1f,
                            modifier = Modifier.weight(1f),
                        ) { Haptics.tap(); onStore() }
                    }
                }
            }

            Column(
                Modifier.fillMaxWidth().graphicsLayer { alpha = heroIn.coerceIn(0f, 1f) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    homeFeatures.forEach { feature ->
                        FeatureChip(feature, Modifier.weight(1f).height(m.chipHeight))
                    }
                }
                Text(
                    "Images are stylized artwork for entertainment. No endorsement or affiliation is implied.",
                    style = rounded(9f, FontWeight.Medium),
                    color = Color.White.copy(alpha = 0.25f),
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun FeatureChip(feature: Feature, modifier: Modifier = Modifier) {
    Row(
        modifier
            .background(Color.White.copy(alpha = 0.04f), CircleShape)
            .border(1.dp, Color.White.copy(alpha = 0.1f), CircleShape)
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(feature.emoji, style = rounded(15f))
        Spacer(Modifier.width(8.dp))
        Text(feature.title, style = rounded(13f, FontWeight.ExtraBold), color = Color.White.copy(alpha = 0.9f), maxLines = 1)
        Spacer(Modifier.width(8.dp))
        Text(
            feature.subtitle,
            style = rounded(12f, FontWeight.SemiBold),
            color = Color.White.copy(alpha = 0.5f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Static, non-scrolling container: measures its content at natural height and,
 * if that's taller than the screen, shrinks it uniformly so everything fits.
 */
@Composable
private fun FitToHeight(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        val placeable = measurables.first().measure(
            constraints.copy(minWidth = 0, minHeight = 0, maxHeight = Constraints.Infinity),
        )
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val fit = if (placeable.height > height && placeable.height > 0) height.toFloat() / placeable.height else 1f
        layout(width, height) {
            placeable.placeWithLayer((width - placeable.width) / 2, (height - placeable.height) / 2) {
                scaleX = fit
                scaleY = fit
            }
        }
    }
}

@Composable
private fun FeatureTile(feature: Feature, scale: Float, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = modifier
            .background(Color.White.copy(alpha = 0.04f), shape)
            .border(1.dp, Color.White.copy(alpha = 0.1f), shape)
            .padding(horizontal = 6.dp, vertical = 10.dp * scale),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(feature.emoji, style = rounded(24f * scale))
        Spacer(Modifier.height(4.dp * scale))
        Text(feature.title, style = rounded(13f * scale, FontWeight.ExtraBold), color = Color.White.copy(alpha = 0.9f), maxLines = 1)
        Text(
            feature.subtitle,
            style = rounded(11f * scale, FontWeight.SemiBold),
            color = Color.White.copy(alpha = 0.5f),
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}

@Composable
private fun SecondaryButton(
    text: String,
    icon: ImageVector,
    tint: Color,
    height: Dp,
    scale: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    val isAmber = tint == Palette.Amber
    val content = if (isAmber) Palette.Amber else Color.White.copy(alpha = 0.75f)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .pressable(onClick = onClick)
            .background(if (isAmber) Palette.Amber.copy(alpha = 0.1f) else Color.White.copy(alpha = 0.06f), shape)
            .border(1.dp, if (isAmber) Palette.Amber.copy(alpha = 0.3f) else Color.White.copy(alpha = 0.12f), shape),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = content, modifier = Modifier.size(18.dp))
        Spacer(Modifier.size(8.dp))
        Text(text, style = rounded(15f * scale, FontWeight.ExtraBold), color = content, maxLines = 1)
    }
}
