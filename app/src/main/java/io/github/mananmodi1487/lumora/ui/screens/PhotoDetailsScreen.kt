package io.github.mananmodi1487.lumora.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import io.github.mananmodi1487.lumora.LumoraAppContainer
import io.github.mananmodi1487.lumora.R
import io.github.mananmodi1487.lumora.domain.model.CapturedPhotoItem
import io.github.mananmodi1487.lumora.domain.model.ColorGradeParams
import io.github.mananmodi1487.lumora.domain.model.LumoraLooks
import io.github.mananmodi1487.lumora.domain.model.PortraitEditParams
import io.github.mananmodi1487.lumora.processing.BitmapProcessingHelper
import io.github.mananmodi1487.lumora.ui.components.GlassChipButton
import io.github.mananmodi1487.lumora.ui.components.GlassIconButton
import io.github.mananmodi1487.lumora.ui.components.GlassPanel
import io.github.mananmodi1487.lumora.ui.components.LabeledMetricRow
import io.github.mananmodi1487.lumora.ui.theme.LumoraAmber
import io.github.mananmodi1487.lumora.ui.theme.LumoraAmberBright
import io.github.mananmodi1487.lumora.ui.theme.ObsidianBlack
import io.github.mananmodi1487.lumora.ui.theme.OpticalCyan
import io.github.mananmodi1487.lumora.ui.theme.OpticalMuted
import io.github.mananmodi1487.lumora.ui.theme.OpticalSilver
import io.github.mananmodi1487.lumora.ui.theme.PearlWhite
import io.github.mananmodi1487.lumora.ui.theme.RecordCrimson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PhotoDetailsScreen(
    photoId: String,
    container: LumoraAppContainer,
    onBack: () -> Unit,
    onEditPhoto: (String) -> Unit,
    onEditPortrait: (String) -> Unit = onEditPhoto,
    onDeletePhoto: (CapturedPhotoItem) -> Unit
) {
    val context = LocalContext.current
    var item by remember { mutableStateOf<CapturedPhotoItem?>(null) }
    var originalBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var comparisonBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var selectedCompareLook by remember { mutableStateOf<ColorGradeParams?>(null) }
    var showOriginalHold by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var isRenderingCompare by remember { mutableStateOf(false) }

    LaunchedEffect(photoId) {
        val loaded = container.mediaRepository.getPhotoItem(photoId)
        item = loaded
        if (loaded != null && !loaded.isVideo) {
            originalBitmap = container.mediaRepository.loadPreviewBitmap(
                originalBackupPath = loaded.originalBackupPath,
                mediaStoreUri = Uri.parse(loaded.mediaStoreUri),
                maxDimension = 1200
            )
        }
    }

    LaunchedEffect(selectedCompareLook, originalBitmap) {
        val compare = selectedCompareLook
        val orig = originalBitmap
        if (compare != null && orig != null) {
            isRenderingCompare = true
            comparisonBitmap = withContext(Dispatchers.Default) {
                BitmapProcessingHelper.processBitmap(orig, compare, container.processingEngine)
            }
            isRenderingCompare = false
        } else {
            comparisonBitmap = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top App Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.cd_back),
                onClick = onBack,
                modifier = Modifier.testTag("details_back_btn")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item?.let { current ->
                    if (!current.isVideo) {
                        GlassIconButton(
                            icon = Icons.Rounded.Compare,
                            contentDescription = "Compare with original",
                            active = showOriginalHold,
                            onClick = { showOriginalHold = !showOriginalHold }
                        )
                        GlassIconButton(
                            icon = Icons.Rounded.Edit,
                            contentDescription = "Open in Photo Editor",
                            active = true,
                            onClick = { onEditPhoto(current.id) },
                            modifier = Modifier.testTag("details_edit_btn")
                        )
                    }
                    GlassIconButton(
                        icon = Icons.Rounded.Share,
                        contentDescription = "Share media",
                        onClick = {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = if (current.isVideo) "video/mp4" else "image/jpeg"
                                putExtra(Intent.EXTRA_STREAM, Uri.parse(current.mediaStoreUri))
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share via"))
                        }
                    )
                    GlassIconButton(
                        icon = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete media",
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.testTag("details_delete_btn")
                    )
                }
            }
        }

        // Photo Canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            showOriginalHold = true
                            tryAwaitRelease()
                            showOriginalHold = false
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            val current = item
            if (current == null) {
                CircularProgressIndicator(color = LumoraAmberBright)
            } else if (showOriginalHold && originalBitmap != null) {
                Image(
                    bitmap = originalBitmap!!.asImageBitmap(),
                    contentDescription = "Original sensor photo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else if (comparisonBitmap != null) {
                Image(
                    bitmap = comparisonBitmap!!.asImageBitmap(),
                    contentDescription = "Compared profile preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                AsyncImage(
                    model = Uri.parse(current.mediaStoreUri),
                    contentDescription = current.displayName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (isRenderingCompare) {
                CircularProgressIndicator(
                    color = LumoraAmberBright,
                    modifier = Modifier.size(32.dp)
                )
            }

            // Active state badge
            val badgeLabel = when {
                showOriginalHold -> "ORIGINAL PRESERVED"
                selectedCompareLook != null -> "PREVIEW: ${selectedCompareLook!!.name.uppercase()}"
                else -> item?.profileName?.uppercase() ?: ""
            }
            if (badgeLabel.isNotEmpty()) {
                GlassPanel(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp),
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (showOriginalHold) OpticalCyan else LumoraAmberBright,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }
        }

        // Compare Profiles Strip + EXIF Details Sheet
        item?.let { current ->
            if (!current.isVideo && originalBitmap != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "COMPARE ON ORIGINAL (HOLD PHOTO FOR ORIGINAL)",
                        style = MaterialTheme.typography.labelSmall,
                        color = OpticalMuted
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GlassChipButton(
                            label = "Saved Result",
                            selected = selectedCompareLook == null,
                            onClick = { selectedCompareLook = null }
                        )
                        LumoraLooks.allBuiltIn(0.85f).forEach { look ->
                            GlassChipButton(
                                label = look.name,
                                selected = selectedCompareLook?.profileId == look.profileId,
                                onClick = { selectedCompareLook = look }
                            )
                        }
                    }
                }
            }

            // Show dedicated Edit in Portrait Studio button for portraits (or any photo user wants to relight)
            if (!current.isVideo &&
                (PortraitEditParams.isPortraitRecipe(current.editRecipeJson) || current.modeUsed.equals("Portrait", ignoreCase = true))
            ) {
                Button(
                    onClick = { onEditPortrait(current.id) },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PearlWhite,
                        contentColor = ObsidianBlack
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                        .height(48.dp)
                        .testTag("details_edit_portrait_studio_btn")
                ) {
                    Text(
                        text = "Edit in Portrait Studio",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            GlassPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                strong = true
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = current.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = OpticalSilver
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    val dateStr = SimpleDateFormat("MMM d, yyyy · HH:mm:ss", Locale.getDefault())
                        .format(Date(current.timestampMs))
                    LabeledMetricRow("Captured", dateStr)
                    LabeledMetricRow("Mode / Profile", "${current.modeUsed} · ${current.profileName}")
                    if (!current.superResMethod.isNullOrBlank()) {
                        LabeledMetricRow("Detail Engine", current.superResMethod)
                    }
                    if (!current.isVideo && current.width > 0) {
                        LabeledMetricRow("Resolution", "${current.width} × ${current.height}")
                    }
                    val zoomType = if (current.isDigitalZoom) "Digital" else "Optical"
                    val zoomStr = String.format("%.1fx (%s)", current.zoomUsed, zoomType)
                    val isoStr = current.iso?.let { "ISO $it" } ?: "—"
                    val shutterStr = current.shutterSpeedNs?.let { ns ->
                        val s = ns / 1_000_000_000.0
                        if (s >= 0.5) String.format("%.1fs", s) else "1/${(1.0 / s).toInt().coerceAtLeast(1)}s"
                    } ?: "—"
                    val focalStr = current.focalLengthMm?.let { String.format("%.1f mm", it) } ?: "—"
                    LabeledMetricRow("Optics & Zoom", "$zoomStr · $focalStr · $isoStr · $shutterStr")
                    LabeledMetricRow(
                        "Original Backup",
                        if (current.originalBackupPath != null) "Preserved locally" else "Not stored"
                    )
                }
            }
        }
    }

    if (showDeleteConfirm && item != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Item?") },
            text = { Text("This permanently deletes the photo from MediaStore and removes any preserved original backup.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeletePhoto(item!!)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RecordCrimson, contentColor = OpticalSilver)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}
