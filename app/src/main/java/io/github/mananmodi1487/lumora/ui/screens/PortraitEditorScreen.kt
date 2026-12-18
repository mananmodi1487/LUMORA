package io.github.mananmodi1487.lumora.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.mananmodi1487.lumora.LumoraAppContainer
import io.github.mananmodi1487.lumora.R
import io.github.mananmodi1487.lumora.domain.model.CapturedPhotoItem
import io.github.mananmodi1487.lumora.domain.model.ExportQuality
import io.github.mananmodi1487.lumora.domain.model.PortraitApertureStop
import io.github.mananmodi1487.lumora.domain.model.PortraitCropRatio
import io.github.mananmodi1487.lumora.domain.model.PortraitEditParams
import io.github.mananmodi1487.lumora.domain.model.PortraitLightingPreset
import io.github.mananmodi1487.lumora.domain.model.PortraitStudioTool
import io.github.mananmodi1487.lumora.processing.PortraitLightingEngine
import io.github.mananmodi1487.lumora.processing.SubjectMask
import io.github.mananmodi1487.lumora.ui.components.ApertureRulerControl
import io.github.mananmodi1487.lumora.ui.components.GlassChipButton
import io.github.mananmodi1487.lumora.ui.components.GlassIconButton
import io.github.mananmodi1487.lumora.ui.components.GlassPanel
import io.github.mananmodi1487.lumora.ui.components.PortraitLightingCarousel
import io.github.mananmodi1487.lumora.ui.components.PrecisionSlider
import io.github.mananmodi1487.lumora.ui.theme.GlassBorder
import io.github.mananmodi1487.lumora.ui.theme.GlassSurfaceStrong
import io.github.mananmodi1487.lumora.ui.theme.ObsidianBlack
import io.github.mananmodi1487.lumora.ui.theme.PearlWhite
import io.github.mananmodi1487.lumora.ui.theme.TitaniumGrey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Post-Capture Portrait Studio Editor:
 * - Preserves the unmodified original JPEG locally and loads saved PortraitEditParams JSON.
 * - Computes a refined SINGLE_IMAGE_MODE offline ML Kit selfie mask once per image load (cached).
 * - Full 16-preset lighting carousel, rotary aperture control, lighting/colour sliders, crop,
 *   Reset, Cancel, Before/After hold, and non-destructive Done export.
 */
