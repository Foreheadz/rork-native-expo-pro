package com.rork.foreheadz.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.runtime.rememberCoroutineScope
import android.widget.Toast
import com.rork.foreheadz.services.ForeheadShare
import com.rork.foreheadz.ui.components.pressable
import kotlinx.coroutines.launch
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rork.foreheadz.model.CustomForehead
import com.rork.foreheadz.services.CustomForeheadStore
import com.rork.foreheadz.services.Haptics
import com.rork.foreheadz.ui.components.ArcadeButton
import com.rork.foreheadz.ui.components.ArcadeStyle
import com.rork.foreheadz.ui.components.CircleIconButton
import com.rork.foreheadz.ui.components.GameBackground
import com.rork.foreheadz.ui.theme.Palette
import com.rork.foreheadz.ui.theme.display
import com.rork.foreheadz.ui.theme.glow
import com.rork.foreheadz.ui.theme.hex
import com.rork.foreheadz.ui.theme.rounded
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The player's own Foreheadz: the mix-in toggle, a grid of their faces and an add button. */
@Composable
fun MyForeheadzScreen(onBack: () -> Unit) {
    val items by CustomForeheadStore.items.collectAsStateWithLifecycle()
    val mixIn by CustomForeheadStore.mixIn.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var editing by remember { mutableStateOf<CustomForehead?>(null) }
    var editorOpen by remember { mutableStateOf(false) }
    var sharingId by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val borders = listOf(Palette.Pink, Palette.Amber, Palette.Purple)

    if (editorOpen) {
        ForeheadEditorScreen(
            existing = editing,
            onClose = { editorOpen = false },
        )
        return
    }

    Box(Modifier.fillMaxSize()) {
        GameBackground()
        Column(
            Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircleIconButton(onClick = onBack, back = true)
                Spacer(Modifier.size(44.dp))
            }
            Column(
                Modifier.fillMaxWidth().weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    "MY FOREHEADZ",
                    style = display(32f, 2f).copy(
                        brush = Palette.TitleGradient,
                        shadow = glow(Palette.Pink.copy(alpha = 0.7f), 18f),
                    ),
                    maxLines = 1,
                )

                ToggleCard(mixIn = mixIn, onToggle = { CustomForeheadStore.setMixIn(context, it) })

                if (items.isEmpty()) {
                    Column(
                        Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                            .padding(bottom = 124.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) { EmptyState() }
                } else {
                  Column(
                    Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                        .padding(bottom = 124.dp),
                  ) {
                    Spacer(Modifier.height(18.dp))
                    Text(
                        "Tap the share button on a Forehead to share it with friends",
                        style = rounded(13f, FontWeight.SemiBold),
                        color = Color.White.copy(alpha = 0.5f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    )
                    Spacer(Modifier.height(14.dp))
                    items.chunked(2).forEachIndexed { rowIndex, rowItems ->
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            rowItems.forEachIndexed { index, item ->
                                ForeheadTile(
                                    item = item,
                                    border = borders[(rowIndex * 2 + index) % borders.size],
                                    modifier = Modifier.weight(1f),
                                    onClick = { Haptics.tap(); editing = item; editorOpen = true },
                                    sharing = sharingId == item.id,
                                    onShare = {
                                        if (sharingId == null) {
                                            Haptics.tap()
                                            sharingId = item.id
                                            scope.launch {
                                                val ok = ForeheadShare.share(context, item)
                                                sharingId = null
                                                if (!ok) {
                                                    Toast.makeText(context, "Couldn't share ${item.name}", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        }
                                    },
                                )
                            }
                            if (rowItems.size == 1) Spacer(Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(14.dp))
                    }
                  }
                }
            }
        }
        ArcadeButton(
            "Add a Forehead",
            onClick = { Haptics.tap(); editing = null; editorOpen = true },
            style = pinkArcade,
            icon = Icons.Filled.Add,
            height = 56.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 16.dp)
                .widthIn(max = 520.dp),
        )
    }
}

/** Arcade style matching the iOS pink "Add a Forehead" button. */
private val pinkArcade = ArcadeStyle(hex(0xFF3D8B), Palette.Pink, hex(0x9D0043), Palette.Pink)

@Composable
private fun ToggleCard(mixIn: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 16.dp)
            .background(Color.White.copy(alpha = 0.06f), RoundedCornerShape(20.dp))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(20.dp))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                "Mix my Foreheadz into games",
                style = rounded(17f, FontWeight.ExtraBold),
                color = Color.White,
            )
            Text(
                "Up to ${CustomForeheadStore.MAX_PER_GAME} of yours appear in each Single Player or Head to Head game",
                style = rounded(13f, FontWeight.Medium),
                color = Color.White.copy(alpha = 0.55f),
            )
        }
        Switch(
            checked = mixIn,
            onCheckedChange = { Haptics.tap(); onToggle(it) },
            colors = SwitchDefaults.colors(
                checkedTrackColor = Palette.Emerald,
                checkedThumbColor = Color.White,
                uncheckedTrackColor = Color.White.copy(alpha = 0.15f),
                uncheckedThumbColor = Color.White.copy(alpha = 0.7f),
            ),
        )
    }
}

@Composable
private fun EmptyState() {
    Column(
        Modifier.padding(top = 44.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("👋", style = display(44f))
        Text(
            "Put your people in the game",
            style = rounded(19f, FontWeight.ExtraBold),
            color = Color.White,
            modifier = Modifier.padding(top = 10.dp),
        )
        Text(
            "Snap a friend, the family dog or your boss, add four clues, and they'll pop up in your games.",
            style = rounded(14f, FontWeight.Medium),
            color = Color.White.copy(alpha = 0.5f),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp, start = 12.dp, end = 12.dp),
        )
    }
}

/** One face in the grid, drawn like the card in a game: the square crop with the face's own
 *  framing, the mask hiding everything below the line, a "?" in the dark zone, the name at the bottom. */
@Composable
private fun ForeheadTile(
    item: CustomForehead,
    border: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    sharing: Boolean,
    onShare: () -> Unit,
) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = item.updatedAt) {
        value = withContext(Dispatchers.IO) {
            CustomForeheadStore.photo(item.id, 480)?.let {
                CustomForehead.renderSquare(it, item.cropOffset, 480, item.cropX, item.zoom)
            }?.asImageBitmap()
        }
    }
    Box(
        modifier
            .aspectRatio(1f)
            .shadow(12.dp, RoundedCornerShape(20.dp), ambientColor = border.copy(alpha = 0.45f), spotColor = border.copy(alpha = 0.45f))
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .clickable(onClick = onClick),
    ) {
        val image = bitmap
        if (image != null) {
            val visible = item.visibleFraction.toFloat()
            Image(
                bitmap = image,
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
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
                style = display(34f),
                color = Color.White.copy(alpha = 0.08f),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 34.dp)
                    .fillMaxWidth(),
            )
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = border, strokeWidth = 3.dp, modifier = Modifier.size(26.dp))
            }
        }
        Text(
            item.name,
            style = rounded(16f, FontWeight.ExtraBold),
            color = Color.White,
            maxLines = 1,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 8.dp, end = 8.dp, bottom = 12.dp)
                .shadow(4.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black),
        )
        // Sends this face as a .foreheadz file (opens on iPhone and Android).
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .size(40.dp)
                .pressable(enabled = !sharing, onClick = onShare),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(32.dp)
                    .background(Color(0xFF0F0A1E).copy(alpha = 0.6f), CircleShape)
                    .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (sharing) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                } else {
                    Icon(
                        Icons.Filled.Share,
                        contentDescription = "Share ${item.name}",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

