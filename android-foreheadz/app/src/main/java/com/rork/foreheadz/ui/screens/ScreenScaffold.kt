package com.rork.foreheadz.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rork.foreheadz.ui.components.CircleIconButton
import com.rork.foreheadz.ui.components.GameBackground
import com.rork.foreheadz.ui.theme.rounded

/**
 * Shared frame for non-game screens: animated backdrop, optional back button (top left),
 * optional [trailing] control (top right) and a centered scrolling column.
 */
@Composable
fun ScreenScaffold(
    onBack: (() -> Unit)? = null,
    maxContentWidth: Dp = 460.dp,
    horizontalPadding: Dp = 22.dp,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        GameBackground()
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            if (onBack != null || trailing != null) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onBack != null) CircleIconButton(onClick = onBack, back = true) else Spacer(Modifier.size(44.dp))
                    trailing?.invoke()
                }
            }
            Column(
                Modifier
                    .fillMaxSize()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = horizontalPadding)
                    .padding(bottom = 30.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    Modifier.widthIn(max = maxContentWidth).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) { content() }
            }
        }
    }
}

/** Small tracked uppercase section label. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, style = rounded(12f, FontWeight.Bold, 3f), color = Color.White.copy(alpha = 0.6f), modifier = modifier)
}

/** Tinted text field with a glowing border when focused, like the iOS setup fields. */
@Composable
fun GlowField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    tint: Color,
    isFocused: Boolean,
    onFocusChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    centered: Boolean = false,
    filled: Boolean = false,
    imeAction: ImeAction = ImeAction.Done,
    onAction: () -> Unit = {},
    focusRequester: FocusRequester = FocusRequester(),
) {
    val shape = RoundedCornerShape(16.dp)
    val borderAlpha by animateFloatAsState(if (isFocused) 0.9f else if (filled) 0.55f else 0.4f, tween(200), label = "fieldBorder")
    val glowAlpha by animateFloatAsState(if (isFocused) 0.45f else if (filled) 0.2f else 0f, tween(200), label = "fieldGlow")
    val scale by animateFloatAsState(if (isFocused && !centered) 1.02f else 1f, tween(200), label = "fieldScale")
    val align = if (centered) TextAlign.Center else TextAlign.Start
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = rounded(18f, FontWeight.SemiBold).copy(color = Color.White, textAlign = align),
        cursorBrush = SolidColor(tint),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, autoCorrectEnabled = false, imeAction = imeAction),
        keyboardActions = KeyboardActions(onAny = { onAction() }),
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(if (glowAlpha > 0.01f) Modifier.shadow(16.dp, shape, ambientColor = tint.copy(alpha = glowAlpha), spotColor = tint.copy(alpha = glowAlpha)) else Modifier)
            .background(tint.copy(alpha = 0.12f), shape)
            .background(Color(0xFF140C28).copy(alpha = 0.6f), shape)
            .border(2.dp, tint.copy(alpha = borderAlpha), shape)
            .focusRequester(focusRequester)
            .onFocusChanged { onFocusChange(it.isFocused) },
        decorationBox = { inner ->
            Box(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
                contentAlignment = if (centered) Alignment.Center else Alignment.CenterStart,
            ) {
                if (value.isEmpty()) {
                    Text(
                        placeholder,
                        style = rounded(18f, FontWeight.SemiBold),
                        color = Color.White.copy(alpha = 0.3f),
                        textAlign = align,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                inner()
            }
        },
    )
}
