package com.rork.foreheadz.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rork.foreheadz.model.ForeheadLook
import com.rork.foreheadz.model.Portrait
import com.rork.foreheadz.ui.theme.Palette
import com.rork.foreheadz.ui.theme.display
import com.rork.foreheadz.ui.theme.rounded

private val contrast = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            1.1f, 0f, 0f, 0f, -12.75f,
            0f, 1.1f, 0f, 0f, -12.75f,
            0f, 0f, 1.1f, 0f, -12.75f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

/** The masked portrait: only the top slice (hair + forehead) is visible. */
@Composable
fun ForeheadCard(
    portrait: Portrait?,
    modifier: Modifier = Modifier,
    look: ForeheadLook = ForeheadLook.Original,
    isLoading: Boolean = false,
    label: String = "WHO IS IT?",
    /** Shows the amber "My Foreheadz" tag for a player-made face. */
    isCustom: Boolean = false,
) {
    val pulse by rememberInfiniteTransition(label = "card").animateFloat(
        0.6f, 1f, infiniteRepeatable(tween(1000), RepeatMode.Reverse), label = "labelPulse",
    )
    val shape = RoundedCornerShape(30.dp)
    Box(modifier = modifier.aspectRatio(1f), contentAlignment = Alignment.BottomCenter) {
        Box(
            Modifier
                .fillMaxSize()
                .blur(28.dp)
                .graphicsLayer { alpha = 0.35f }
                .background(Brush.linearGradient(listOf(Palette.Purple, Palette.Indigo)), shape),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .shadow(20.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
                .clip(shape)
                .background(hex05)
                .border(2.dp, Color.White.copy(alpha = 0.12f), shape),
            contentAlignment = Alignment.Center,
        ) {
            Crossfade(targetState = portrait, label = "portrait") { current ->
                when {
                    current != null -> MaskedPortrait(current, look)
                    isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Palette.Purple, strokeWidth = 4.dp)
                    }
                    else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.AccountBox, null, tint = Color.White.copy(alpha = 0.2f), modifier = Modifier.size(64.dp))
                    }
                }
            }
        }
        Text(
            text = label,
            color = Color.White,
            style = rounded(12f, FontWeight.ExtraBold, 1.5f),
            modifier = Modifier
                .offset(y = 14.dp)
                .graphicsLayer { alpha = pulse }
                .shadow(10.dp, CircleShape, ambientColor = Palette.Purple, spotColor = Palette.Purple)
                .background(Brush.horizontalGradient(listOf(Palette.Purple, Palette.Indigo)), CircleShape)
                .padding(horizontal = 16.dp, vertical = 7.dp),
        )
        if (isCustom && portrait != null) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
                    .shadow(8.dp, CircleShape, ambientColor = Palette.Amber, spotColor = Palette.Amber)
                    .background(Palette.Amber, CircleShape)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Filled.Star,
                    contentDescription = null,
                    tint = Palette.Night,
                    modifier = Modifier.size(12.dp),
                )
                Spacer(Modifier.size(4.dp))
                Text(
                    "MY FOREHEADZ",
                    style = rounded(10f, FontWeight.ExtraBold, 1f),
                    color = Palette.Night,
                )
            }
        }
    }
}

private val hex05 = Color.White.copy(alpha = 0.05f)

@Composable
private fun MaskedPortrait(portrait: Portrait, look: ForeheadLook) {
    val visible = portrait.visibleFraction.toFloat()
    Box(Modifier.fillMaxSize()) {
        Image(
            bitmap = if (look == ForeheadLook.Blurred) portrait.blurred ?: portrait.image else portrait.image,
            contentDescription = "Mystery forehead",
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter,
            colorFilter = contrast,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                    when (look) {
                        ForeheadLook.Mirrored -> scaleX = -1f
                        ForeheadLook.CloseUp -> {
                            scaleX = 1.35f
                            scaleY = 1.35f
                            transformOrigin = TransformOrigin(0.5f, 0f)
                        }
                        ForeheadLook.Original, ForeheadLook.Blurred -> Unit
                    }
                }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = Brush.verticalGradient(
                            0f to Color.Black,
                            (visible - 0.08f).coerceAtLeast(0f) to Color.Black,
                            visible to Color.Transparent,
                        ),
                        blendMode = BlendMode.DstIn,
                    )
                },
        )
        Text(
            "?",
            style = display(64f),
            color = Color.White.copy(alpha = 0.08f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 18.dp)
                .fillMaxWidth(),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}
