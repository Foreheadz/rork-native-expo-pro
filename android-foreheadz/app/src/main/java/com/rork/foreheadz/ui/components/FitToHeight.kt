package com.rork.foreheadz.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlin.math.max

/**
 * Static, non-scrolling container: measures its content at natural height and, when that's
 * taller than the available space, shrinks it uniformly so everything fits. [minScale] caps
 * the shrink (default 0 = shrink as far as needed). [topAligned] pins the content to the top
 * instead of centering it.
 */
@Composable
fun FitToHeight(
    modifier: Modifier = Modifier,
    minScale: Float = 0f,
    topAligned: Boolean = false,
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
            val x = (width - placeable.width) / 2
            if (topAligned) {
                placeable.placeWithLayer(x, 0) {
                    transformOrigin = TransformOrigin(0.5f, 0f)
                    scaleX = fit
                    scaleY = fit
                }
            } else {
                placeable.placeWithLayer(x, (height - placeable.height) / 2) {
                    scaleX = fit
                    scaleY = fit
                }
            }
        }
    }
}

/**
 * Safe-area padding for system bars and display cutout only. Unlike `safeDrawingPadding()`
 * it ignores the keyboard, so [FitScreen] can slide the page instead of shrinking it.
 */
@Composable
fun Modifier.safeBarsPadding(): Modifier = windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout))

/** Tracks the region [FitScreen] keeps above the keyboard (see [fitKeyboardAnchor]). */
@Stable
class FitScreenState {
    internal var contentCoords: LayoutCoordinates? = null
    internal var anchorCoords: LayoutCoordinates? = null
    internal var anchorTop by mutableFloatStateOf(-1f)
    internal var anchorBottom by mutableFloatStateOf(-1f)

    internal fun refreshAnchor() {
        val content = contentCoords
        val anchor = anchorCoords
        if (content == null || anchor == null || !content.isAttached || !anchor.isAttached) return
        val top = content.localPositionOf(anchor, Offset.Zero).y
        anchorTop = top
        anchorBottom = top + anchor.size.height
    }
}

@Composable
fun rememberFitScreenState(): FitScreenState = remember { FitScreenState() }

/** Marks the region [FitScreen] slides above the keyboard while its `keyboardActive` is true. */
fun Modifier.fitKeyboardAnchor(state: FitScreenState): Modifier = onGloballyPositioned {
    state.anchorCoords = it
    state.refreshAnchor()
}

/**
 * Fixed page that fits every phone: content shrinks evenly (via [FitToHeight]) when it's taller
 * than the screen, and falls back to gentle scrolling below [minScale] so text stays readable.
 * While [keyboardActive], the page slides up just enough to keep the [fitKeyboardAnchor]
 * region above the keyboard. Parents must not pad for the IME (use system bars + cutout).
 */
@Composable
fun FitScreen(
    modifier: Modifier = Modifier,
    minScale: Float = 0.72f,
    topAligned: Boolean = false,
    keyboardActive: Boolean = false,
    state: FitScreenState = rememberFitScreenState(),
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val imePx = WindowInsets.ime.getBottom(density)
    var useScroll by remember { mutableStateOf(false) }
    var availPx by remember { mutableIntStateOf(0) }
    var naturalPx by remember { mutableIntStateOf(0) }
    var containerTopPx by remember { mutableFloatStateOf(0f) }
    var rootHeightPx by remember { mutableIntStateOf(0) }

    LaunchedEffect(naturalPx, availPx) {
        if (naturalPx > 0 && availPx > 0) useScroll = availPx.toFloat() / naturalPx < minScale
    }

    val outer = modifier
        .clipToBounds()
        .onGloballyPositioned {
            availPx = it.size.height
            containerTopPx = it.positionInRoot().y
            rootHeightPx = it.findRootCoordinates().size.height
        }

    if (useScroll) {
        Box(outer, contentAlignment = Alignment.TopCenter) {
            Box(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
                Box(Modifier.onSizeChanged { naturalPx = it.height }) { content() }
            }
        }
        return
    }

    val fit = if (naturalPx > 0 && availPx > 0) (availPx.toFloat() / naturalPx).coerceIn(minScale, 1f) else 1f
    val contentTop = containerTopPx + if (topAligned) 0f else (availPx - naturalPx * fit) / 2f
    val marginPx = with(density) { 12.dp.toPx() }
    val capPadPx = with(density) { 4.dp.toPx() }
    val slideTarget = if (keyboardActive && imePx > 0 && state.anchorBottom >= 0f && rootHeightPx > 0) {
        val needed = contentTop + state.anchorBottom * fit + marginPx - (rootHeightPx - imePx)
        val cap = contentTop + state.anchorTop * fit - containerTopPx - capPadPx
        needed.coerceIn(0f, max(cap, 0f))
    } else 0f
    val slide by animateFloatAsState(slideTarget, spring(dampingRatio = 0.85f, stiffness = 300f), label = "fitSlide")

    FitToHeight(
        outer.graphicsLayer { translationY = -slide },
        minScale = minScale,
        topAligned = topAligned,
    ) {
        Box(
            Modifier
                .onSizeChanged { naturalPx = it.height }
                .onGloballyPositioned {
                    state.contentCoords = it
                    state.refreshAnchor()
                },
            contentAlignment = Alignment.TopCenter,
        ) { content() }
    }
}
