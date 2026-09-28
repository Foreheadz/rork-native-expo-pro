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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.rork.foreheadz.ui.components.pressable
import com.rork.foreheadz.ui.theme.Palette
import com.rork.foreheadz.ui.theme.display
import com.rork.foreheadz.ui.theme.glow
import com.rork.foreheadz.ui.theme.hex
import com.rork.foreheadz.ui.theme.rounded
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class Feature(val emoji: String, val title: String, val subtitle: String)

private val features = listOf(
    Feature("🧠", "Name it", "Guess the forehead"),
    Feature("💡", "Hints", "Clues tick in"),
    Feature("⚡", "Speed", "Faster = more pts"),
)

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

    val features = remember { Animatable(0f) }
    val buttons = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        CelebrityCatalog.refresh()
        RoundProvider.prefetch()
        delay(150)
        launch { features.animateTo(1f, spring(dampingRatio = 0.75f, stiffness = 180f)) }
        delay(80)
        buttons.animateTo(1f, spring(dampingRatio = 0.75f, stiffness = 180f))
    }

    Box(Modifier.fillMaxSize()) {
        GameBackground()
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
            val scale = (maxHeight.value / 780f).coerceIn(0.78f, 1.2f)
            val logoSize = 128.dp * scale
            val titleSize = minOf(56f * scale, maxWidth.value * 0.14f)
            val buttonHeight = 60.dp * scale.coerceIn(0.9f, 1.12f)
            val sectionGap = 28.dp * scale
            val hPad = if (maxWidth < 360.dp) 18.dp else 24.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = hPad),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Column(Modifier.widthIn(max = 480.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    FloatingLogo(size = logoSize)
                    Text(
                        "FOREHEADZ",
                        style = display(titleSize, titleSize * 0.08f).copy(brush = Palette.TitleGradient, shadow = glow(hex(0xC084FA, 0.9f), 26f)),
                        maxLines = 1,
                    )
                    Text(
                        "★ GUESSING GAME ★",
                        style = rounded(13f * scale, FontWeight.Black, 5f).copy(shadow = glow(Palette.Purple.copy(alpha = 0.5f), 8f)),
                        color = Palette.Purple.copy(alpha = 0.85f),
                        modifier = Modifier.padding(top = 6.dp),
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .padding(top = sectionGap)
                            .fillMaxWidth()
                            .height(108.dp * scale)
                            .graphicsLayer {
                                alpha = features.value.coerceIn(0f, 1f)
                                val s = 0.94f + 0.06f * features.value
                                scaleX = s
                                scaleY = s
                            },
                    ) {
                        com.rork.foreheadz.ui.screens.features.forEach { feature ->
                            FeatureTile(feature, scale, Modifier.weight(1f).fillMaxHeight())
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(top = sectionGap * 0.6f),
                    ) {
                        if (highScore > 0) StatPill("Best: $highScore pts", icon = Icons.Filled.EmojiEvents, tint = Palette.Amber)
                        StatPill("$unlocked / ${roster.size} Foreheadz", icon = Icons.Filled.Groups, tint = Palette.Emerald)
                    }

                    Column(
                        verticalArrangement = Arrangement.spacedBy(18.dp * scale),
                        modifier = Modifier
                            .padding(top = sectionGap)
                            .graphicsLayer {
                                alpha = buttons.value.coerceIn(0f, 1f)
                                translationY = (1 - buttons.value) * 30.dp.toPx()
                            },
                    ) {
                        ArcadeButton("Single Player", onClick = { Haptics.tap(); onSolo() }, icon = Icons.Filled.PlayArrow, height = buttonHeight)
                        ArcadeButton(
                            "Head to Head",
                            onClick = { Haptics.tap(); onTeam() },
                            style = ArcadeStyle.Coral,
                            icon = Icons.Filled.SportsKabaddi,
                            height = buttonHeight,
                        )
                        Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.08f)))
                        SecondaryButton("Leaderboard", Icons.Filled.Leaderboard, Color.White.copy(alpha = 0.75f), Color.White, buttonHeight * 0.86f) {
                            Haptics.tap(); onLeaderboard()
                        }
                        SecondaryButton("Store", Icons.Filled.ShoppingCart, Palette.Amber, Palette.Amber, buttonHeight * 0.86f) {
                            Haptics.tap(); onStore()
                        }
                    }

                    Text(
                        "Images are stylized artwork for entertainment. No endorsement or affiliation is implied.",
                        style = rounded(11f, FontWeight.Medium),
                        color = Color.White.copy(alpha = 0.25f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = sectionGap * 0.7f, bottom = 12.dp),
                    )
                }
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
            .padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(feature.emoji, style = rounded(24f * scale))
        Spacer(Modifier.height(4.dp))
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
private fun SecondaryButton(text: String, icon: ImageVector, color: Color, tint: Color, height: Dp, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    val isAmber = tint == Palette.Amber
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
        Icon(icon, null, tint = color, modifier = Modifier.size(18.dp))
        Spacer(Modifier.size(8.dp))
        Text(text, style = rounded(15f, FontWeight.ExtraBold), color = color)
    }
}
