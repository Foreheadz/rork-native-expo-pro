package com.rork.foreheadz.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints

/**
 * Static, non-scrolling container: measures its content at natural height and, when that's
 * taller than the available space, shrinks it uniformly so everything fits. [minScale] caps
 * the shrink (default 0 = shrink as far as needed).
 */
@Composable
fun FitToHeight(
    modifier: Modifier = Modifier,
    minScale: Float = 0f,
    content: @Composable () -> Unit,
) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        val placeable = measurables.first().measure(
            constraints.copy(minWidth = 0, minHeight = 0, maxHeight = Constraints.Infinity),
        )
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val fit = if (placeable.height > height && placeable.height > 0) {
            (height.toFloat() / placeable.height).coerceAtLeast(minScale)
        } else 1f
        layout(width, height) {
            placeable.placeWithLayer((width - placeable.width) / 2, (height - placeable.height) / 2) {
                scaleX = fit
                scaleY = fit
            }
        }
    }
}
