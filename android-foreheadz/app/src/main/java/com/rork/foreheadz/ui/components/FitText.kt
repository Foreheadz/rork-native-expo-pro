package com.rork.foreheadz.ui.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle

/** One-line title that shrinks until the whole word fits, instead of losing letters. */
@Composable
fun FitText(text: String, style: TextStyle, modifier: Modifier = Modifier) {
    var factor by remember(text, style.fontSize) { mutableFloatStateOf(1f) }
    Text(
        text,
        style = style.copy(fontSize = style.fontSize * factor, letterSpacing = style.letterSpacing * factor),
        maxLines = 1,
        softWrap = false,
        onTextLayout = { if (it.hasVisualOverflow && factor > 0.5f) factor *= 0.94f },
        modifier = modifier,
    )
}
