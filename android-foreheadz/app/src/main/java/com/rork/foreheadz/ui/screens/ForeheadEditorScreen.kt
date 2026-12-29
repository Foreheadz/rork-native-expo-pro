package com.rork.foreheadz.ui.screens

import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import com.rork.foreheadz.services.BackgroundReplacer
import kotlinx.coroutines.Job
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt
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

private enum class CropMode { Mask, Pan, Pinch }
private enum class StudioState { Idle, Working, Failed }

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
    var cropX by remember { mutableFloatStateOf((existing?.cropX ?: 0.5).toFloat()) }
    var zoom by remember { mutableFloatStateOf((existing?.zoom ?: 1.0).toFloat()) }
    var gender by remember { mutableStateOf(existing?.gender) }
    var showDelete by remember { mutableStateOf(false) }
    var saveFailed by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    // The photo as picked; studioPhoto is the same photo on the built-in Foreheadz backdrop.
    var originalPhoto by remember { mutableStateOf<Bitmap?>(null) }
    var studioPhoto by remember { mutableStateOf<Bitmap?>(null) }
    // A saved photo may already have a studio background, so replacing it is opt-in when editing.
    var useStudio by remember { mutableStateOf(existing == null) }
    var studioState by remember { mutableStateOf(StudioState.Idle) }
    var studioJob by remember { mutableStateOf<Job?>(null) }

    // Load an existing face's photo once.
    remember(existing?.id) {
        if (existing != null && photo == null) {
            scope.launch {
                val loaded = CustomForeheadStore.photo(existing.id, 720)
                if (loaded != null) {
                    photo = loaded
                    originalPhoto = loaded
                }
            }
        }
        existing?.id
    }

    val trimmedName = name.trim()
    val trimmedClues = clues.map { it.trim() }
    val canSave = photo != null && studioState != StudioState.Working &&
        trimmedName.isNotEmpty() && trimmedClues.all { it.isNotEmpty() }
    val missing = when {
        photo == null -> "Add a photo"
        studioState == StudioState.Working -> "Removing background…"
        trimmedName.isEmpty() -> "Add a name"
        else -> "Add all 4 clues"
    }

    /** Swaps in the studio-backdrop version, making it on the phone the first time. */
    fun makeStudioPhoto() {
        val original = originalPhoto ?: return
        studioPhoto?.let {
            photo = it
            photoChanged = true
            return
        }
        studioJob?.cancel()
        studioState = StudioState.Working
        studioJob = scope.launch {
            val result = BackgroundReplacer.studioVersion(original)
            if (originalPhoto !== original) return@launch
            studioPhoto = result
            studioState = if (result == null) StudioState.Failed else StudioState.Idle
            if (result != null && useStudio) {
                photo = result
                photoChanged = true
                Haptics.tap()
            }
        }
    }

    fun setUseStudio(on: Boolean) {
        useStudio = on
        Haptics.tap()
        if (on) {
            makeStudioPhoto()
        } else {
            studioJob?.cancel()
            studioState = StudioState.Idle
            val original = originalPhoto
            if (original != null && photo !== original) {
                photo = original
                photoChanged = true
            }
        }
    }

    fun applyNewBitmap(bitmap: Bitmap) {
        val scaled = CustomForehead.downscale(bitmap)
        studioJob?.cancel()
        studioPhoto = null
        studioState = StudioState.Idle
        originalPhoto = scaled
        photo = scaled
        photoChanged = true
        cropOffset = 0.1f
        cropX = 0.5f
        zoom = 1f
        visible = 0.42f
        Haptics.tap()
        if (useStudio) makeStudioPhoto()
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
                .statusBarsPadding()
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

            GameCardEditor(
                photo = photo,
                visible = visible,
                offsetY = cropOffset,
                offsetX = cropX,
                zoom = zoom,
                onVisibleChange = { visible = it },
                onOffsetChange = { x, y -> cropX = x; cropOffset = y },
                onZoomChange = { zoom = it },
                modifier = Modifier.padding(top = 18.dp),
            )

            ZoomControls(
                zoom = zoom,
                enabled = photo != null,
                onZoomChange = { zoom = it },
                modifier = Modifier.padding(top = 18.dp),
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

            if (photo != null) {
                StudioToggle(
                    on = useStudio,
                    state = studioState,
                    onChange = ::setUseStudio,
                    modifier = Modifier.padding(top = 12.dp),
                )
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

            // Boy / girl choice so the game's wrong answers match the face.
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .background(Color.White.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Is this a …",
                    style = rounded(14f, FontWeight.SemiBold),
                    color = Color.White.copy(alpha = 0.5f),
                )
                Spacer(Modifier.weight(1f))
                listOf("Boy" to "male", "Girl" to "female").forEach { (label, value) ->
                    val selected = gender == value
                    Text(
                        label,
                        style = rounded(15f, FontWeight.Bold),
                        color = if (selected) Palette.Night else Color.White.copy(alpha = 0.7f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) Palette.Pink else Color.White.copy(alpha = 0.06f))
                            .pressable(onClick = { gender = if (selected) null else value; Haptics.tap() })
                            .padding(horizontal = 18.dp, vertical = 9.dp),
                    )
                    Spacer(Modifier.size(8.dp))
                }
            }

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
            Spacer(Modifier.height(120.dp))
        }

        // Solid footer so fields never show through the button while scrolling.
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(0f to Color.Transparent, 0.3f to Color(0xFF140C28)))
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
        ) {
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
                            cropX = cropX.toDouble(),
                            zoom = zoom.toDouble(),
                            gender = gender,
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
                    .fillMaxWidth(),
            )
        }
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
private fun StudioToggle(on: Boolean, state: StudioState, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    val status = when (state) {
        StudioState.Working -> "Removing the background…"
        StudioState.Failed -> if (on) "Couldn't find a person, keeping the original" else "Keeping the original background"
        StudioState.Idle -> if (on) "Matches the built-in Foreheadz" else "Keeping the original background"
    }
    Row(
        modifier
            .fillMaxWidth()
            .height(64.dp)
            .background(Color.White.copy(alpha = 0.06f), shape)
            .border(1.dp, Color.White.copy(alpha = 0.12f), shape)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Filled.Person,
            null,
            tint = if (on) Palette.Pink else Color.White.copy(alpha = 0.5f),
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.size(14.dp))
        Column(Modifier.weight(1f)) {
            Text("Studio background", style = rounded(16f, FontWeight.Bold), color = Color.White)
            Text(
                status,
                style = rounded(12f, FontWeight.Medium),
                color = if (state == StudioState.Failed && on) Palette.Amber else Color.White.copy(alpha = 0.5f),
                maxLines = 1,
            )
        }
        if (state == StudioState.Working) {
            CircularProgressIndicator(color = Palette.Pink, strokeWidth = 3.dp, modifier = Modifier.size(24.dp))
        } else {
            Switch(
                checked = on,
                onCheckedChange = onChange,
                colors = SwitchDefaults.colors(checkedTrackColor = Palette.Pink, checkedThumbColor = Color.White),
            )
        }
    }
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

