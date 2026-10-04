package com.rork.foreheadz.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rork.foreheadz.services.CelebrityCatalog
import com.rork.foreheadz.services.Haptics
import com.rork.foreheadz.services.RoundProvider
import com.rork.foreheadz.services.ScoreStore
import com.rork.foreheadz.services.StoreService
import com.rork.foreheadz.ui.components.ArcadeButton
import com.rork.foreheadz.ui.components.ArcadeStyle
import com.rork.foreheadz.ui.components.FloatingLogo
import com.rork.foreheadz.ui.components.GameBackground
import com.rork.foreheadz.ui.components.StatPill
import com.rork.foreheadz.ui.components.TvCastButton
import com.rork.foreheadz.ui.components.pressable
import com.rork.foreheadz.ui.theme.Palette
import com.rork.foreheadz.ui.theme.display
import com.rork.foreheadz.ui.theme.glow
import com.rork.foreheadz.ui.theme.hex
import com.rork.foreheadz.ui.theme.rounded
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
) {
    val highScore by ScoreStore.highScore.collectAsStateWithLifecycle()
    val roster by CelebrityCatalog.celebrities.collectAsStateWithLifecycle()
    val store by StoreService.state.collectAsStateWithLifecycle()
    val unlocked = remember(roster, store.ownedPacks) { roster.count { StoreService.isUnlocked(it, store.ownedPacks) } }

    val featuresIn = remember { Animatable(0f) }
    val buttonsIn = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        CelebrityCatalog.refresh()
        RoundProvider.prefetch()
        delay(150)
        launch { featuresIn.animateTo(1f, spring(dampingRatio = 0.75f, stiffness = 170f)) }
        buttonsIn.animateTo(1f, spring(dampingRatio = 0.75f, stiffness = 170f))
    }

    Box(Modifier.fillMaxSize()) {
        GameBackground()
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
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
                            "Single Player",
                            onClick = { Haptics.tap(); onSolo() },
                            icon = Icons.Filled.PlayArrow,
                            height = m.buttonHeight,
                        )
                        ArcadeButton(
                            "Head to Head",
                            onClick = { Haptics.tap(); onTeam() },
                            style = ArcadeStyle.Coral,
                            icon = Icons.Filled.SportsKabaddi,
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
            TvCastButton(Modifier.graphicsLayer { alpha = featuresIn.value.coerceIn(0f, 1f) })
        }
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
private fun SecondaryButton(text: String, icon: ImageVector, tint: Color, height: Dp, scale: Float, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    val isAmber = tint == Palette.Amber
    val content = if (isAmber) Palette.Amber else Color.White.copy(alpha = 0.75f)
    Row(
        modifier = Modifier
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
        Text(text, style = rounded(15f * scale, FontWeight.ExtraBold), color = content)
    }
}
