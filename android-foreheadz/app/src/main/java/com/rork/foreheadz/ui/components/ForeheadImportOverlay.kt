package com.rork.foreheadz.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rork.foreheadz.model.CustomForehead
import com.rork.foreheadz.services.ForeheadImport
import com.rork.foreheadz.services.Haptics
import com.rork.foreheadz.ui.theme.Palette
import com.rork.foreheadz.ui.theme.display
import com.rork.foreheadz.ui.theme.hex
import com.rork.foreheadz.ui.theme.rounded
import kotlinx.coroutines.delay

/** Confirmation card for a forehead someone sent, plus the "added" banner afterwards. */
@Composable
fun ForeheadImportOverlay() {
    val pending by ForeheadImport.pending.collectAsStateWithLifecycle()
    val notice by ForeheadImport.notice.collectAsStateWithLifecycle()

    pending?.let { incoming ->
        // Show only the forehead as it appears in the game — never the sender's full
        // photo, even when an older build or iPhone sent it.
        val image = remember(incoming) {
            CustomForehead.renderGameCard(
                incoming.photo,
                incoming.item.cropOffset,
                incoming.item.visibleFraction,
                480,
                incoming.item.cropX,
                incoming.item.zoom,
            ).asImageBitmap()
        }
        val photoSide = (LocalConfiguration.current.screenHeightDp * 0.22f).coerceIn(90f, 168f).dp
        Dialog(
            onDismissRequest = { ForeheadImport.cancel() },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Column(
                Modifier
                    .padding(24.dp)
                    .widthIn(max = 380.dp)
                    .fillMaxWidth()
                    .shadow(24.dp, RoundedCornerShape(28.dp), ambientColor = Palette.Pink, spotColor = Palette.Pink)
                    .background(Palette.IndigoNight, RoundedCornerShape(28.dp))
                    .border(1.dp, Palette.Pink.copy(alpha = 0.4f), RoundedCornerShape(28.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    "SOMEONE SENT YOU A FOREHEAD",
                    style = rounded(11f, FontWeight.Black, 1.4f),
                    color = Palette.Pink,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(14.dp))
                Image(
                    bitmap = image,
                    contentDescription = incoming.item.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(photoSide)
                        .clip(RoundedCornerShape(22.dp))
                        .border(2.dp, Palette.Amber, RoundedCornerShape(22.dp)),
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    incoming.item.name,
                    style = display(26f, 1f),
                    color = Color.White,
                    maxLines = 1,
                )
                if (incoming.item.clues.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        incoming.item.clues.take(4).forEachIndexed { index, clue ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier
                                        .size(20.dp)
                                        .background(Palette.Amber.copy(alpha = 0.18f), CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("${index + 1}", style = rounded(11f, FontWeight.Black), color = Palette.Amber)
                                }
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    clue,
                                    style = rounded(14f, FontWeight.SemiBold),
                                    color = Color.White.copy(alpha = 0.8f),
                                    maxLines = 2,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    "Tap Add to My Foreheadz to add this forehead to your game.",
                    style = rounded(13f, FontWeight.SemiBold),
                    color = Color.White.copy(alpha = 0.65f),
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                ArcadeButton(
                    "Add to My Foreheadz",
                    onClick = { Haptics.tap(); ForeheadImport.confirm() },
                    style = importArcade,
                    icon = Icons.Filled.Add,
                    height = 54.dp,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "Not now",
                    style = rounded(15f, FontWeight.Bold),
                    color = Color.White.copy(alpha = 0.6f),
                    modifier = Modifier
                        .pressable { Haptics.tap(); ForeheadImport.cancel() }
                        .padding(10.dp),
                )
            }
        }
    }

    ImportBanner(notice)
}

@Composable
private fun ImportBanner(notice: ForeheadImport.Notice?) {
    var visible by remember { mutableStateOf(false) }
    var shown by remember { mutableStateOf<ForeheadImport.Notice?>(null) }
    LaunchedEffect(notice) {
        if (notice == null) return@LaunchedEffect
        shown = notice
        visible = true
        delay(3000)
        visible = false
        ForeheadImport.clearNotice()
    }
    val added = shown == ForeheadImport.Notice.Added
    val tint = if (added) Palette.Emerald else Palette.Coral
    Box(Modifier.fillMaxSize().safeDrawingPadding().padding(top = 8.dp), contentAlignment = Alignment.TopCenter) {
        AnimatedVisibility(
            visible,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
        ) {
            Row(
                Modifier
                    .shadow(16.dp, CircleShape, ambientColor = tint, spotColor = tint)
                    .background(Palette.IndigoNight.copy(alpha = 0.95f), CircleShape)
                    .border(1.dp, tint.copy(alpha = 0.5f), CircleShape)
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    if (added) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                    null,
                    tint = tint,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    if (added) "ADDED TO MY FOREHEADZ" else "THAT FILE ISN'T A FOREHEAD",
                    style = rounded(12f, FontWeight.Black, 1.2f),
                    color = tint,
                )
            }
        }
    }
}

/** Same pink as the "Add a Forehead" button. */
private val importArcade = ArcadeStyle(hex(0xFF3D8B), Palette.Pink, hex(0x9D0043), Palette.Pink)
