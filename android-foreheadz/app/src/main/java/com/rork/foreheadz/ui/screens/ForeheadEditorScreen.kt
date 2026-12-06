package com.rork.foreheadz.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.rork.foreheadz.model.CustomForehead
import com.rork.foreheadz.services.CustomForeheadStore
import com.rork.foreheadz.services.Haptics
import com.rork.foreheadz.ui.components.ArcadeButton
import com.rork.foreheadz.ui.components.ArcadeStyle
import com.rork.foreheadz.ui.components.CircleIconButton
import com.rork.foreheadz.ui.components.pressable
import com.rork.foreheadz.ui.theme.Palette
import com.rork.foreheadz.ui.theme.display
import com.rork.foreheadz.ui.theme.hex
import com.rork.foreheadz.ui.theme.rounded
import java.io.File
import kotlin.math.abs
import kotlinx.coroutines.launch

private enum class CropMode { Mask, Pan }

/** Add or edit one of the player's own Foreheadz: photo, forehead crop, name and four clues. */
@Composable
fun ForeheadEditorScreen(existing: CustomForehead?, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var photo by remember { mutableStateOf<Bitmap?>(null) }
    var photoChanged by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var clues by remember { mutableStateOf(List(4) { existing?.clues?.getOrNull(it) ?: "" }) }
    var visible by remember { mutableFloatStateOf((existing?.visibleFraction ?: 0.42).toFloat()) }
    var cropOffset by remember { mutableFloatStateOf((existing?.cropOffset ?: 0.1).toFloat()) }
    var showDelete by remember { mutableStateOf(false) }
    var saveFailed by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    // Load an existing face's photo once.
    remember(existing?.id) {
        if (existing != null && photo == null) {
            scope.launch {
                val loaded = CustomForeheadStore.photo(existing.id, 720)
                if (loaded != null) photo = loaded
            }
        }
        existing?.id
    }

    val trimmedName = name.trim()
    val trimmedClues = clues.map { it.trim() }
    val canSave = photo != null && trimmedName.isNotEmpty() && trimmedClues.all { it.isNotEmpty() }
    val missing = when {
        photo == null -> "Add a photo"
        trimmedName.isEmpty() -> "Add a name"
        else -> "Add all 4 clues"
    }

    fun applyNewBitmap(bitmap: Bitmap) {
        photo = CustomForehead.downscale(bitmap)
        photoChanged = true
        cropOffset = 0.1f
        visible = 0.42f
        Haptics.tap()
    }

    fun newCameraFile(): Uri {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        val file = File(dir, "forehead_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                busy = true
                val bitmap = decodeUri(context, uri)
                busy = false
                if (bitmap != null) applyNewBitmap(bitmap)
            }
        }
    }
    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingCameraUri
        if (ok && uri != null) {
            scope.launch {
                busy = true
                val bitmap = decodeUri(context, uri)
                busy = false
                if (bitmap != null) applyNewBitmap(bitmap)
            }
        }
    }

    Box(Modifier.fillMaxSize().background(Color(0xFF140C28)).imePadding()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircleIconButton(onClick = onClose, back = true)
                Text(
                    if (existing == null) "Add a Forehead" else "Edit Forehead",
                    style = rounded(17f, FontWeight.ExtraBold),
                    color = Color.White,
                )
                Spacer(Modifier.size(44.dp))
            }

            CropPreview(
                photo = photo,
                visible = visible,
                cropOffset = cropOffset,
                onVisibleChange = { visible = it },
                onOffsetChange = { cropOffset = it },
                modifier = Modifier.padding(top = 14.dp),
            )

            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PillButton(
                    "Choose Photo",
                    Icons.Filled.PhotoLibrary,
                    modifier = Modifier.weight(1f),
                ) {
                    Haptics.tap()
                    pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                PillButton(
                    "Take Photo",
                    Icons.Filled.CameraAlt,
                    modifier = Modifier.weight(1f),
                ) {
                    Haptics.tap()
                    val uri = newCameraFile()
                    pendingCameraUri = uri
                    takePicture.launch(uri)
                }
            }

            GlowField(
                value = name,
                onValueChange = { if (it.length <= 40) name = it },
                placeholder = "Uncle Ray",
                tint = Palette.Pink,
                isFocused = false,
                onFocusChange = {},
                filled = name.isNotEmpty(),
                modifier = Modifier.padding(top = 14.dp),
            )

            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .background(Color.White.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(16.dp)),
            ) {
                Text(
                    "CLUES · HARDEST TO EASIEST",
                    style = rounded(11f, FontWeight.Bold, 2f),
                    color = Color.White.copy(alpha = 0.45f),
                    modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 4.dp),
                )
                val clueHints = listOf(
                    "Hardest: a deep-cut fact",
                    "A bit easier",
                    "Easier still",
                    "Easiest: a dead giveaway",
                )
                clueHints.forEachIndexed { index, hint ->
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "${index + 1}",
                            style = display(17f),
                            color = Palette.Pink.copy(alpha = 0.85f),
                            modifier = Modifier.size(width = 20.dp, height = 24.dp),
                        )
                        GlowField(
                            value = clues[index],
                            onValueChange = { value ->
                                if (value.length <= 70) clues = clues.toMutableList().also { it[index] = value }
                            },
                            placeholder = hint,
                            tint = Palette.Pink,
                            isFocused = false,
                            onFocusChange = {},
                            filled = clues[index].isNotEmpty(),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            if (existing != null) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp)
                        .pressable(onClick = { showDelete = true }),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Delete, null, tint = Palette.Red, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Delete this Forehead", style = rounded(15f, FontWeight.Bold), color = Palette.Red)
                }
            }
            Spacer(Modifier.height(96.dp))
        }

        ArcadeButton(
            if (canSave) "Save Forehead" else missing,
            onClick = {
                if (!canSave) return@ArcadeButton
                busy = true
                scope.launch {
                    val item = CustomForehead(
                        id = existing?.id ?: java.util.UUID.randomUUID().toString(),
                        name = trimmedName,
                        clues = trimmedClues,
                        visibleFraction = visible.toDouble(),
                        cropOffset = cropOffset.toDouble(),
                        updatedAt = System.currentTimeMillis(),
                    )
                    val needsPhoto = existing == null || photoChanged
                    val ok = CustomForeheadStore.save(item, if (needsPhoto) photo else null)
                    busy = false
                    if (ok) {
                        Haptics.tap()
                        onClose()
                    } else {
                        saveFailed = true
                    }
                }
            },
            style = if (canSave) pinkArcade else ArcadeStyle.Disabled,
            enabled = canSave && !busy,
            height = 56.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 20.dp, vertical = 14.dp),
        )
    }

    if (busy) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Palette.Pink, strokeWidth = 4.dp)
        }
    }

    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text("Delete this Forehead?") },
            text = { Text("It will no longer appear in your games.") },
            confirmButton = {
                TextButton(onClick = {
                    showDelete = false
                    val item = existing
                    if (item != null) {
                        scope.launch {
                            CustomForeheadStore.delete(item)
                            onClose()
                        }
                    }
                }) { Text("Delete", color = Palette.Red) }
            },
            dismissButton = {
                TextButton(onClick = { showDelete = false }) { Text("Cancel") }
            },
        )
    }
    if (saveFailed) {
        AlertDialog(
            onDismissRequest = { saveFailed = false },
            title = { Text("Couldn't save") },
            text = { Text("The photo couldn't be stored on this phone. Free up some space and try again.") },
            confirmButton = { TextButton(onClick = { saveFailed = false }) { Text("OK") } },
        )
    }
}

