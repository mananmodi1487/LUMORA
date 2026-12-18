package io.github.mananmodi1487.lumora.ui.viewmodel

import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageProxy
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Immutable
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.github.mananmodi1487.lumora.BuildConfig
import io.github.mananmodi1487.lumora.LumoraAppContainer
import io.github.mananmodi1487.lumora.camera.LevelReading
import io.github.mananmodi1487.lumora.camera.LiveExposureTelemetry
import io.github.mananmodi1487.lumora.data.LumoraSettings
import io.github.mananmodi1487.lumora.domain.model.AspectRatioMode
import io.github.mananmodi1487.lumora.domain.model.CameraMode
import io.github.mananmodi1487.lumora.domain.model.CapturePriority
import io.github.mananmodi1487.lumora.domain.model.CapturedPhotoItem
import io.github.mananmodi1487.lumora.domain.model.ColorGradeParams
import io.github.mananmodi1487.lumora.domain.model.ColorProfileType
import io.github.mananmodi1487.lumora.domain.model.DeviceCameraCapabilities
import io.github.mananmodi1487.lumora.domain.model.FlashModeOption
import io.github.mananmodi1487.lumora.domain.model.FocusStatus
import io.github.mananmodi1487.lumora.domain.model.GridOverlayMode
import io.github.mananmodi1487.lumora.domain.model.ImageStats
import io.github.mananmodi1487.lumora.domain.model.LensOption
import io.github.mananmodi1487.lumora.domain.model.LumoraLooks
import io.github.mananmodi1487.lumora.domain.model.PortraitApertureStop
import io.github.mananmodi1487.lumora.domain.model.PortraitEditParams
import io.github.mananmodi1487.lumora.domain.model.PortraitLightingPreset
import io.github.mananmodi1487.lumora.domain.model.ProControlsState
import io.github.mananmodi1487.lumora.domain.model.TimerOption
import io.github.mananmodi1487.lumora.domain.model.VideoControlsState
import io.github.mananmodi1487.lumora.domain.model.ZoomKind
import io.github.mananmodi1487.lumora.processing.PortraitLightingEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Immutable
data class CameraUiState(
    val cameraMode: CameraMode = CameraMode.PHOTO,
    val isFrontCamera: Boolean = false,
    val flashMode: FlashModeOption = FlashModeOption.OFF,
    val timerOption: TimerOption = TimerOption.OFF,
    val countdownRemainingSec: Int = 0,
    val aspectRatio: AspectRatioMode = AspectRatioMode.RATIO_4_3,
    val gridMode: GridOverlayMode = GridOverlayMode.NONE,
    val isSettingsLoaded: Boolean = false,
    val activeGradeParams: ColorGradeParams = LumoraLooks.original(),
    val proControls: ProControlsState = ProControlsState(),
    val videoControls: VideoControlsState = VideoControlsState(),
    val zoomRatio: Float = 1f,
    val zoomKind: ZoomKind = ZoomKind.OPTICAL,
    val lensOptions: List<LensOption> = listOf(LensOption("wide", "1x", 1f)),
    val digitalZoomStops: List<Float> = emptyList(),
    val capabilities: DeviceCameraCapabilities = DeviceCameraCapabilities(),
    val isCapturing: Boolean = false,
    val nightBurstProgressText: String? = null,
    val isProcessingCapture: Boolean = false,
    val showShutterFlashOverlay: Boolean = false,
    val isRenderingLookThumbnails: Boolean = false,
    val exposureSliderValue: Float = 0f,
    val statusToastMessage: String? = null,
    val cameraError: String? = null
)

@Immutable
data class PerformanceDiagnosticsSnapshot(
    val previewFps: Float = 0f,
    val previewResolution: String = "--",
    val cameraBindMs: Long = 0L,
    val analysisBound: Boolean = false,
    val analysisDurationMs: Long = 0L,
    val lastShutterToCaptureMs: Long = 0L,
    val lastProcessingMs: Long = 0L,
    val lastCaptureToSaveMs: Long = 0L,
    val droppedUiFrames: Int = 0,
    val totalUiFrames: Int = 0,
    val heapUsedMb: Long = 0L,
    val heapMaxMb: Long = 0L,
    val systemAvailMb: Long = 0L,
    val engineMode: String = "",
    val lastError: String? = null
)

@Immutable
data class PortraitUiState(
    val params: PortraitEditParams = PortraitEditParams.forPreset(
        PortraitLightingPreset.NATURAL_LIGHT,
        PortraitApertureStop.F2_8
    ),
    val useOemBokehIfAvailable: Boolean = true,
    val liveSubjectDetected: Boolean = false,
    val liveProcessingMs: Long = 0L,
    val droppedFrames: Int = 0,
    val lastSavedPortraitId: String? = null
)

class CameraViewModel(private val container: LumoraAppContainer) : ViewModel() {

    private val _uiState = MutableStateFlow(CameraUiState())
    val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

