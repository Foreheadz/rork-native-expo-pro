package com.rork.foreheadz.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.input.pointer.pointerInput
import com.rork.foreheadz.ui.components.CircleIconButton
import com.rork.foreheadz.ui.components.FitScreen
import com.rork.foreheadz.ui.components.GameBackground
import com.rork.foreheadz.ui.components.fitKeyboardAnchor
import com.rork.foreheadz.ui.components.rememberFitScreenState
import com.rork.foreheadz.ui.components.safeBarsPadding
import com.rork.foreheadz.ui.components.screenHeightScale
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rork.foreheadz.model.GameMode
import com.rork.foreheadz.services.Haptics
import com.rork.foreheadz.services.ScoreStore
import com.rork.foreheadz.ui.components.ArcadeButton
import com.rork.foreheadz.ui.components.ArcadeStyle
import com.rork.foreheadz.ui.components.FitText
import com.rork.foreheadz.ui.components.FloatingLogo
import com.rork.foreheadz.ui.components.homeLogoSize
import com.rork.foreheadz.ui.components.TvCastButton
import com.rork.foreheadz.ui.components.pressable
import com.rork.foreheadz.ui.theme.Palette
import com.rork.foreheadz.ui.theme.display
import com.rork.foreheadz.ui.theme.glow
import com.rork.foreheadz.ui.theme.hex
import com.rork.foreheadz.ui.theme.rounded
import androidx.compose.ui.text.input.ImeAction

@Composable
fun SoloSetupScreen(onBack: () -> Unit, onPlay: (GameMode, String) -> Unit) {
    var mode by rememberSaveable { mutableStateOf(GameMode.Infinite) }
    var name by rememberSaveable { mutableStateOf(ScoreStore.playerName.value) }
    var focused by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val canPlay = name.isNotBlank()

    fun play() {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        ScoreStore.setPlayerName(trimmed)
        focus.clearFocus()
        Haptics.thump()
        onPlay(mode, trimmed)
    }

    val fitState = rememberFitScreenState()
    val scale = screenHeightScale()
    val sectionGap = 26.dp * scale
    val itemGap = 12.dp * scale

    // Fixed page that shrinks evenly to fit every phone; the name box and Play slide above the keyboard.
    Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { focus.clearFocus() } }) {
        GameBackground()
        Column(Modifier.fillMaxSize().safeBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircleIconButton(onClick = onBack, back = true)
                TvCastButton()
            }
            FitScreen(Modifier.fillMaxSize(), topAligned = true, keyboardActive = focused, state = fitState) {
                Column(
                    Modifier
                        .widthIn(max = 460.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp)
                        .padding(bottom = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    FloatingLogo(size = homeLogoSize())
                    FitText(
                        "SINGLE PLAYER",
                        style = display(36f, 3f).copy(brush = Palette.Neon, shadow = glow(Palette.Pink.copy(alpha = 0.35f), 18f)),
                    )
                    Box(Modifier.padding(top = 12.dp).width(148.dp).height(4.dp).background(Palette.Neon, CircleShape))

                    SectionLabel("SELECT MODE", Modifier.padding(top = sectionGap, bottom = itemGap))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        GameMode.entries.forEach { item ->
                            ModeTile(item, item == mode, Modifier.weight(1f)) {
                                Haptics.tap()
                                mode = item
                            }
                        }
                    }

                    Column(
                        Modifier.fitKeyboardAnchor(fitState),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            "What's Your Name?",
                            style = display(24f).copy(brush = Brush.horizontalGradient(listOf(hex(0xD8B4FE), Color.White, hex(0xA5B4FC)))),
                            modifier = Modifier.padding(top = sectionGap, bottom = itemGap),
                        )
                        GlowField(
                            value = name,
                            onValueChange = { name = it.take(20) },
                            placeholder = "Enter your name...",
                            tint = Palette.Purple,
                            isFocused = focused,
                            onFocusChange = { focused = it },
                            centered = true,
                            imeAction = ImeAction.Go,
                            onAction = { play() },
                        )

                        Spacer(Modifier.height(sectionGap))
                        ArcadeButton("Play", onClick = { play() }, style = ArcadeStyle.Coral, enabled = canPlay)
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeTile(mode: GameMode, isSelected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val pulse by rememberInfiniteTransition(label = "mode").animateFloat(
        0f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "modePulse",
    )
    val shape = RoundedCornerShape(16.dp)
    val content = if (isSelected) Color.White else Color.White.copy(alpha = 0.6f)
    Column(
        modifier = modifier
            .heightIn(min = 104.dp)
            .pressable(onClick = onClick)
            .then(if (isSelected) Modifier.shadow(16.dp, shape, ambientColor = mode.colors[0], spotColor = mode.colors[0]) else Modifier)
            .background(if (isSelected) Brush.verticalGradient(mode.colors) else SolidColor(Color.White.copy(alpha = 0.08f)), shape)
            .background(Color.White.copy(alpha = if (isSelected) 0.04f + 0.14f * pulse else 0.04f), shape)
            .padding(horizontal = 6.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically),
    ) {
        Text(
            mode.emoji,
            style = rounded(24f),
            color = Color.White,
            modifier = Modifier.graphicsLayer {
                val s = if (isSelected) 1f + 0.18f * pulse else 1f
                scaleX = s
                scaleY = s
            },
        )
        Text(mode.label, style = rounded(12f, FontWeight.Black), color = content, maxLines = 1, textAlign = TextAlign.Center)
        Text(
            mode.subtitle,
            style = rounded(10f, FontWeight.Medium),
            color = content.copy(alpha = content.alpha * 0.75f),
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}
