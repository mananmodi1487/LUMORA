package io.github.mananmodi1487.lumora.ui.viewmodel

import android.net.Uri
import android.os.SystemClock
import androidx.camera.core.CameraSelector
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
import io.github.mananmodi1487.lumora.domain.model.MoonModeState
import io.github.mananmodi1487.lumora.domain.model.ProControlsState
import io.github.mananmodi1487.lumora.domain.model.SuperResConfig
import io.github.mananmodi1487.lumora.domain.model.SuperResScale
import io.github.mananmodi1487.lumora.domain.model.TimerOption
import io.github.mananmodi1487.lumora.domain.model.VideoControlsState
import io.github.mananmodi1487.lumora.domain.model.ZoomKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
    val cameraMode: CameraMode = CameraMode.AUTO,
    val isFrontCamera: Boolean = false,
    val flashMode: FlashModeOption = FlashModeOption.OFF,
    val timerOption: TimerOption = TimerOption.OFF,
    val countdownRemainingSec: Int = 0,
    val aspectRatio: AspectRatioMode = AspectRatioMode.RATIO_4_3,
    val gridMode: GridOverlayMode = GridOverlayMode.THIRDS,
    val activeGradeParams: ColorGradeParams = ColorGradeParams.presetFor(ColorProfileType.ADAPTIVE_NATURAL),
    val proControls: ProControlsState = ProControlsState(),
    val videoControls: VideoControlsState = VideoControlsState(),
    val superResConfig: SuperResConfig = SuperResConfig(),
    val zoomRatio: Float = 1f,
    val zoomKind: ZoomKind = ZoomKind.OPTICAL,
    val lensOptions: List<LensOption> = listOf(LensOption("wide", "1x", 1f)),
    val capabilities: DeviceCameraCapabilities = DeviceCameraCapabilities(),
    val isCapturing: Boolean = false,
    val burstProgressText: String? = null,
    val isProcessingCapture: Boolean = false,
    val showProfileDrawer: Boolean = false,
    val showProDrawer: Boolean = false,
    val showSuperResDrawer: Boolean = false,
    val showAdvancedColorSheet: Boolean = false,
    val showShutterFlashOverlay: Boolean = false,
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
    val lastCaptureToSaveMs: Long = 0L,
    val lastSuperResMs: Long = 0L,
    val droppedUiFrames: Int = 0,
    val totalUiFrames: Int = 0,
    val heapUsedMb: Long = 0L,
    val heapMaxMb: Long = 0L,
    val systemAvailMb: Long = 0L,
    val engineMode: String = ""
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

    // High-frequency telemetry & analysis flows intentionally separated from CameraUiState
    // so sensors / histogram / exposure / focus ticks never trigger full-screen Compose recomposition.
    val telemetry: StateFlow<LiveExposureTelemetry> = container.cameraController.telemetry
    val focusStatus: StateFlow<FocusStatus> = container.cameraController.focusStatus
    val levelReading: StateFlow<LevelReading> = container.levelSensor.reading

    private val _liveStatsFlow = MutableStateFlow(ImageStats())
    val liveStatsFlow: StateFlow<ImageStats> = _liveStatsFlow.asStateFlow()

    private val _moonDetectionState = MutableStateFlow(MoonModeState())
    val moonDetectionState: StateFlow<MoonModeState> = _moonDetectionState.asStateFlow()

    private val _focusPeakingOverlay = MutableStateFlow<android.graphics.Bitmap?>(null)
    val focusPeakingOverlay: StateFlow<android.graphics.Bitmap?> = _focusPeakingOverlay.asStateFlow()

    private val _diagnosticsFlow = MutableStateFlow(
        PerformanceDiagnosticsSnapshot(engineMode = container.processingEngine.engineName)
    )
    val diagnosticsFlow: StateFlow<PerformanceDiagnosticsSnapshot> = _diagnosticsFlow.asStateFlow()

    private var timerJob: Job? = null
    private var processingJob: Job? = null
    private var lastBoundHistogramFlag = false
    private var lastBoundPeakingFlag = false

    init {
        refreshHardwareCapabilities()
        refreshOnnxModelStatus()

        viewModelScope.launch {
            settings.collect { s ->
                _uiState.update { state ->
                    val updatedProfile = if (state.activeGradeParams.isBuiltIn &&
                        state.activeGradeParams.profileType != s.defaultProfileType
                    ) {
                        ColorGradeParams.presetFor(s.defaultProfileType, s.defaultIntensity)
                    } else {
                        state.activeGradeParams
                    }
                    state.copy(
                        gridMode = s.gridOverlay,
                        aspectRatio = s.aspectRatio,
                        activeGradeParams = updatedProfile,
                        proControls = state.proControls.copy(showLevelIndicator = s.showLevelIndicator)
                    )
                }
            }
        }

        // Only recompute lens buttons when zoom bounds, facing, or capabilities actually change
        viewModelScope.launch {
            combine(
                telemetry.map { it.zoomMin to it.zoomMax }.distinctUntilChanged(),
                _uiState.map { it.isFrontCamera to it.capabilities }.distinctUntilChanged()
            ) { (zMin, zMax), (isFront, caps) ->
                val sensor = caps.forFacing(isFront)
                container.capabilityManager.buildLensOptions(
                    sensor = sensor,
                    minZoom = zMin,
                    maxZoom = zMax
                )
            }.distinctUntilChanged().collect { lenses ->
                _uiState.update { cur ->
                    cur.copy(
                        lensOptions = lenses,
                        zoomKind = container.capabilityManager.classifyZoom(cur.zoomRatio, lenses)
                    )
                }
            }
        }

        // Synchronize device stability readout only when stability status is observed for Moon Mode
        viewModelScope.launch {
            levelReading
                .map { it.stabilityScore to it.isSteady }
                .distinctUntilChanged()
                .collect { (score, steady) ->
                    if (_uiState.value.cameraMode == CameraMode.MOON) {
                        _moonDetectionState.update {
                            it.copy(stabilityScore = score, isStableForCapture = steady)
                        }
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
                val lenses = container.capabilityManager.buildLensOptions(
                    sensor = activeSensor,
                    minZoom = activeSensor?.minZoomRatio ?: 1f,
                    maxZoom = activeSensor?.maxZoomRatio ?: 4f
                )
                state.copy(capabilities = caps, lensOptions = lenses)
            }
        }
    }

    fun refreshOnnxModelStatus() {
        viewModelScope.launch(Dispatchers.IO) {
            val validation = container.onnxSuperResInference.getValidationStatus()
            _uiState.update {
                it.copy(
                    superResConfig = it.superResConfig.copy(
                        modelLoaded = validation.isInstalled,
                        modelCompatible = validation.isCompatible,
                        modelName = validation.modelName,
                        modelStatusMessage = validation.statusMessage
                    )
                )
            }
        }
    }

    fun importOnnxModel(uri: Uri) {
        viewModelScope.launch {
            container.onnxSuperResInference.importOnnxModel(uri)
                .onSuccess { validation ->
                    refreshOnnxModelStatus()
                    showToast(validation.statusMessage)
                }
                .onFailure { err ->
                    refreshOnnxModelStatus()
                    showToast(err.localizedMessage ?: "Invalid ONNX super-resolution model")
                }
        }
    }

    fun removeOnnxModel() {
        viewModelScope.launch(Dispatchers.IO) {
            container.onnxSuperResInference.removeInstalledModel()
            refreshOnnxModelStatus()
        }
        showToast("AI model not installed")
    }

    fun startSensors() = container.levelSensor.start()
    fun stopSensors() = container.levelSensor.stop()

    fun reportUiFrameMetrics(totalFrames: Int, droppedFrames: Int) {
        if (!BuildConfig.DEBUG) return
        _diagnosticsFlow.update {
            it.copy(totalUiFrames = totalFrames, droppedUiFrames = droppedFrames)
        }
    }

    private fun isHistogramWanted(state: CameraUiState, s: LumoraSettings): Boolean =
        state.proControls.showHistogram || (state.cameraMode != CameraMode.PRO && s.showHistogramInAuto)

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
        val wantPeaking = state.proControls.focusPeakingEnabled && state.cameraMode != CameraMode.VIDEO
        lastBoundHistogramFlag = wantHistogram
        lastBoundPeakingFlag = wantPeaking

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
            capturePriority = s.capturePriority,
            proJpegQuality = s.exportQuality.jpegQuality,
            enableHistogram = wantHistogram,
            enableFocusPeaking = wantPeaking,
            onLiveAnalysis = { output ->
                output.stats?.let { _liveStatsFlow.value = it }
                output.moonDetection?.let { moon ->
                    _moonDetectionState.update { cur ->
                        cur.copy(
                            moonSceneDetected = moon.isMoonCandidate,
                            moonConfidence = moon.confidence,
                            circularityScore = moon.circularityScore,
                            edgeConsistencyScore = moon.edgeConsistencyScore,
                            sceneContrastScore = moon.sceneContrastScore,
                            detectionReason = moon.reason
                        )
                    }
                }
                _focusPeakingOverlay.value = output.focusPeakingBitmap
            },
            onError = { msg ->
                _uiState.update { it.copy(cameraError = msg) }
            }
        )
    }

    fun syncAnalysisBindingIfNeeded(lifecycleOwner: LifecycleOwner, previewView: PreviewView) {
        val state = _uiState.value
        val s = settings.value
        val wantHist = isHistogramWanted(state, s)
        val wantPeak = state.proControls.focusPeakingEnabled && state.cameraMode != CameraMode.VIDEO
        val wantMoon = state.cameraMode == CameraMode.MOON
        val needAnalysis = state.cameraMode != CameraMode.VIDEO && (wantHist || wantPeak || wantMoon)

        container.cameraController.computeHistogram = wantHist
        container.cameraController.computeFocusPeaking = wantPeak
        container.cameraController.detectMoonScene = wantMoon

        if (container.cameraController.hasAnalysisBound() != needAnalysis ||
            wantHist != lastBoundHistogramFlag ||
            wantPeak != lastBoundPeakingFlag
        ) {
            if (container.cameraController.hasAnalysisBound() != needAnalysis) {
                bindCamera(lifecycleOwner, previewView)
            } else {
                lastBoundHistogramFlag = wantHist
                lastBoundPeakingFlag = wantPeak
            }
        }
    }

    fun setCameraMode(mode: CameraMode, lifecycleOwner: LifecycleOwner, previewView: PreviewView) {
        if (_uiState.value.videoControls.isRecording || _uiState.value.isCapturing) return
        val wasMoon = _uiState.value.cameraMode == CameraMode.MOON
        _uiState.update { state ->
            val nextZoom = when {
                mode == CameraMode.MOON && state.zoomRatio < 2f -> {
                    val maxZ = telemetry.value.zoomMax
                    minOf(maxZ, 4f).coerceAtLeast(1f)
                }
                wasMoon && mode != CameraMode.MOON -> 1f
                else -> state.zoomRatio
            }
            state.copy(
                cameraMode = mode,
                zoomRatio = nextZoom,
                zoomKind = container.capabilityManager.classifyZoom(nextZoom, state.lensOptions),
                showProDrawer = mode == CameraMode.PRO,
                showSuperResDrawer = false,
                showProfileDrawer = false,
                cameraError = null
            )
        }
        if (mode != CameraMode.MOON) {
            _moonDetectionState.update { it.copy(moonSceneDetected = false, moonConfidence = 0f, detectionReason = "") }
        }
        bindCamera(lifecycleOwner, previewView)
        if (mode == CameraMode.MOON) {
            container.cameraController.setZoomRatio(_uiState.value.zoomRatio)
        }
    }

    fun toggleFrontBack(lifecycleOwner: LifecycleOwner, previewView: PreviewView) {
        if (_uiState.value.videoControls.isRecording || _uiState.value.isCapturing) return
        _uiState.update {
            it.copy(
                isFrontCamera = !it.isFrontCamera,
                zoomRatio = 1f,
                zoomKind = ZoomKind.OPTICAL,
                flashMode = FlashModeOption.OFF,
                cameraError = null
            )
        }
        bindCamera(lifecycleOwner, previewView)
    }

    fun cycleFlashMode() {
        val sensor = _uiState.value.capabilities.forFacing(_uiState.value.isFrontCamera)
        if (sensor?.supportsFlash == false && !_uiState.value.isFrontCamera) {
            showToast("No flash unit detected on this lens")
            return
        }
        val next = when (_uiState.value.flashMode) {
            FlashModeOption.OFF -> FlashModeOption.AUTO
            FlashModeOption.AUTO -> FlashModeOption.ON
            FlashModeOption.ON -> if (_uiState.value.isFrontCamera) FlashModeOption.OFF else FlashModeOption.TORCH
            FlashModeOption.TORCH -> FlashModeOption.OFF
        }
        _uiState.update { it.copy(flashMode = next) }
        container.cameraController.applyFlashOrTorch(next)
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
    }

    fun setZoomRatio(ratio: Float) {
        val tel = telemetry.value
        val clamped = ratio.coerceIn(tel.zoomMin, tel.zoomMax)
        val kind = container.capabilityManager.classifyZoom(clamped, _uiState.value.lensOptions)
        _uiState.update { cur ->
            if (kotlin.math.abs(cur.zoomRatio - clamped) < 0.005f && cur.zoomKind == kind) cur
            else cur.copy(zoomRatio = clamped, zoomKind = kind)
        }
        container.cameraController.setZoomRatio(clamped)
    }

    /** Atomic relative zoom used by pinch gestures to avoid stale state reads in pointerInput(Unit). */
    fun zoomBy(factor: Float) {
        val tel = telemetry.value
        val next = (_uiState.value.zoomRatio * factor).coerceIn(tel.zoomMin, tel.zoomMax)
        setZoomRatio(next)
    }

    fun tapToFocus(previewView: PreviewView, x: Float, y: Float) {
        container.cameraController.tapToFocus(
            previewView = previewView,
            x = x,
            y = y,
            lockFocusAndExposure = _uiState.value.proControls.afLocked || _uiState.value.proControls.aeLocked
        )
    }

    fun setCapturePriority(
        priority: CapturePriority,
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView
    ) {
        if (settings.value.capturePriority == priority) return
        updateSettings { it.copy(capturePriority = priority) }
        // Rebind ImageCapture captureMode cleanly when switching Speed <-> Pro Quality
        if (_uiState.value.cameraMode != CameraMode.VIDEO) {
            bindCamera(lifecycleOwner, previewView)
        }
    }

    fun toggleAiSuperRes() {
        val ramTier = _uiState.value.capabilities.ramTier
        val nextEnabled = !_uiState.value.superResConfig.aiSuperResEnabled
        if (nextEnabled && !ramTier.supportsNeuralSr) {
            showToast("High-memory Super-Res disabled on ${ramTier.label}")
            return
        }
        _uiState.update {
            it.copy(
                superResConfig = it.superResConfig.copy(aiSuperResEnabled = nextEnabled)
            )
        }
        _moonDetectionState.update { cur ->
            if (_uiState.value.cameraMode == CameraMode.MOON) cur.copy(aiEnhanceEnabled = nextEnabled) else cur
        }
    }

    fun setSuperResScale(scale: SuperResScale) {
        val ramTier = _uiState.value.capabilities.ramTier
        if (scale == SuperResScale.X4 && !ramTier.supports4xSuperRes) {
            showToast("4× Super-Res requires 6 GB+ RAM (using 2×)")
            return
        }
        _uiState.update {
            it.copy(superResConfig = it.superResConfig.copy(targetScale = scale))
        }
    }

    fun updateMoonBurstFrames(count: Int) {
        _moonDetectionState.update {
            it.copy(burstFrames = count.coerceIn(8, 12))
        }
    }

    fun toggleMoonHighlightProtection() {
        _moonDetectionState.update {
            it.copy(highlightProtectionEnabled = !it.highlightProtectionEnabled)
        }
    }

    fun toggleSuperResDrawer() {
        _uiState.update {
            it.copy(
                showSuperResDrawer = !it.showSuperResDrawer,
                showProfileDrawer = false,
                showProDrawer = false
            )
        }
    }

    fun selectBuiltInProfile(type: ColorProfileType) {
        val currentIntensity = _uiState.value.activeGradeParams.intensity.coerceAtLeast(0.15f)
        updateActiveGradeParams(ColorGradeParams.presetFor(type, currentIntensity))
    }

    fun selectCustomProfile(params: ColorGradeParams) {
        updateActiveGradeParams(params)
    }

    fun updateProfileIntensity(intensity: Float) {
        updateActiveGradeParams(_uiState.value.activeGradeParams.copy(intensity = intensity.coerceIn(0f, 1f)))
    }

    fun updateActiveGradeParams(params: ColorGradeParams) {
        _uiState.update { it.copy(activeGradeParams = params) }
    }

    fun toggleProfileDrawer() {
        _uiState.update {
            it.copy(
                showProfileDrawer = !it.showProfileDrawer,
                showProDrawer = false,
                showSuperResDrawer = false
            )
        }
    }

    fun toggleProDrawer() {
        _uiState.update {
            it.copy(
                showProDrawer = !it.showProDrawer,
                showProfileDrawer = false,
                showSuperResDrawer = false
            )
        }
    }

    fun closeAllDrawers() {
        _uiState.update {
            it.copy(
                showProfileDrawer = false,
                showProDrawer = false,
                showSuperResDrawer = false,
                showAdvancedColorSheet = false
            )
        }
    }

    fun setAdvancedColorSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showAdvancedColorSheet = visible) }
    }

    fun updateProControls(transform: (ProControlsState) -> ProControlsState) {
        val next = transform(_uiState.value.proControls)
        val sensor = _uiState.value.capabilities.forFacing(_uiState.value.isFrontCamera)
        val supportsManual = sensor?.supportsManualSensor == true

        val wantPeaking = next.focusPeakingEnabled && _uiState.value.cameraMode != CameraMode.VIDEO
        val wantHist = next.showHistogram || (_uiState.value.cameraMode != CameraMode.PRO && settings.value.showHistogramInAuto)
        container.cameraController.computeFocusPeaking = wantPeaking
        container.cameraController.computeHistogram = wantHist
        if (!next.focusPeakingEnabled) _focusPeakingOverlay.value = null

        _uiState.update { it.copy(proControls = next) }
        container.cameraController.applyProControls(next, supportsManual)
    }

    fun updateVideoControls(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        rebindRequired: Boolean = false,
        transform: (VideoControlsState) -> VideoControlsState
    ) {
        val next = transform(_uiState.value.videoControls)
        _uiState.update { it.copy(videoControls = next) }
        if (rebindRequired && _uiState.value.cameraMode == CameraMode.VIDEO && !next.isRecording) {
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

    fun cancelSuperResProcessing() {
        container.cameraController.cancelBurst()
        processingJob?.cancel()
        _uiState.update {
            it.copy(isCapturing = false, isProcessingCapture = false, burstProgressText = null)
        }
        showToast("Processing cancelled")
    }

    private fun executeCapture(onSaved: (CapturedPhotoItem) -> Unit) {
        val captureStartMs = SystemClock.elapsedRealtime()
        val stateSnapshot = _uiState.value
        val moonSnapshot = _moonDetectionState.value
        val settingsSnapshot = settings.value
        val telSnapshot = telemetry.value
        val sensor = stateSnapshot.capabilities.forFacing(stateSnapshot.isFrontCamera)
        val effectiveJpegQuality = when (settingsSnapshot.capturePriority) {
            CapturePriority.SPEED -> 95
            CapturePriority.PRO_QUALITY -> settingsSnapshot.exportQuality.jpegQuality
        }

        val useBurstSuperRes = stateSnapshot.cameraMode == CameraMode.MOON ||
            (stateSnapshot.superResConfig.aiSuperResEnabled && stateSnapshot.zoomRatio >= 1.5f) ||
            (stateSnapshot.cameraMode == CameraMode.NIGHT && stateSnapshot.superResConfig.aiSuperResEnabled)

        if (useBurstSuperRes) {
            val burstCount = if (stateSnapshot.cameraMode == CameraMode.MOON) {
                moonSnapshot.burstFrames
            } else {
                stateSnapshot.superResConfig.burstFrameCount
            }
            _uiState.update {
                it.copy(
                    isCapturing = true,
                    burstProgressText = "Capturing burst 0/$burstCount..."
                )
            }
            container.cameraController.captureBurst(
                frameCount = burstCount,
                onFrameProgress = { done, total ->
                    _uiState.update {
                        it.copy(
                            showShutterFlashOverlay = done == 1,
                            burstProgressText = "Burst $done/$total..."
                        )
                    }
                    if (done == 1) {
                        viewModelScope.launch {
                            delay(70L)
                            _uiState.update { it.copy(showShutterFlashOverlay = false) }
                        }
                    }
                },
                onComplete = { frames ->
                    _uiState.update {
                        it.copy(
                            isCapturing = false,
                            isProcessingCapture = true,
                            burstProgressText = "Aligning & merging ${frames.size} frames..."
                        )
                    }
                    processingJob = viewModelScope.launch {
                        val srStartMs = SystemClock.elapsedRealtime()
                        runCatching {
                            container.mediaRepository.processAndSaveBurstSuperRes(
                                frames = frames,
                                mirrorHorizontally = stateSnapshot.isFrontCamera && settingsSnapshot.mirrorFrontCamera,
                                gradeParams = stateSnapshot.activeGradeParams,
                                cameraMode = stateSnapshot.cameraMode,
                                hdrEnabled = stateSnapshot.proControls.hdrModeEnabled,
                                requestedScale = stateSnapshot.superResConfig.targetScale.factor,
                                useOnnxIfAvailable = stateSnapshot.superResConfig.aiSuperResEnabled,
                                ramTier = stateSnapshot.capabilities.ramTier,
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
                            val srElapsed = SystemClock.elapsedRealtime() - srStartMs
                            val totalElapsed = SystemClock.elapsedRealtime() - captureStartMs
                            _diagnosticsFlow.update {
                                it.copy(lastCaptureToSaveMs = totalElapsed, lastSuperResMs = srElapsed)
                            }
                            _uiState.update {
                                it.copy(isProcessingCapture = false, burstProgressText = null)
                            }
                            showToast("Saved ${item.superResMethod ?: item.profileName}")
                            onSaved(item)
                        }.onFailure { err ->
                            _uiState.update {
                                it.copy(isProcessingCapture = false, burstProgressText = null)
                            }
                            showToast(err.localizedMessage ?: "Burst processing failed")
                        }
                    }
                },
                onError = { err ->
                    _uiState.update {
                        it.copy(isCapturing = false, burstProgressText = null)
                    }
                    showToast(err)
                }
            )
            return
        }

        // Fast full-resolution single-frame capture
        _uiState.update { it.copy(isCapturing = true, showShutterFlashOverlay = true) }
        viewModelScope.launch {
            delay(80L)
            _uiState.update { it.copy(showShutterFlashOverlay = false) }
        }

        container.cameraController.capturePhoto(
            onCaptured = { bytes, rotationDeg ->
                _uiState.update { it.copy(isCapturing = false, isProcessingCapture = true) }
                processingJob = viewModelScope.launch {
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
                        val elapsed = SystemClock.elapsedRealtime() - captureStartMs
                        _diagnosticsFlow.update { it.copy(lastCaptureToSaveMs = elapsed) }
                        _uiState.update { it.copy(isProcessingCapture = false) }
                        showToast("Saved ${item.width}×${item.height} · ${item.profileName}")
                        onSaved(item)
                    }.onFailure { err ->
                        _uiState.update { it.copy(isProcessingCapture = false) }
                        showToast(err.localizedMessage ?: "Failed to process photograph")
                    }
                }
            },
            onError = { err ->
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
                        showToast("Video saved to Movies/Lumora")
                    }
                },
                onError = { msg ->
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
            updateActiveGradeParams(custom)
            showToast("Saved profile \"$trimmed\"")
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
            showToast("Profile updated")
        }
    }

    fun deleteCustomProfile(profileId: String) {
        viewModelScope.launch {
            container.profileRepository.deleteProfile(profileId)
            if (_uiState.value.activeGradeParams.profileId == profileId) {
                selectBuiltInProfile(ColorProfileType.ADAPTIVE_NATURAL)
            }
            showToast("Profile deleted")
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
            delay(2600L)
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
        container.cameraController.shutdown()
    }

    class Factory(private val container: LumoraAppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CameraViewModel(container) as T
        }
    }
}