@Composable
fun PortraitEditorScreen(
    photoId: String,
    container: LumoraAppContainer,
    exportQuality: ExportQuality,
    onBack: () -> Unit,
    onExported: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var item by remember { mutableStateOf<CapturedPhotoItem?>(null) }
    var originalPreview by remember { mutableStateOf<Bitmap?>(null) }
    var cachedMask by remember { mutableStateOf<SubjectMask?>(null) }
    var renderedPreview by remember { mutableStateOf<Bitmap?>(null) }
    var params by remember { mutableStateOf(PortraitEditParams()) }
    var activeTool by remember { mutableStateOf(PortraitStudioTool.LIGHTING) }
    var showOriginalHold by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(true) }
    var isRendering by remember { mutableStateOf(false) }
    var isExporting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Load original JPEG + saved recipe + compute cached SINGLE_IMAGE_MODE segmentation mask once
    LaunchedEffect(photoId) {
        isLoading = true
        errorMessage = null
        val loaded = container.mediaRepository.getPhotoItem(photoId)
        item = loaded
        if (loaded == null) {
            errorMessage = "Portrait item not found."
            isLoading = false
            return@LaunchedEffect
        }
        val restored = PortraitEditParams.fromJson(loaded.editRecipeJson)
            ?: PortraitEditParams.forPreset(PortraitLightingPreset.NATURAL_LIGHT, PortraitApertureStop.F2_8)
        params = restored

        val bmp = container.mediaRepository.loadPreviewBitmap(
            originalBackupPath = loaded.originalBackupPath,
            mediaStoreUri = Uri.parse(loaded.mediaStoreUri),
            maxDimension = 1080
        )
        originalPreview = bmp
        if (bmp != null) {
            cachedMask = withContext(Dispatchers.Default) {
                container.portraitSegmentationEngine.segmentStillImage(bmp)
            }
        }
        isLoading = false
    }

    // Re-render preview whenever params change (never re-runs segmentation!)
    LaunchedEffect(originalPreview, cachedMask, params) {
        val orig = originalPreview ?: return@LaunchedEffect
        isRendering = true
        val out = withContext(Dispatchers.Default) {
            PortraitLightingEngine.renderPortrait(
                source = orig,
                mask = cachedMask,
                params = params,
                applyCrop = true
            )
        }
        renderedPreview = out
        isRendering = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Bar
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
                modifier = Modifier.testTag("portrait_editor_back_btn")
            )

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "PORTRAIT STUDIO",
                    style = MaterialTheme.typography.labelMedium.copy(
                        letterSpacing = 1.4.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = PearlWhite
                )
                Text(
                    text = if (cachedMask?.hasSubject == true) "SUBJECT MASK READY" else "LIGHTING ONLY",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.8.sp),
                    color = TitaniumGrey
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassIconButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "Reset portrait edits",
                    onClick = {
                        params = PortraitEditParams.forPreset(
                            PortraitLightingPreset.NATURAL_LIGHT,
                            PortraitApertureStop.F2_8
                        )
                    },
                    modifier = Modifier.testTag("portrait_editor_reset_btn")
                )
                Button(
                    onClick = {
                        val currentItem = item ?: return@Button
                        if (isExporting) return@Button
                        isExporting = true
                        scope.launch {
                            runCatching {
                                val fullOrig = container.mediaRepository.loadPreviewBitmap(
                                    originalBackupPath = currentItem.originalBackupPath,
                                    mediaStoreUri = Uri.parse(currentItem.mediaStoreUri),
                                    maxDimension = 4096
                                ) ?: throw IllegalStateException("Original portrait could not be loaded.")
                                val fullMask = container.portraitSegmentationEngine.segmentStillImage(fullOrig)
                                val saved = container.mediaRepository.exportEditedPortrait(
                                    sourceItem = currentItem,
                                    originalBitmap = fullOrig,
                                    mask = fullMask,
                                    params = params,
                                    exportQuality = exportQuality
                                )
                                if (!fullOrig.isRecycled) fullOrig.recycle()
                                saved
                            }.onSuccess { saved ->
                                isExporting = false
                                onExported(saved.id)
                            }.onFailure { err ->
                                isExporting = false
                                errorMessage = err.localizedMessage ?: "Export failed."
                            }
                        }
                    },
                    enabled = !isLoading && !isExporting && originalPreview != null,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PearlWhite,
                        contentColor = ObsidianBlack
                    ),
                    modifier = Modifier
                        .height(40.dp)
                        .testTag("portrait_editor_done_btn")
                ) {
                    Text(
                        text = if (isExporting) "Saving…" else "Done",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }
        }

        // Main Portrait Canvas with Hold-to-Compare Before/After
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
            when {
                isLoading -> {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = PearlWhite)
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Loading original portrait & subject mask…",
                            style = MaterialTheme.typography.bodySmall,
                            color = TitaniumGrey
                        )
                    }
                }
                errorMessage != null -> {
                    Text(
                        text = errorMessage ?: "Unable to open portrait.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PearlWhite
                    )
                }
                showOriginalHold && originalPreview != null -> {
                    Image(
                        bitmap = originalPreview!!.asImageBitmap(),
                        contentDescription = "Original unmodified portrait",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                renderedPreview != null -> {
                    Image(
                        bitmap = renderedPreview!!.asImageBitmap(),
                        contentDescription = "Edited portrait preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            if (isRendering && !isLoading) {
                CircularProgressIndicator(
                    color = PearlWhite,
                    strokeWidth = 2.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 12.dp)
                        .size(22.dp)
                )
            }

            if (!isLoading && originalPreview != null) {
                GlassPanel(
                    shape = RoundedCornerShape(50),
                    strong = true,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp)
                        .semantics { contentDescription = "Hold photo to compare with original" }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Compare,
                            contentDescription = null,
                            tint = PearlWhite,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (showOriginalHold) "ORIGINAL PRESERVED" else "HOLD FOR ORIGINAL",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = PearlWhite
                        )
                    }
                }
            }
        }

        // Translucent Floating Liquid Glass Controls Panel
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(GlassSurfaceStrong)
                .border(width = 0.5.dp, color = Color.White.copy(alpha = 0.14f), shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .padding(top = 12.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            when (activeTool) {
                PortraitStudioTool.LIGHTING -> {
                    PortraitLightingCarousel(
                        selectedPreset = params.preset,
                        onSelectPreset = { p -> params = params.withPresetDefaults(p) },
                        showDescription = true
                    )
                }

                PortraitStudioTool.DEPTH -> {
                    ApertureRulerControl(
                        selectedStop = params.apertureStop,
                        onSelectStop = { stop -> params = params.copy(apertureStop = stop) },
                        isHardwareAdjustable = false
                    )
                    PrecisionSlider(
                        label = "Background Blur Intensity",
                        valueText = "${(params.blurIntensity * 100).toInt()}%",
                        value = params.blurIntensity,
                        onValueChange = { v -> params = params.copy(blurIntensity = v) },
                        valueRange = 0f..1f,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }

                PortraitStudioTool.COLOUR -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(172.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        PrecisionSlider(
                            label = "Effect Intensity",
                            valueText = "${(params.effectIntensity * 100).toInt()}%",
                            value = params.effectIntensity,
                            onValueChange = { v -> params = params.copy(effectIntensity = v) },
                            valueRange = 0f..1f
                        )
                        PrecisionSlider(
                            label = "Subject Brightness",
                            valueText = String.format("%+.0f", params.subjectBrightness * 100),
                            value = params.subjectBrightness,
                            onValueChange = { v -> params = params.copy(subjectBrightness = v) },
                            valueRange = -0.5f..0.5f
                        )
                        PrecisionSlider(
                            label = "Background Exposure",
                            valueText = String.format("%+.0f", params.backgroundExposure * 100),
                            value = params.backgroundExposure,
                            onValueChange = { v -> params = params.copy(backgroundExposure = v) },
                            valueRange = -1f..1f
                        )
                        PrecisionSlider(
                            label = "Colour Temperature",
                            valueText = String.format("%+.0f", params.temperature * 100),
                            value = params.temperature,
                            onValueChange = { v -> params = params.copy(temperature = v) },
                            valueRange = -1f..1f
                        )
                        PrecisionSlider(
                            label = "Highlight Balance",
                            valueText = String.format("%+.0f", params.highlightBalance * 100),
                            value = params.highlightBalance,
                            onValueChange = { v -> params = params.copy(highlightBalance = v) },
                            valueRange = -0.5f..0.5f
                        )
                        PrecisionSlider(
                            label = "Shadow Balance",
                            valueText = String.format("%+.0f", params.shadowBalance * 100),
                            value = params.shadowBalance,
                            onValueChange = { v -> params = params.copy(shadowBalance = v) },
                            valueRange = -0.5f..0.5f
                        )
                        PrecisionSlider(
                            label = "Edge Softness",
                            valueText = "${(params.edgeSoftness * 100).toInt()}%",
                            value = params.edgeSoftness,
                            onValueChange = { v -> params = params.copy(edgeSoftness = v) },
                            valueRange = 0f..1f
                        )
                    }
                }

                PortraitStudioTool.CROP -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PortraitCropRatio.entries.forEach { ratio ->
                            GlassChipButton(
                                label = ratio.label,
                                selected = params.cropRatio == ratio,
                                onClick = { params = params.copy(cropRatio = ratio) },
                                modifier = Modifier.testTag("portrait_editor_crop_${ratio.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            // Bottom Editing Toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(50))
                        .clickable(role = Role.Button, onClick = onBack)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Cancel", style = MaterialTheme.typography.labelSmall, color = TitaniumGrey)
                }

                PortraitStudioTool.entries.forEach { tool ->
                    val selected = activeTool == tool
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) Color.White.copy(alpha = 0.14f) else Color.Transparent)
                            .clickable(role = Role.Tab) { activeTool = tool }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("portrait_editor_tool_${tool.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tool.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = if (selected) PearlWhite else TitaniumGrey
                        )
                    }
                }
            }
        }
    }
}