private val cardContrast = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            1.1f, 0f, 0f, 0f, -12.75f,
            0f, 1.1f, 0f, 0f, -12.75f,
            0f, 0f, 1.1f, 0f, -12.75f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

/** Live preview drawn exactly like the in-game forehead card. Pinch to zoom, drag the photo to
 *  frame it, drag the white line to choose how much of the face stays hidden. While framing, a
 *  faint ghost of the hidden part shows so the face can be lined up; at rest it is the game look. */
@Composable
private fun GameCardEditor(
    photo: Bitmap?,
    visible: Float,
    offsetY: Float,
    offsetX: Float,
    zoom: Float,
    onVisibleChange: (Float) -> Unit,
    onOffsetChange: (x: Float, y: Float) -> Unit,
    onZoomChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var mode by remember { mutableStateOf<CropMode?>(null) }
    val currentVisible by rememberUpdatedState(visible)
    val currentX by rememberUpdatedState(offsetX)
    val currentY by rememberUpdatedState(offsetY)
    val currentZoom by rememberUpdatedState(zoom)
    val image = remember(photo) { photo?.asImageBitmap() }
    val pulse by rememberInfiniteTransition(label = "editorCard").animateFloat(
        0.6f, 1f, infiniteRepeatable(tween(1000), RepeatMode.Reverse), label = "labelPulse",
    )
    val ghost by animateFloatAsState(
        if (mode == CropMode.Pan || mode == CropMode.Pinch) 0.28f else 0f, tween(200), label = "ghost",
    )
    val shape = RoundedCornerShape(30.dp)

    Box(modifier.fillMaxWidth().padding(bottom = 14.dp).aspectRatio(1f), contentAlignment = Alignment.BottomCenter) {
        Box(
            Modifier
                .fillMaxSize()
                .blur(28.dp)
                .graphicsLayer { alpha = 0.35f }
                .background(Brush.linearGradient(listOf(Palette.Purple, Palette.Indigo)), shape),
        )
        Box(
            Modifier
                .fillMaxSize()
                .shadow(20.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
                .clip(shape)
                .background(Color.White.copy(alpha = 0.05f))
                .border(2.dp, Color.White.copy(alpha = 0.12f), shape)
                .pointerInput(photo) {
                    val source = photo ?: return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val side = size.width.toFloat()
                        var vis = currentVisible
                        var x = currentX
                        var y = currentY
                        var z = currentZoom
                        val nearLine = abs(down.position.y - side * vis) < 40.dp.toPx()
                        var current: CropMode? = null
                        do {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.count { it.pressed }
                            if (pressed >= 2) {
                                current = CropMode.Pinch
                                z = (z * event.calculateZoom()).coerceIn(
                                    CustomForehead.ZOOM_RANGE.start.toFloat(),
                                    CustomForehead.ZOOM_RANGE.endInclusive.toFloat(),
                                )
                                onZoomChange(z)
                            } else if (pressed == 1 && current != CropMode.Pinch) {
                                val pan = event.calculatePan()
                                if (current == null && pan != Offset.Zero) {
                                    current = if (nearLine) CropMode.Mask else CropMode.Pan
                                }
                                when (current) {
                                    CropMode.Mask -> {
                                        vis = (vis + pan.y / side).coerceIn(
                                            CustomForehead.VISIBLE_RANGE.start.toFloat(),
                                            CustomForehead.VISIBLE_RANGE.endInclusive.toFloat(),
                                        )
                                        onVisibleChange(vis)
                                    }
                                    CropMode.Pan -> {
                                        val (w, h) = CustomForehead.coverSize(
                                            source.width.toFloat(), source.height.toFloat(), side, z.toDouble(),
                                        )
                                        // Dragging the photo right reveals its left side, so the window moves left.
                                        if (w - side > 1f) x = (x - pan.x / (w - side)).coerceIn(0f, 1f)
                                        if (h - side > 1f) y = (y - pan.y / (h - side)).coerceIn(0f, 1f)
                                        onOffsetChange(x, y)
                                    }
                                    else -> Unit
                                }
                            }
                            mode = current
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        } while (event.changes.any { it.pressed })
                        if (mode != null) Haptics.tap()
                        mode = null
                    }
                },
        ) {
            if (image == null) {
                Column(
                    Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Filled.Person, null, tint = Palette.Pink.copy(alpha = 0.7f), modifier = Modifier.size(54.dp))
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
                Canvas(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
                ) {
                    val side = size.width
                    val (w, h) = CustomForehead.coverSize(image.width.toFloat(), image.height.toFloat(), side, zoom.toDouble())
                    val left = (side - w) * offsetX
                    val top = (side - h) * offsetY
                    val dstOffset = IntOffset(left.roundToInt(), top.roundToInt())
                    val dstSize = IntSize(w.roundToInt(), h.roundToInt())
                    if (ghost > 0f) {
                        drawImage(image, dstOffset = dstOffset, dstSize = dstSize, alpha = ghost, colorFilter = cardContrast)
                    }
                    // The game look: the photo fading out at the hide line.
                    drawIntoCanvas { canvas -> canvas.saveLayer(Rect(0f, 0f, side, side), Paint()) }
                    drawImage(image, dstOffset = dstOffset, dstSize = dstSize, colorFilter = cardContrast)
                    drawRect(
                        brush = Brush.verticalGradient(
                            0f to Color.Black,
                            (visible - 0.08f).coerceAtLeast(0f) to Color.Black,
                            visible to Color.Transparent,
                        ),
                        blendMode = BlendMode.DstIn,
                    )
                    drawIntoCanvas { canvas -> canvas.restore() }
                }
                Text(
                    "?",
                    style = display(64f),
                    color = Color.White.copy(alpha = 0.08f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp).fillMaxWidth(),
                )
                MaskLine(visible = visible, dragging = mode == CropMode.Mask, modifier = Modifier.fillMaxSize())
            }
        }
        Text(
            text = "WHO IS IT?",
            color = Color.White,
            style = rounded(12f, FontWeight.ExtraBold, 1.5f),
            modifier = Modifier
                .offset(y = 14.dp)
                .graphicsLayer { alpha = pulse }
                .shadow(10.dp, CircleShape, ambientColor = Palette.Purple, spotColor = Palette.Purple)
                .background(Brush.horizontalGradient(listOf(Palette.Purple, Palette.Indigo)), CircleShape)
                .padding(horizontal = 16.dp, vertical = 7.dp),
        )
    }
}