    val settings: StateFlow<LumoraSettings> = container.settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, LumoraSettings())

    val customProfiles: StateFlow<List<ColorGradeParams>> = container.profileRepository.observeProfiles()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val galleryItems: StateFlow<List<CapturedPhotoItem>> = container.mediaRepository.observeGallery()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // High-frequency flows separated from CameraUiState to prevent full-screen recompositions
    val telemetry: StateFlow<LiveExposureTelemetry> = container.cameraController.telemetry
    val focusStatus: StateFlow<FocusStatus> = container.cameraController.focusStatus
    val levelReading: StateFlow<LevelReading> = container.levelSensor.reading

    private val _liveStatsFlow = MutableStateFlow(ImageStats())
    val liveStatsFlow: StateFlow<ImageStats> = _liveStatsFlow.asStateFlow()

    private val _focusPeakingOverlay = MutableStateFlow<Bitmap?>(null)
    val focusPeakingOverlay: StateFlow<Bitmap?> = _focusPeakingOverlay.asStateFlow()

    private val _lookThumbnails = MutableStateFlow<Map<String, Bitmap>>(emptyMap())
    val lookThumbnails: StateFlow<Map<String, Bitmap>> = _lookThumbnails.asStateFlow()

    private val _diagnosticsFlow = MutableStateFlow(
        PerformanceDiagnosticsSnapshot(engineMode = container.processingEngine.engineName)
    )
    val diagnosticsFlow: StateFlow<PerformanceDiagnosticsSnapshot> = _diagnosticsFlow.asStateFlow()

    private val _portraitState = MutableStateFlow(PortraitUiState())
    val portraitState: StateFlow<PortraitUiState> = _portraitState.asStateFlow()

    private val _livePortraitOverlay = MutableStateFlow<Bitmap?>(null)
    val livePortraitOverlay: StateFlow<Bitmap?> = _livePortraitOverlay.asStateFlow()

    private val portraitOverlayBuffer = PortraitLightingEngine.LiveOverlayBuffer()
    private val portraitFrameBusy = AtomicBoolean(false)
    @Volatile
    private var lastPortraitFrameMs: Long = 0L
    @Volatile
    private var portraitDroppedFrames: Int = 0
    @Volatile
    private var lastRearFlashMode: FlashModeOption = FlashModeOption.OFF

    private var timerJob: Job? = null
    private var processingJob: Job? = null
    private var appliedInitialLook = false

    init {
        refreshHardwareCapabilities()
        container.cameraController.probeExtensions()

        // Keep CameraX Extension capabilities synced into DeviceCameraCapabilities
        viewModelScope.launch {
            container.cameraController.extensions.collect { ext ->
                _uiState.update { state ->
                    if (state.capabilities.extensions == ext) state
                    else state.copy(capabilities = state.capabilities.copy(extensions = ext))
                }
            }
        }

        // Observe REAL CameraX ZoomState continuously so pinch, optical switches, and dial
        // always reflect true hardware zoom instead of an uncoupled UI copy.
        viewModelScope.launch {
            container.cameraController.zoomState.collect { zs ->
                _uiState.update { cur ->
                    val kind = container.capabilityManager.classifyZoom(zs.zoomRatio, cur.lensOptions)
                    if (kotlin.math.abs(cur.zoomRatio - zs.zoomRatio) < 0.005f && cur.zoomKind == kind) cur
                    else cur.copy(zoomRatio = zs.zoomRatio, zoomKind = kind)
                }
            }
        }

        // Restore persisted look & settings strictly from real DataStore emission (never synthetic default)
        viewModelScope.launch {
            container.settingsRepository.settingsFlow.collect { s ->
                _uiState.update { state ->
                    val restoredLook = if (!appliedInitialLook) {
                        appliedInitialLook = true
                        val resolvedIntensity = if (s.selectedLookId == LumoraLooks.ID_ORIGINAL) {
                            0f
                        } else {
                            s.defaultIntensity.takeIf { it > 0.01f } ?: 0.85f
                        }
                        LumoraLooks.byId(s.selectedLookId, resolvedIntensity)
                    } else {
                        state.activeGradeParams
                    }
                    state.copy(
                        gridMode = s.gridOverlay,
                        aspectRatio = s.aspectRatio,
                        isSettingsLoaded = true,
                        activeGradeParams = restoredLook,
                        proControls = state.proControls.copy(
                            showLevelIndicator = s.showLevelIndicator,
                            proHighResolutionEnabled = s.capturePriority == CapturePriority.PRO_HIGH_RES
                        )
                    )
                }
            }
        }

        // Keep UI flashMode strictly synchronized with the actual CameraController flash state
        viewModelScope.launch {
            container.cameraController.flashMode.collect { actual ->
                _uiState.update { cur ->
                    if (cur.flashMode == actual) cur else cur.copy(flashMode = actual)
                }
            }
        }

        // Recompute physical lens buttons + digital zoom stops from true hardware zoom bounds
        viewModelScope.launch {
            combine(
                telemetry.map { it.zoomMin to it.zoomMax }.distinctUntilChanged(),
                _uiState.map { it.isFrontCamera to it.capabilities }.distinctUntilChanged()
            ) { (zMin, zMax), (isFront, caps) ->
                val sensor = caps.forFacing(isFront)
                val resolvedMin = minOf(zMin, sensor?.minZoomRatio ?: zMin).coerceAtLeast(0.4f)
                val resolvedMax = maxOf(zMax, sensor?.maxZoomRatio ?: zMax).coerceAtLeast(1f)
                val lenses = container.capabilityManager.buildLensOptions(sensor, resolvedMin, resolvedMax)
                val digitalStops = container.capabilityManager.buildDigitalZoomStops(
                    maxZoom = resolvedMax,
                    opticalRatios = lenses.map { it.zoomRatio }
                )
                lenses to digitalStops
            }.distinctUntilChanged().collect { (lenses, stops) ->
                _uiState.update { cur ->
                    cur.copy(
                        lensOptions = lenses,
                        digitalZoomStops = stops,
                        zoomKind = container.capabilityManager.classifyZoom(cur.zoomRatio, lenses)
                    )
                }
            }
        }

        if (BuildConfig.DEBUG) {
            viewModelScope.launch(Dispatchers.Default) {
                while (isActive) {
                    delay(1000L)
                    if (settings.value.showDiagnosticsHud) {
                        val rt = Runtime.getRuntime()
                        val heapUsed = (rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L)
                        val heapMax = rt.maxMemory() / (1024L * 1024L)
                        val availMb = container.memoryBudgetManager.availableMemBytes() / (1024L * 1024L)
                        val tel = telemetry.value
                        val prevRes = if (tel.previewWidth > 0) "${tel.previewWidth}×${tel.previewHeight}" else "--"
                        _diagnosticsFlow.update { cur ->
                            cur.copy(
                                previewFps = tel.previewFps,
                                previewResolution = prevRes,
                                cameraBindMs = tel.cameraBindDurationMs,
                                analysisBound = tel.analysisBound,
                                analysisDurationMs = tel.analysisDurationMs,
                                lastShutterToCaptureMs = tel.lastShutterToCaptureMs,
                                heapUsedMb = heapUsed,
                                heapMaxMb = heapMax,
                                systemAvailMb = availMb,
                                engineMode = container.processingEngine.engineName
                            )
                        }
                    }
                }
            }
        }
    }

    fun refreshHardwareCapabilities() {
        viewModelScope.launch(Dispatchers.Default) {
            val caps = container.capabilityManager.detectCapabilities()
            _uiState.update { state ->
                val activeSensor = caps.forFacing(state.isFrontCamera)
                val zMin = activeSensor?.minZoomRatio ?: 1f
                val zMax = activeSensor?.maxZoomRatio ?: 4f
                val lenses = container.capabilityManager.buildLensOptions(activeSensor, zMin, zMax)
                val stops = container.capabilityManager.buildDigitalZoomStops(
                    maxZoom = zMax,
                    opticalRatios = lenses.map { it.zoomRatio }
                )
                state.copy(
                    capabilities = caps,
                    lensOptions = lenses,
                    digitalZoomStops = stops
                )
            }
        }
    }

    fun startSensors() = container.levelSensor.start()
    fun stopSensors() = container.levelSensor.stop()

    fun reportUiFrameMetrics(totalFrames: Int, droppedFrames: Int) {
        if (!BuildConfig.DEBUG) return
        _diagnosticsFlow.update {
            it.copy(totalUiFrames = totalFrames, droppedUiFrames = droppedFrames)
        }
    }

    fun computePreviewMatrix(params: ColorGradeParams = _uiState.value.activeGradeParams): FloatArray =
        container.processingEngine.computePreviewColorMatrix(params, null)

    /**
     * Applies the active Look directly to the live [PreviewView] via hardware GPU RenderEffect (API 31+).
     * Uses COMPATIBLE (TextureView) mode when a non-Original look is active so video frames actually reflect the look.
     */
    fun applyPreviewLookEffect(previewView: PreviewView, params: ColorGradeParams) {
        val isOriginal = params.profileType == ColorProfileType.ORIGINAL || params.intensity <= 0.005f
        val desiredMode = if (isOriginal || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            PreviewView.ImplementationMode.PERFORMANCE
        } else {
            PreviewView.ImplementationMode.COMPATIBLE
        }
        if (previewView.implementationMode != desiredMode) {
            previewView.implementationMode = desiredMode
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (isOriginal) {
                previewView.setRenderEffect(null)
            } else {
                val matrixValues = computePreviewMatrix(params)
                val colorMatrix = ColorMatrix(matrixValues)
                previewView.setRenderEffect(
                    RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(colorMatrix))
                )
            }
        }
    }

    /**
     * Captures one small downsampled snapshot from the real live camera preview and renders
     * cached thumbnails for all 36 built-in looks plus any saved custom looks.
     */
    fun refreshLookThumbnails(previewView: PreviewView, force: Boolean = false) {
        val cached = container.lookThumbnailGenerator.getCachedThumbnails()
        if (!force && cached.isNotEmpty() && _lookThumbnails.value.isNotEmpty()) {
            return
        }
        val snapshot = container.lookThumbnailGenerator.captureSnapshotFromPreview(previewView, maxSidePx = 148)
            ?: return
        val allLooks = LumoraLooks.allBuiltIn(0.85f) + customProfiles.value
        viewModelScope.launch {
            _uiState.update { it.copy(isRenderingLookThumbnails = true) }
            val rendered = container.lookThumbnailGenerator.renderThumbnailsForLooks(snapshot, allLooks)
            _lookThumbnails.value = rendered
            _uiState.update { it.copy(isRenderingLookThumbnails = false) }
        }
    }

    private fun isHistogramWanted(state: CameraUiState, s: LumoraSettings): Boolean =
        (state.cameraMode == CameraMode.PRO && state.proControls.showHistogram) ||
            (state.cameraMode == CameraMode.PHOTO && s.showHistogramInAuto)

    private fun resolveEffectiveCapturePriority(state: CameraUiState, s: LumoraSettings): CapturePriority =
        if (state.cameraMode == CameraMode.PRO && state.proControls.proHighResolutionEnabled) {
            CapturePriority.PRO_HIGH_RES
        } else {
            s.capturePriority
        }

    fun bindCamera(lifecycleOwner: LifecycleOwner, previewView: PreviewView) {
        val state = _uiState.value
        val s = settings.value
        val lensFacing = if (state.isFrontCamera) {
            CameraSelector.LENS_FACING_FRONT
        } else {
            CameraSelector.LENS_FACING_BACK
        }
        val sensor = state.capabilities.forFacing(state.isFrontCamera)
        val wantHistogram = isHistogramWanted(state, s)
        val wantPeaking = state.cameraMode == CameraMode.PRO && state.proControls.focusPeakingEnabled
        val priority = resolveEffectiveCapturePriority(state, s)

        // Do not push a synthetic default look to the live preview before DataStore finishes restoring
        if (state.isSettingsLoaded) {
            applyPreviewLookEffect(previewView, state.activeGradeParams)
        }

        val useBokehExt = state.cameraMode == CameraMode.PORTRAIT &&
            _portraitState.value.useOemBokehIfAvailable &&
            state.capabilities.extensions.bokehSupportedFor(state.isFrontCamera)
        val useNightExt = state.cameraMode == CameraMode.NIGHT &&
            !state.isFrontCamera &&
            state.capabilities.extensions.nightBackSupported

        val wantPortraitAnalysis = state.cameraMode == CameraMode.PORTRAIT && !useBokehExt

        container.cameraController.bindCamera(
            lifecycleOwner = lifecycleOwner,
            previewView = previewView,
            lensFacing = lensFacing,
            cameraMode = state.cameraMode,
            aspectRatio = state.aspectRatio,
            flashMode = state.flashMode,
            proControls = state.proControls,
            videoControls = state.videoControls,
            supportsManualSensor = sensor?.supportsManualSensor == true,
            ramTier = state.capabilities.ramTier,
            capturePriority = priority,
            proJpegQuality = s.exportQuality.jpegQuality,
            enableHistogram = wantHistogram,
            enableFocusPeaking = wantPeaking,
            enablePortraitAnalysis = wantPortraitAnalysis,
            useBokehExtension = useBokehExt,
            useNightExtension = useNightExt,
            onLiveAnalysis = { output ->
                output.stats?.let { _liveStatsFlow.value = it }
                _focusPeakingOverlay.value = output.focusPeakingBitmap
            },
            onPortraitFrame = if (wantPortraitAnalysis) ::processPortraitImageProxy else null,
            onError = { msg ->
                _diagnosticsFlow.update { it.copy(lastError = msg) }
                _uiState.update { it.copy(cameraError = msg) }
            }
        )
    }

    // ── Portrait Studio Controls & Live Preview Segmentation ──────────────

    fun selectPortraitPreset(preset: PortraitLightingPreset) {
        _portraitState.update { st ->
            st.copy(params = st.params.withPresetDefaults(preset))
        }
    }

    fun updatePortraitParams(transform: (PortraitEditParams) -> PortraitEditParams) {
        _portraitState.update { st -> st.copy(params = transform(st.params)) }
    }

    fun resetPortraitParams() {
        _portraitState.update { st ->
            st.copy(params = PortraitEditParams.forPreset(PortraitLightingPreset.NATURAL_LIGHT, PortraitApertureStop.F2_8))
        }
    }

    fun toggleOemBokeh(lifecycleOwner: LifecycleOwner, previewView: PreviewView) {
        _portraitState.update { it.copy(useOemBokehIfAvailable = !it.useOemBokehIfAvailable) }
        bindCamera(lifecycleOwner, previewView)
    }

    fun clearPortraitLiveOverlay() {
        _livePortraitOverlay.value = null
        portraitDroppedFrames = 0
        portraitOverlayBuffer.release()
        _portraitState.update { it.copy(liveSubjectDetected = false, liveProcessingMs = 0L, droppedFrames = 0) }
        container.portraitSegmentationEngine.resetTemporalState()
    }

    /**
     * Real-time Portrait Studio preview analyzer fed by CameraX YUV `ImageAnalysis`
     * (`STRATEGY_KEEP_ONLY_LATEST`). Zero `PreviewView.bitmap` readbacks and zero full-frame
     * CPU blurs on preview — keeps SurfaceView smooth across all device tiers.
     * Always closes [proxy] strictly after ML Kit finishes (or immediately if throttled/busy).
     */
    private fun processPortraitImageProxy(proxy: ImageProxy) {
        val state = _uiState.value
        if (state.cameraMode != CameraMode.PORTRAIT) {
            proxy.close()
            return
        }
        val minIntervalMs = io.github.mananmodi1487.lumora.processing.PortraitSegmentationEngine
            .adaptiveFrameIntervalMs(state.capabilities.ramTier)
        val now = SystemClock.elapsedRealtime()
        if (now - lastPortraitFrameMs < minIntervalMs || !portraitFrameBusy.compareAndSet(false, true)) {
            portraitDroppedFrames++
            proxy.close()
            return
        }
        lastPortraitFrameMs = now
        val paramsSnapshot = _portraitState.value.params
        val isFront = state.isFrontCamera

        container.portraitSegmentationEngine.segmentImageProxy(
            proxy = proxy,
            isFrontCamera = isFront,
            edgeSoftness = paramsSnapshot.edgeSoftness
        ) { mask ->
            try {
                if (mask != null && _uiState.value.cameraMode == CameraMode.PORTRAIT) {
                    val overlay = PortraitLightingEngine.renderLivePreviewOverlay(
                        mask = mask,
                        params = paramsSnapshot,
                        buffer = portraitOverlayBuffer
                    )
                    _livePortraitOverlay.value = overlay
                    _portraitState.update {
                        it.copy(
                            liveSubjectDetected = mask.hasSubject,
                            liveProcessingMs = mask.inferenceMs,
                            droppedFrames = portraitDroppedFrames
                        )
                    }
                }
            } finally {
                portraitFrameBusy.set(false)
            }
        }
    }

    fun triggerPortraitCapture(onSaved: (CapturedPhotoItem) -> Unit = {}) {
        val stateSnapshot = _uiState.value
        if (stateSnapshot.isCapturing || stateSnapshot.isProcessingCapture) return
        val portraitSnapshot = _portraitState.value
        val settingsSnapshot = settings.value
        val telSnapshot = telemetry.value
        val sensor = stateSnapshot.capabilities.forFacing(stateSnapshot.isFrontCamera)
        val oemBokehUsed = portraitSnapshot.useOemBokehIfAvailable &&
            stateSnapshot.capabilities.extensions.bokehSupportedFor(stateSnapshot.isFrontCamera)

        _uiState.update { it.copy(isCapturing = true, showShutterFlashOverlay = true) }
        viewModelScope.launch {
            delay(70L)
            _uiState.update { it.copy(showShutterFlashOverlay = false) }
        }

        container.cameraController.capturePhoto(
            onCaptured = { bytes, rotationDeg, shutterToCapMs ->
                _uiState.update { it.copy(isCapturing = false, isProcessingCapture = true) }
                processingJob = viewModelScope.launch {
                    val procStartMs = SystemClock.elapsedRealtime()
                    runCatching {
                        container.mediaRepository.processAndSavePortraitPhoto(
                            jpegBytes = bytes,
                            rotationDegrees = rotationDeg,
                            mirrorHorizontally = stateSnapshot.isFrontCamera && settingsSnapshot.mirrorFrontCamera,
                            portraitParams = portraitSnapshot.params,
                            usedOemBokeh = oemBokehUsed,
                            exportQuality = settingsSnapshot.exportQuality,
                            thermalBalanced = settingsSnapshot.thermalBalancedProcessing,
                            liveIso = telSnapshot.iso,
                            liveShutterNs = telSnapshot.exposureTimeNs,
                            focalLengthMm = sensor?.supportedFocalLengthsMm?.firstOrNull(),
                            zoomUsed = stateSnapshot.zoomRatio,
                            isDigitalZoom = stateSnapshot.zoomKind == ZoomKind.DIGITAL
                        )
                    }.onSuccess { item ->
                        val procMs = SystemClock.elapsedRealtime() - procStartMs
                        _diagnosticsFlow.update {
                            it.copy(
                                lastShutterToCaptureMs = shutterToCapMs,
                                lastProcessingMs = procMs,
                                lastError = null
                            )
                        }
                        _portraitState.update { it.copy(lastSavedPortraitId = item.id) }
                        _uiState.update { it.copy(isProcessingCapture = false) }
                        showToast("Portrait saved")
                        onSaved(item)
                    }.onFailure { err ->
                        val msg = err.localizedMessage ?: "Portrait save failed"
                        _diagnosticsFlow.update { it.copy(lastError = msg) }
                        _uiState.update { it.copy(isProcessingCapture = false) }
                        showToast(msg)
                    }
                }
            },
            onError = { err ->
                _diagnosticsFlow.update { it.copy(lastError = err) }
                _uiState.update { it.copy(isCapturing = false) }
                showToast(err)
            }
        )
    }

    fun setCameraMode(mode: CameraMode, lifecycleOwner: LifecycleOwner? = null, previewView: PreviewView? = null) {
        if (_uiState.value.videoControls.isRecording || _uiState.value.isCapturing) return
        val leavingPortrait = _uiState.value.cameraMode == CameraMode.PORTRAIT && mode != CameraMode.PORTRAIT
        if (leavingPortrait) {
            clearPortraitLiveOverlay()
        }
        _uiState.update { state ->
            state.copy(
                cameraMode = mode,
                cameraError = null
            )
        }
        if (lifecycleOwner != null && previewView != null) {
            bindCamera(lifecycleOwner, previewView)
        }
    }

    fun toggleFrontBack(lifecycleOwner: LifecycleOwner, previewView: PreviewView) {
        if (_uiState.value.videoControls.isRecording || _uiState.value.isCapturing) return
        val switchingToFront = !_uiState.value.isFrontCamera
        val nextSensor = _uiState.value.capabilities.forFacing(switchingToFront)
        val restoredFlash = if (switchingToFront) {
            if (nextSensor?.supportsFlash == true) _uiState.value.flashMode else FlashModeOption.OFF
        } else {
            lastRearFlashMode
        }
        _uiState.update {
            it.copy(
                isFrontCamera = switchingToFront,
                zoomRatio = 1f,
                zoomKind = ZoomKind.OPTICAL,
                flashMode = restoredFlash,
                cameraError = null
            )
        }
        bindCamera(lifecycleOwner, previewView)
    }

    /**
     * Cycles still-photo flash mode strictly (Off -> Auto -> On) on the active ImageCapture.
     * Synchronizes UI strictly from the controller's explicit [FlashApplyResult] so failed
     * commands never falsely display ON.
     */
    fun cycleFlashMode() {
        val state = _uiState.value
        val sensor = state.capabilities.forFacing(state.isFrontCamera)
        val hasFlash = telemetry.value.hasFlashUnit || (sensor?.supportsFlash == true)
        if (!hasFlash) {
            showToast("No flash unit on this camera")
            return
        }
        val manualExposureActive = sensor?.supportsManualSensor == true && state.proControls.manualExposureEnabled
        val next = when (state.flashMode) {
            FlashModeOption.OFF -> if (manualExposureActive) FlashModeOption.ON else FlashModeOption.AUTO
            FlashModeOption.AUTO -> FlashModeOption.ON
            FlashModeOption.ON -> FlashModeOption.OFF
        }
        val result = container.cameraController.applyFlashMode(
            flashMode = next,
            supportsManualSensor = sensor?.supportsManualSensor == true,
            manualExposureEnabled = state.proControls.manualExposureEnabled
        )
        _uiState.update { it.copy(flashMode = result.appliedMode) }
        if (result.success) {
            if (!state.isFrontCamera) {
                lastRearFlashMode = result.appliedMode
            }
        } else {
            showToast(result.reason ?: "Flash mode unavailable")
        }
    }

    fun cycleTimer() {
        val next = when (_uiState.value.timerOption) {
            TimerOption.OFF -> TimerOption.SEC_3
            TimerOption.SEC_3 -> TimerOption.SEC_10
            TimerOption.SEC_10 -> TimerOption.OFF
        }
        _uiState.update { it.copy(timerOption = next) }
    }

    fun cycleAspectRatio(lifecycleOwner: LifecycleOwner, previewView: PreviewView) {
        if (_uiState.value.videoControls.isRecording) return
        val next = when (_uiState.value.aspectRatio) {
            AspectRatioMode.RATIO_4_3 -> AspectRatioMode.RATIO_16_9
            AspectRatioMode.RATIO_16_9 -> AspectRatioMode.RATIO_1_1
            AspectRatioMode.RATIO_1_1 -> AspectRatioMode.RATIO_4_3
        }
        _uiState.update { it.copy(aspectRatio = next) }
        updateSettings { it.copy(aspectRatio = next) }
        bindCamera(lifecycleOwner, previewView)
    }

    fun cycleGridMode() {
        val next = when (_uiState.value.gridMode) {
            GridOverlayMode.NONE -> GridOverlayMode.THIRDS
            GridOverlayMode.THIRDS -> GridOverlayMode.GOLDEN
            GridOverlayMode.GOLDEN -> GridOverlayMode.SQUARE
            GridOverlayMode.SQUARE -> GridOverlayMode.NONE
        }
        _uiState.update { it.copy(gridMode = next) }
        updateSettings { it.copy(gridOverlay = next) }
    }

    fun setZoomRatio(ratio: Float) {
        val tel = telemetry.value
        val sensor = _uiState.value.capabilities.forFacing(_uiState.value.isFrontCamera)
        val minZ = minOf(tel.zoomMin, sensor?.minZoomRatio ?: tel.zoomMin).coerceAtLeast(0.4f)
        val maxZ = maxOf(tel.zoomMax, sensor?.maxZoomRatio ?: tel.zoomMax).coerceAtLeast(1f)
        val clamped = ratio.coerceIn(minZ, maxZ)
        val kind = container.capabilityManager.classifyZoom(clamped, _uiState.value.lensOptions)
        _uiState.update { cur ->
            if (kotlin.math.abs(cur.zoomRatio - clamped) < 0.005f && cur.zoomKind == kind) cur
            else cur.copy(zoomRatio = clamped, zoomKind = kind)
        }
        container.cameraController.setZoomRatio(clamped)
    }

    fun zoomBy(factor: Float) {
        setZoomRatio(_uiState.value.zoomRatio * factor)
    }

    fun tapToFocus(previewView: PreviewView, x: Float, y: Float) {
        container.cameraController.tapToFocus(
            previewView = previewView,
            x = x,
            y = y,
            lockFocusAndExposure = _uiState.value.proControls.afLocked || _uiState.value.proControls.aeLocked
        )
    }

    fun setQuickExposureOffset(normalizedOffset: Float) {
        val clamped = normalizedOffset.coerceIn(-1f, 1f)
        _uiState.update { it.copy(exposureSliderValue = clamped) }
        container.cameraController.setExposureCompensation(clamped)
    }

    fun setCapturePriority(
        priority: CapturePriority,
        lifecycleOwner: LifecycleOwner? = null,
        previewView: PreviewView? = null
    ) {
        updateSettings { it.copy(capturePriority = priority) }
        _uiState.update {
            it.copy(
                proControls = it.proControls.copy(
                    proHighResolutionEnabled = priority == CapturePriority.PRO_HIGH_RES
                )
            )
        }
        if (lifecycleOwner != null && previewView != null && _uiState.value.cameraMode != CameraMode.VIDEO) {
            bindCamera(lifecycleOwner, previewView)
        }
    }

    fun selectLook(params: ColorGradeParams, persist: Boolean = true) {
        _uiState.update { it.copy(activeGradeParams = params) }
        if (persist && params.isBuiltIn) {
            updateSettings { current ->
                val updatedRecents = if (params.profileType == ColorProfileType.ORIGINAL) {
                    current.recentLookIds
                } else {
                    (listOf(params.profileId) + current.recentLookIds)
                        .distinct()
                        .take(io.github.mananmodi1487.lumora.data.SettingsRepository.MAX_RECENT_LOOKS)
                }
                current.copy(
                    selectedLookId = params.profileId,
                    defaultProfileType = params.profileType,
                    defaultIntensity = if (params.profileType == ColorProfileType.ORIGINAL) current.defaultIntensity else params.intensity,
                    recentLookIds = updatedRecents
                )
            }
        }
    }

    fun selectBuiltInProfile(type: ColorProfileType) {
        val currentIntensity = _uiState.value.activeGradeParams.intensity.coerceAtLeast(0.15f)
        selectLook(ColorGradeParams.presetFor(type, currentIntensity), persist = true)
    }

    fun selectCustomProfile(params: ColorGradeParams) {
        _uiState.update { it.copy(activeGradeParams = params) }
        updateSettings { current ->
            val updatedRecents = (listOf(params.profileId) + current.recentLookIds)
                .distinct()
                .take(io.github.mananmodi1487.lumora.data.SettingsRepository.MAX_RECENT_LOOKS)
            current.copy(recentLookIds = updatedRecents)
        }
    }

    fun toggleFavoriteLook(profileId: String) {
        updateSettings { current ->
            val nextFavs = current.favoriteLookIds.toMutableSet().apply {
                if (!add(profileId)) remove(profileId)
            }
            current.copy(favoriteLookIds = nextFavs)
        }
    }

    fun updateProfileIntensity(intensity: Float) {
        val clamped = intensity.coerceIn(0f, 1f)
        val next = _uiState.value.activeGradeParams.copy(intensity = clamped)
        _uiState.update { it.copy(activeGradeParams = next) }
        if (next.isBuiltIn && next.profileType != ColorProfileType.ORIGINAL) {
            updateSettings { it.copy(defaultIntensity = clamped) }
        }
    }

    fun resetLookToOriginal() {
        selectLook(LumoraLooks.original(), persist = true)
    }

    fun updateProControls(
        lifecycleOwner: LifecycleOwner? = null,
        previewView: PreviewView? = null,
        transform: (ProControlsState) -> ProControlsState
    ) {
        val prev = _uiState.value.proControls
        val next = transform(prev)
        val sensor = _uiState.value.capabilities.forFacing(_uiState.value.isFrontCamera)
        val supportsManual = sensor?.supportsManualSensor == true

        val wantPeaking = _uiState.value.cameraMode == CameraMode.PRO && next.focusPeakingEnabled
        val wantHist = (_uiState.value.cameraMode == CameraMode.PRO && next.showHistogram) ||
            (_uiState.value.cameraMode == CameraMode.PHOTO && settings.value.showHistogramInAuto)
        container.cameraController.computeFocusPeaking = wantPeaking
        container.cameraController.computeHistogram = wantHist
        if (!next.focusPeakingEnabled) _focusPeakingOverlay.value = null

        _uiState.update { it.copy(proControls = next) }
        container.cameraController.applyProControls(next, supportsManual)

        // Manual exposure (CONTROL_AE_MODE_OFF) disables auto-flash metering safely
        val enablingManual = !prev.manualExposureEnabled && next.manualExposureEnabled && supportsManual
        if (enablingManual && _uiState.value.flashMode == FlashModeOption.AUTO) {
            val result = container.cameraController.applyFlashMode(
                flashMode = FlashModeOption.OFF,
                supportsManualSensor = supportsManual,
                manualExposureEnabled = true
            )
            _uiState.update { it.copy(flashMode = result.appliedMode) }
            showToast("Manual exposure enabled — Auto flash turned off")
        }

        val analysisNeedChanged = (prev.focusPeakingEnabled != next.focusPeakingEnabled) ||
            (prev.showHistogram != next.showHistogram)
        val highResChanged = prev.proHighResolutionEnabled != next.proHighResolutionEnabled
        if ((analysisNeedChanged || highResChanged) && lifecycleOwner != null && previewView != null) {
            bindCamera(lifecycleOwner, previewView)
        }
    }

    fun updateVideoControls(
        lifecycleOwner: LifecycleOwner? = null,
        previewView: PreviewView? = null,
        rebindRequired: Boolean = false,
        transform: (VideoControlsState) -> VideoControlsState
    ) {
        val next = transform(_uiState.value.videoControls)
        _uiState.update { it.copy(videoControls = next) }
        if (rebindRequired &&
            _uiState.value.cameraMode == CameraMode.VIDEO &&
            !next.isRecording &&
            lifecycleOwner != null &&
            previewView != null
        ) {
            bindCamera(lifecycleOwner, previewView)
        }
    }

    fun triggerPhotoCapture(onSaved: (CapturedPhotoItem) -> Unit = {}) {
        val state = _uiState.value
        if (state.isCapturing || state.countdownRemainingSec > 0) return

        val timerSecs = state.timerOption.seconds
        if (timerSecs > 0) {
            timerJob?.cancel()
            timerJob = viewModelScope.launch {
                for (sec in timerSecs downTo 1) {
                    _uiState.update { it.copy(countdownRemainingSec = sec) }
                    delay(1000L)
                }
                _uiState.update { it.copy(countdownRemainingSec = 0) }
                executeCapture(onSaved)
            }
        } else {
            executeCapture(onSaved)
        }
    }

    fun cancelCountdown() {
        timerJob?.cancel()
        _uiState.update { it.copy(countdownRemainingSec = 0) }
    }

    fun cancelProcessing() {
        container.cameraController.cancelBurst()
        processingJob?.cancel()
        _uiState.update {
            it.copy(isCapturing = false, isProcessingCapture = false, nightBurstProgressText = null)
        }
        showToast("Cancelled")
    }

    private fun executeCapture(onSaved: (CapturedPhotoItem) -> Unit) {
        val captureStartMs = SystemClock.elapsedRealtime()
        val stateSnapshot = _uiState.value
        val settingsSnapshot = settings.value
        val telSnapshot = telemetry.value
        val sensor = stateSnapshot.capabilities.forFacing(stateSnapshot.isFrontCamera)
        val priority = resolveEffectiveCapturePriority(stateSnapshot, settingsSnapshot)
        val effectiveJpegQuality = when (priority) {
            CapturePriority.EVERYDAY_FAST -> 95
            CapturePriority.PRO_HIGH_RES -> settingsSnapshot.exportQuality.jpegQuality.coerceAtLeast(95)
        }

        // Night mode runs a bounded, cancellable 1x 4-frame burst. Default Photo mode NEVER runs burst.
        if (stateSnapshot.cameraMode == CameraMode.NIGHT) {
            _uiState.update {
                it.copy(isCapturing = true, nightBurstProgressText = "Hold steady 0/4")
            }
            container.cameraController.captureNightBurst(
                frameCount = 4,
                onFrameProgress = { done, total ->
                    _uiState.update {
                        it.copy(
                            showShutterFlashOverlay = done == 1,
                            nightBurstProgressText = "Hold steady $done/$total"
                        )
                    }
                    if (done == 1) {
                        viewModelScope.launch {
                            delay(65L)
                            _uiState.update { it.copy(showShutterFlashOverlay = false) }
                        }
                    }
                },
                onComplete = { frames ->
                    _uiState.update {
                        it.copy(
                            isCapturing = false,
                            isProcessingCapture = true,
                            nightBurstProgressText = "Aligning ${frames.size} frames..."
                        )
                    }
                    processingJob = viewModelScope.launch {
                        val procStartMs = SystemClock.elapsedRealtime()
                        runCatching {
                            container.mediaRepository.processAndSaveNightBurst(
                                frames = frames,
                                mirrorHorizontally = stateSnapshot.isFrontCamera && settingsSnapshot.mirrorFrontCamera,
                                gradeParams = stateSnapshot.activeGradeParams,
                                hdrEnabled = stateSnapshot.proControls.hdrModeEnabled,
                                exportQuality = settingsSnapshot.exportQuality,
                                preserveOriginal = settingsSnapshot.preserveOriginalCopy,
                                liveIso = telSnapshot.iso,
                                liveShutterNs = telSnapshot.exposureTimeNs,
                                focalLengthMm = sensor?.supportedFocalLengthsMm?.firstOrNull(),
                                zoomUsed = stateSnapshot.zoomRatio,
                                isDigitalZoom = stateSnapshot.zoomKind == ZoomKind.DIGITAL,
                                jpegQualityOverride = effectiveJpegQuality
                            )
                        }.onSuccess { item ->
                            val procMs = SystemClock.elapsedRealtime() - procStartMs
                            val totalMs = SystemClock.elapsedRealtime() - captureStartMs
                            _diagnosticsFlow.update {
                                it.copy(lastProcessingMs = procMs, lastCaptureToSaveMs = totalMs, lastError = null)
                            }
                            _uiState.update { it.copy(isProcessingCapture = false, nightBurstProgressText = null) }
                            onSaved(item)
                        }.onFailure { err ->
                            val msg = err.localizedMessage ?: "Night capture failed"
                            _diagnosticsFlow.update { it.copy(lastError = msg) }
                            _uiState.update { it.copy(isProcessingCapture = false, nightBurstProgressText = null) }
                            showToast(msg)
                        }
                    }
                },
                onError = { err ->
                    _diagnosticsFlow.update { it.copy(lastError = err) }
                    _uiState.update { it.copy(isCapturing = false, nightBurstProgressText = null) }
                    showToast(err)
                }
            )
            return
        }

        // Everyday fast single-frame capture (or explicit Pro High Resolution single-frame)
        _uiState.update { it.copy(isCapturing = true, showShutterFlashOverlay = true) }
        viewModelScope.launch {
            delay(70L)
            _uiState.update { it.copy(showShutterFlashOverlay = false) }
        }

        container.cameraController.capturePhoto(
            onCaptured = { bytes, rotationDeg, shutterToCapMs ->
                _uiState.update { it.copy(isCapturing = false, isProcessingCapture = true) }
                processingJob = viewModelScope.launch {
                    val procStartMs = SystemClock.elapsedRealtime()
                    runCatching {
                        container.mediaRepository.processAndSaveCapturedPhoto(
                            jpegBytes = bytes,
                            rotationDegrees = rotationDeg,
                            mirrorHorizontally = stateSnapshot.isFrontCamera && settingsSnapshot.mirrorFrontCamera,
                            gradeParams = stateSnapshot.activeGradeParams,
                            cameraMode = stateSnapshot.cameraMode,
                            hdrEnabled = stateSnapshot.proControls.hdrModeEnabled,
                            exportQuality = settingsSnapshot.exportQuality,
                            preserveOriginal = settingsSnapshot.preserveOriginalCopy,
                            thermalBalanced = settingsSnapshot.thermalBalancedProcessing,
                            liveIso = telSnapshot.iso,
                            liveShutterNs = telSnapshot.exposureTimeNs,
                            focalLengthMm = sensor?.supportedFocalLengthsMm?.firstOrNull(),
                            zoomUsed = stateSnapshot.zoomRatio,
                            isDigitalZoom = stateSnapshot.zoomKind == ZoomKind.DIGITAL,
                            jpegQualityOverride = effectiveJpegQuality
                        )
                    }.onSuccess { item ->
                        val procMs = SystemClock.elapsedRealtime() - procStartMs
                        val totalMs = SystemClock.elapsedRealtime() - captureStartMs
                        _diagnosticsFlow.update {
                            it.copy(
                                lastShutterToCaptureMs = shutterToCapMs,
                                lastProcessingMs = procMs,
                                lastCaptureToSaveMs = totalMs,
                                lastError = null
                            )
                        }
                        _uiState.update { it.copy(isProcessingCapture = false) }
                        onSaved(item)
                    }.onFailure { err ->
                        val msg = err.localizedMessage ?: "Failed to save photo"
                        _diagnosticsFlow.update { it.copy(lastError = msg) }
                        _uiState.update { it.copy(isProcessingCapture = false) }
                        showToast(msg)
                    }
                }
            },
            onError = { err ->
                _diagnosticsFlow.update { it.copy(lastError = err) }
                _uiState.update { it.copy(isCapturing = false) }
                showToast(err)
            }
        )
    }

    fun toggleVideoRecording(hasAudioPermission: Boolean) {
        val current = _uiState.value.videoControls
        if (current.isRecording) {
            container.cameraController.stopVideoRecording()
            _uiState.update {
                it.copy(videoControls = it.videoControls.copy(isRecording = false, recordingDurationSec = 0L))
            }
        } else {
            val useAudio = current.includeAudio && hasAudioPermission
            container.cameraController.startVideoRecording(
                includeAudio = useAudio,
                onStart = {
                    _uiState.update {
                        it.copy(videoControls = it.videoControls.copy(isRecording = true, recordingDurationSec = 0L))
                    }
                },
                onStatusDurationMs = { ms ->
                    _uiState.update {
                        it.copy(videoControls = it.videoControls.copy(recordingDurationSec = ms / 1000L))
                    }
                },
                onFinalized = { uri, durationMs ->
                    _uiState.update {
                        it.copy(videoControls = it.videoControls.copy(isRecording = false, recordingDurationSec = 0L))
                    }
                    viewModelScope.launch {
                        container.mediaRepository.saveRecordedVideoEntry(
                            videoUri = uri,
                            durationMs = durationMs,
                            qualityLabel = current.quality.label
                        )
                        showToast("Video saved")
                    }
                },
                onError = { msg ->
                    _diagnosticsFlow.update { it.copy(lastError = msg) }
                    _uiState.update {
                        it.copy(videoControls = it.videoControls.copy(isRecording = false, recordingDurationSec = 0L))
                    }
                    showToast(msg)
                }
            )
        }
    }

    fun saveCurrentLookAsCustomProfile(name: String) {
        val trimmed = name.trim().ifEmpty { "Custom Look" }
        val base = _uiState.value.activeGradeParams
        val custom = base.copy(
            profileId = "custom_${System.currentTimeMillis()}",
            name = trimmed,
            profileType = ColorProfileType.CUSTOM,
            isBuiltIn = false,
            updatedAtMs = System.currentTimeMillis()
        )
        viewModelScope.launch {
            container.profileRepository.saveProfile(custom)
            selectCustomProfile(custom)
            showToast("Saved \"$trimmed\"")
        }
    }

    fun importExternalPhoto(uri: Uri, onImported: (CapturedPhotoItem) -> Unit) {
        viewModelScope.launch {
            runCatching { container.mediaRepository.importExternalPhoto(uri) }
                .onSuccess { onImported(it) }
                .onFailure { showToast("Could not import photo") }
        }
    }

    fun deletePhoto(item: CapturedPhotoItem, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            container.mediaRepository.deletePhotoItem(item)
            onDeleted()
        }
    }

    fun saveOrDuplicateProfile(profile: ColorGradeParams) {
        viewModelScope.launch {
            container.profileRepository.saveProfile(profile)
            showToast("Look saved")
        }
    }

    fun deleteCustomProfile(profileId: String) {
        viewModelScope.launch {
            container.profileRepository.deleteProfile(profileId)
            if (_uiState.value.activeGradeParams.profileId == profileId) {
                selectLook(LumoraLooks.original(), persist = true)
            }
            showToast("Look deleted")
        }
    }

    fun updateSettings(transform: (LumoraSettings) -> LumoraSettings) {
        viewModelScope.launch {
            container.settingsRepository.update(transform)
        }
    }

    fun showToast(message: String) {
        _uiState.update { it.copy(statusToastMessage = message) }
        viewModelScope.launch {
            delay(2400L)
            _uiState.update { current ->
                if (current.statusToastMessage == message) current.copy(statusToastMessage = null)
                else current
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
        processingJob?.cancel()
        stopSensors()
        container.lookThumbnailGenerator.clear()
        portraitOverlayBuffer.release()
        container.portraitSegmentationEngine.close()
        container.cameraController.shutdown()
    }

    class Factory(private val container: LumoraAppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CameraViewModel(container) as T
        }
    }
}