/** Arcade pink for the editor's save button (shared with My Foreheadz). */
private val pinkArcade = ArcadeStyle(hex(0xFF3D8B), Palette.Pink, hex(0x9D0043), Palette.Pink)

private suspend fun decodeUri(context: android.content.Context, uri: Uri): Bitmap? =
    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 1400) sample *= 2
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            }
        }.getOrNull()
    }

@Composable
private fun PillButton(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(25.dp)
    Row(
        modifier = modifier
            .height(50.dp)
            .pressable(onClick = onClick)
            .background(Color.White.copy(alpha = 0.07f), shape)
            .border(1.dp, Color.White.copy(alpha = 0.14f), shape),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(18.dp))
        Spacer(Modifier.size(8.dp))
        Text(text, style = rounded(15f, FontWeight.Bold), color = Color.White, maxLines = 1)
    }
}

/** Square preview of the forehead card. Drag the photo up or down to frame it; drag the
 *  white line to choose how much of the face stays hidden. */
@Composable
private fun CropPreview(
    photo: Bitmap?,
    visible: Float,
    cropOffset: Float,
    onVisibleChange: (Float) -> Unit,
    onOffsetChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var mode by remember { mutableStateOf<CropMode?>(null) }
    var startVisible by remember { mutableFloatStateOf(0f) }
    var startOffset by remember { mutableFloatStateOf(0f) }

    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .shadow(10.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.05f))
            .border(2.dp, Color.White.copy(alpha = 0.14f), shape)
            .pointerInput(photo) {
                detectDragGestures(
                    onDragStart = { pos ->
                        val side = size.width.toFloat()
                        mode = if (abs(pos.y - side * visible) < 40.dp.toPx()) CropMode.Mask else CropMode.Pan
                        startVisible = visible
                        startOffset = cropOffset
                    },
                    onDragEnd = { mode = null },
                    onDragCancel = { mode = null },
                ) { change, drag ->
                    change.consume()
                    val side = size.width.toFloat()
                    when (mode) {
                        CropMode.Mask -> onVisibleChange(
                            (startVisible + drag.y / side).coerceIn(CustomForehead.VISIBLE_RANGE.start.toFloat(), CustomForehead.VISIBLE_RANGE.endInclusive.toFloat()),
                        )
                        CropMode.Pan -> {
                            if (photo != null && photo.height > photo.width) {
                                val overflow = side * (photo.height.toFloat() / photo.width) - side
                                if (overflow > 1f) {
                                    onOffsetChange((startOffset - drag.y / overflow).coerceIn(0f, 1f))
                                }
                            }
                        }
                        null -> {}
                    }
                }
            },
    ) {
        val image = photo
        if (image == null) {
            Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    Icons.Filled.Person,
                    null,
                    tint = Palette.Pink.copy(alpha = 0.7f),
                    modifier = Modifier.size(54.dp),
                )
                Text(
                    "Choose or take a photo",
                    style = rounded(16f, FontWeight.Bold),
                    color = Color.White.copy(alpha = 0.7f),
                    modifier = Modifier.padding(top = 10.dp),
                )
                Text(
                    "Faces looking straight at the camera work best",
                    style = rounded(13f, FontWeight.Medium),
                    color = Color.White.copy(alpha = 0.4f),
                )
            }
        } else {
            val portrait = image.height >= image.width
            // Fraction of the square the photo overflows (0 for landscape: it fits the height).
            val overflow = if (portrait) image.height.toFloat() / image.width - 1f else 0f
            Image(
                bitmap = image.asImageBitmap(),
                contentDescription = "Forehead photo",
                contentScale = if (portrait) ContentScale.FillWidth else ContentScale.FillHeight,
                alignment = Alignment.TopCenter,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        // Sliding the photo up mirrors the saved crop offset.
                        translationY = -(overflow * size.width) * cropOffset
                    },
            )
            // Everything below the line is what the game hides.
            Box(Modifier.fillMaxSize().background(fadeBrush(visible)))
            MaskLine(visible = visible, dragging = mode == CropMode.Mask, modifier = Modifier.fillMaxSize())
            Text(
                "Drag the line to hide the face · drag the photo to frame it",
                style = rounded(12f, FontWeight.SemiBold),
                color = Color.White.copy(alpha = 0.75f),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp, start = 16.dp, end = 16.dp),
            )
        }
    }
}

/** The white crop line with its round drag handle, positioned `visible` of the way down. */
@Composable
private fun MaskLine(visible: Float, dragging: Boolean, modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .fillMaxWidth()
                .graphicsLayer { translationY = size.height * visible },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .shadow(4.dp, CircleShape, ambientColor = Palette.Pink, spotColor = Palette.Pink)
                    .background(Color.White),
            )
            Box(
                Modifier
                    .padding(top = 4.dp)
                    .size(if (dragging) 30.dp else 26.dp)
                    .shadow(4.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
                    .background(Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text("↕", style = display(11f), color = Color(0xFF0F0A1E))
            }
        }
    }
}