/** −/+ buttons, a slider and a "1.5×" readout for precise zoom. */
@Composable
private fun ZoomControls(zoom: Float, enabled: Boolean, onZoomChange: (Float) -> Unit, modifier: Modifier = Modifier) {
    val min = CustomForehead.ZOOM_RANGE.start.toFloat()
    val max = CustomForehead.ZOOM_RANGE.endInclusive.toFloat()
    fun step(delta: Float) {
        val next = (((zoom + delta) / 0.25f).roundToInt() * 0.25f).coerceIn(min, max)
        if (next != zoom) {
            onZoomChange(next)
            Haptics.tap()
        }
    }
    Column(
        modifier.fillMaxWidth().graphicsLayer { alpha = if (enabled) 1f else 0.35f },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ZoomButton(Icons.Filled.Remove, "Zoom out", enabled) { step(-0.25f) }
            Slider(
                value = zoom,
                onValueChange = onZoomChange,
                valueRange = min..max,
                enabled = enabled,
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Palette.Pink,
                    inactiveTrackColor = Color.White.copy(alpha = 0.15f),
                ),
                modifier = Modifier.weight(1f),
            )
            ZoomButton(Icons.Filled.Add, "Zoom in", enabled) { step(0.25f) }
            Text(
                String.format(java.util.Locale.US, "%.1f×", zoom),
                style = rounded(14f, FontWeight.ExtraBold),
                color = Color.White.copy(alpha = 0.8f),
                textAlign = TextAlign.End,
                modifier = Modifier.width(40.dp),
            )
        }
        Text(
            "Pinch to zoom · drag the photo to frame it · drag the line to hide the face",
            style = rounded(12f, FontWeight.SemiBold),
            color = Color.White.copy(alpha = 0.5f),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun ZoomButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(36.dp)
            .pressable(onClick = { if (enabled) onClick() })
            .background(Color.White.copy(alpha = 0.08f), CircleShape)
            .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(18.dp))
    }
}

/** The white crop line with its round drag handle, positioned `visible` of the way down. */
@Composable
private fun MaskLine(visible: Float, dragging: Boolean, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.TopCenter) {
        val lineY = maxHeight * visible
        Column(
            Modifier
                .fillMaxWidth()
                .offset(y = lineY - 1.dp),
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
