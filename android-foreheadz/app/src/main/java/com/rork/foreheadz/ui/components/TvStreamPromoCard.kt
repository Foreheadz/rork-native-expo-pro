package com.rork.foreheadz.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rork.foreheadz.services.Haptics
import com.rork.foreheadz.ui.theme.Palette
import com.rork.foreheadz.ui.theme.display
import com.rork.foreheadz.ui.theme.rounded

/** Dimmed backdrop with the once-a-day "Stream to your TV for family fun" card. */
@Composable
fun TvStreamPromoCard(onSetItUp: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val cardShape = RoundedCornerShape(28.dp)
    val backdropInteraction = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(interactionSource = backdropInteraction, indication = null, onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        FitToHeight(Modifier.fillMaxSize().safeBarsPadding().padding(vertical = 12.dp)) {
            Column(
                Modifier
                    .padding(horizontal = 32.dp)
                    .widthIn(max = 340.dp)
                    .clickable(interactionSource = cardInteraction, indication = null) { }
                    .shadow(24.dp, cardShape)
                    .background(Palette.IndigoNight, cardShape)
                    .border(1.dp, Color.White.copy(alpha = 0.12f), cardShape)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    Modifier
                        .size(76.dp)
                        .background(Palette.Emerald.copy(alpha = 0.12f), CircleShape)
                        .border(1.dp, Palette.Emerald.copy(alpha = 0.35f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Tv, contentDescription = null, tint = Palette.Emerald, modifier = Modifier.size(32.dp))
                }
                Text(
                    "STREAM TO YOUR TV",
                    style = display(24f).copy(brush = Palette.TitleGradient),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
                Text("for family fun", style = rounded(15f, FontWeight.ExtraBold), color = Palette.Emerald)
                Text(
                    "Mirror the game so the whole room can guess together.",
                    style = rounded(13f, FontWeight.SemiBold),
                    color = Color.White.copy(alpha = 0.55f),
                    textAlign = TextAlign.Center,
                )
                ArcadeButton(
                    "Set It Up",
                    onClick = { Haptics.tap(); openCastSettings(context); onSetItUp() },
                    style = ArcadeStyle.Coral,
                    icon = Icons.Filled.Cast,
                )
                Text(
                    "Maybe later",
                    style = rounded(14f, FontWeight.SemiBold),
                    color = Color.White.copy(alpha = 0.45f),
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .pressable { onDismiss() },
                )
            }
        }
    }
}
