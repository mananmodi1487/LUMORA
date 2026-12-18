package io.github.mananmodi1487.lumora.camera

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.TotalCaptureResult
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.SystemClock
import android.provider.MediaStore
import android.util.Log
import android.util.Size
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.AspectRatio
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.extensions.ExtensionMode
import androidx.camera.extensions.ExtensionsManager
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import io.github.mananmodi1487.lumora.domain.model.AspectRatioMode
import io.github.mananmodi1487.lumora.domain.model.CameraExtensionCapabilities
import io.github.mananmodi1487.lumora.domain.model.CameraMode
import io.github.mananmodi1487.lumora.domain.model.CapturePriority
import io.github.mananmodi1487.lumora.domain.model.DeviceRamTier
import io.github.mananmodi1487.lumora.domain.model.FlashModeOption
import io.github.mananmodi1487.lumora.domain.model.FocusStatus
import io.github.mananmodi1487.lumora.domain.model.ProControlsState
import io.github.mananmodi1487.lumora.domain.model.VideoControlsState
import io.github.mananmodi1487.lumora.domain.model.VideoQualityOption
import io.github.mananmodi1487.lumora.processing.LiveAnalysisOutput
import io.github.mananmodi1487.lumora.processing.LiveFrameAnalyzer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

import androidx.camera.core.ZoomState
import androidx.lifecycle.Observer

@Immutable
data class LiveZoomState(
    val zoomRatio: Float = 1f,
    val minZoomRatio: Float = 1f,
    val maxZoomRatio: Float = 4f,
    val linearZoom: Float = 0f
)

@Immutable
data class FlashApplyResult(
    val success: Boolean,
    val appliedMode: FlashModeOption,
    val reason: String? = null
)

@Immutable
data class LiveExposureTelemetry(
    val iso: Int? = null,
    val exposureTimeNs: Long? = null,
    val focusDistance: Float? = null,
    val afState: Int? = null,
    val zoomMin: Float = 1f,
    val zoomMax: Float = 4f,
    val maxCaptureWidth: Int = 0,
    val maxCaptureHeight: Int = 0,
    val previewWidth: Int = 0,
    val previewHeight: Int = 0,
    val previewFps: Float = 0f,
    val analysisDurationMs: Long = 0L,
    val cameraBindDurationMs: Long = 0L,
    val analysisBound: Boolean = false,
    val supportsRawOutput: Boolean = false,
    val hasFlashUnit: Boolean = false,
    val lastShutterToCaptureMs: Long = 0L
)

data class CapturedFramePayload(
    val jpegBytes: ByteArray,
    val rotationDegrees: Int
)

class LumoraCameraController(
    private val context: Context,
    private val frameAnalyzer: LiveFrameAnalyzer
) {
    private val analysisExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val captureExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    private var cameraProvider: ProcessCameraProvider? = null
    private var extensionsManager: ExtensionsManager? = null
    private var camera: Camera? = null
    private var observedZoomCamera: Camera? = null
    private var zoomStateObserver: Observer<ZoomState>? = null
    private var preview: Preview? = null
    private var imageCapture: ImageCapture? = null
    private var imageAnalysis: ImageAnalysis? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var activeRecording: Recording? = null
    private val burstCancelFlag = AtomicBoolean(false)

    private val _extensions = MutableStateFlow(CameraExtensionCapabilities())
    val extensions: StateFlow<CameraExtensionCapabilities> = _extensions.asStateFlow()

    private val _telemetry = MutableStateFlow(LiveExposureTelemetry())
    val telemetry: StateFlow<LiveExposureTelemetry> = _telemetry.asStateFlow()

    private val _zoomState = MutableStateFlow(LiveZoomState())
    val zoomState: StateFlow<LiveZoomState> = _zoomState.asStateFlow()

    private val _focusStatus = MutableStateFlow(FocusStatus.CONTINUOUS)
    val focusStatus: StateFlow<FocusStatus> = _focusStatus.asStateFlow()

    private val _isBound = MutableStateFlow(false)
    val isBound: StateFlow<Boolean> = _isBound.asStateFlow()

    private val _flashMode = MutableStateFlow(FlashModeOption.OFF)
    val flashMode: StateFlow<FlashModeOption> = _flashMode.asStateFlow()

    @Volatile
    var computeFocusPeaking: Boolean = false

    @Volatile
    var computeHistogram: Boolean = false

    @Volatile
    private var lastAnalysisTimestampMs: Long = 0L

    @Volatile
    private var lastTelemetryEmitMs: Long = 0L

    @Volatile
    private var lastBoundFacing: Int? = null

    @Volatile
    private var lastBoundMode: CameraMode? = null

    @Volatile
    private var lastBoundAspect: AspectRatioMode? = null

    @Volatile
    private var lastBoundPriority: CapturePriority? = null

    @Volatile
    private var lastBoundAnalysis: Boolean? = null

    @Volatile
    private var lastBoundPortraitAnalysis: Boolean? = null

    @Volatile
    private var lastBoundVideoKey: String? = null

    @Volatile
    private var lastBoundExtensionMode: Int = ExtensionMode.NONE

    @Volatile
    private var activeFlashMode: FlashModeOption = FlashModeOption.OFF

    @Volatile
    private var lastManualExposureActive: Boolean = false

    private fun detachZoomObserver() {
        val observer = zoomStateObserver
        val oldCam = observedZoomCamera
        if (observer != null && oldCam != null) {
            runCatching { oldCam.cameraInfo.zoomState.removeObserver(observer) }
        }
        zoomStateObserver = null
        observedZoomCamera = null
    }

    private fun attachZoomObserver(boundCamera: Camera) {
        detachZoomObserver()
        val observer = Observer<ZoomState> { zs ->
            val nextZoom = LiveZoomState(
                zoomRatio = zs.zoomRatio,
                minZoomRatio = zs.minZoomRatio,
                maxZoomRatio = zs.maxZoomRatio,
                linearZoom = zs.linearZoom
            )
            _zoomState.value = nextZoom
            val cur = _telemetry.value
            if (cur.zoomMin != zs.minZoomRatio || cur.zoomMax != zs.maxZoomRatio) {
                _telemetry.value = cur.copy(
                    zoomMin = zs.minZoomRatio,
                    zoomMax = zs.maxZoomRatio
                )
            }
        }
        observedZoomCamera = boundCamera
        zoomStateObserver = observer
        boundCamera.cameraInfo.zoomState.observeForever(observer)
    }

    fun probeExtensions(onResult: (CameraExtensionCapabilities) -> Unit = {}) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            runCatching {
                val provider = providerFuture.get()
                cameraProvider = provider
                val extFuture = ExtensionsManager.getInstanceAsync(context, provider)
                extFuture.addListener({
                    runCatching {
                        val mgr = extFuture.get()
                        extensionsManager = mgr
                        val back = CameraSelector.DEFAULT_BACK_CAMERA
                        val front = CameraSelector.DEFAULT_FRONT_CAMERA
                        val caps = CameraExtensionCapabilities(
                            bokehBackSupported = runCatching { mgr.isExtensionAvailable(back, ExtensionMode.BOKEH) }.getOrDefault(false),
                            bokehFrontSupported = runCatching { mgr.isExtensionAvailable(front, ExtensionMode.BOKEH) }.getOrDefault(false),
                            hdrBackSupported = runCatching { mgr.isExtensionAvailable(back, ExtensionMode.HDR) }.getOrDefault(false),
                            nightBackSupported = runCatching { mgr.isExtensionAvailable(back, ExtensionMode.NIGHT) }.getOrDefault(false),
                            autoBackSupported = runCatching { mgr.isExtensionAvailable(back, ExtensionMode.AUTO) }.getOrDefault(false),
                            probed = true
                        )
                        _extensions.value = caps
                        onResult(caps)
                    }.onFailure { err ->
                        Log.w("LumoraCamera", "Extensions probe failed", err)
                        val fallback = CameraExtensionCapabilities(probed = true)
                        _extensions.value = fallback
                        onResult(fallback)
                    }
                }, ContextCompat.getMainExecutor(context))
            }.onFailure {
                val fallback = CameraExtensionCapabilities(probed = true)
                _extensions.value = fallback
                onResult(fallback)
            }
        }, ContextCompat.getMainExecutor(context))
    }

    @androidx.annotation.OptIn(ExperimentalCamera2Interop::class)
    fun bindCamera(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        lensFacing: Int,
        cameraMode: CameraMode,
        aspectRatio: AspectRatioMode,
        flashMode: FlashModeOption,
        proControls: ProControlsState,
        videoControls: VideoControlsState,
        supportsManualSensor: Boolean,
        ramTier: DeviceRamTier = DeviceRamTier.STANDARD,
        capturePriority: CapturePriority = CapturePriority.EVERYDAY_FAST,
        proJpegQuality: Int = 95,
        enableHistogram: Boolean = false,
        enableFocusPeaking: Boolean = false,
        enablePortraitAnalysis: Boolean = false,
        useBokehExtension: Boolean = false,
        useNightExtension: Boolean = false,
        onLiveAnalysis: (LiveAnalysisOutput) -> Unit,
        onPortraitFrame: ((ImageProxy) -> Unit)? = null,
        onError: (String) -> Unit
    ) {
        val bindStartMs = SystemClock.elapsedRealtime()
        activeFlashMode = flashMode
        computeHistogram = enableHistogram
        computeFocusPeaking = enableFocusPeaking && cameraMode != CameraMode.VIDEO

        val wantPortraitAnalysis = cameraMode == CameraMode.PORTRAIT && enablePortraitAnalysis && onPortraitFrame != null
        val shouldBindAnalysis = wantPortraitAnalysis || (
            cameraMode != CameraMode.VIDEO &&
                cameraMode != CameraMode.PORTRAIT &&
                (computeHistogram || computeFocusPeaking)
            )

        val videoKey = if (cameraMode == CameraMode.VIDEO) {
            "${videoControls.quality.name}_${videoControls.targetFps}_${videoControls.stabilizationEnabled}"
        } else null

        val requestedExtension = when {
            cameraMode == CameraMode.PORTRAIT && useBokehExtension -> ExtensionMode.BOKEH
            cameraMode == CameraMode.NIGHT && useNightExtension -> ExtensionMode.NIGHT
            else -> ExtensionMode.NONE
        }

        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            runCatching {
                val provider = future.get()
                cameraProvider = provider

                val baseSelector = CameraSelector.Builder()
                    .requireLensFacing(lensFacing)
                    .build()

                if (!provider.hasCamera(baseSelector)) {
                    _isBound.value = false
                    onError("Selected camera lens is unavailable on this device.")
                    return@addListener
                }

                // Resolve optional OEM CameraX Extension selector with graceful fallback
                val mgr = extensionsManager
                val resolvedExtensionMode = if (requestedExtension != ExtensionMode.NONE && mgr != null &&
                    runCatching { mgr.isExtensionAvailable(baseSelector, requestedExtension) }.getOrDefault(false)
                ) {
                    requestedExtension
                } else {
                    ExtensionMode.NONE
                }
                val selector = if (resolvedExtensionMode != ExtensionMode.NONE && mgr != null) {
                    runCatching { mgr.getExtensionEnabledCameraSelector(baseSelector, resolvedExtensionMode) }
                        .getOrDefault(baseSelector)
                } else {
                    baseSelector
                }

                // Avoid destructive unbindAll() when only surface re-attachment or control updates are needed
                val samePipeline = camera != null &&
                    _isBound.value &&
                    lastBoundFacing == lensFacing &&
                    lastBoundMode == cameraMode &&
                    lastBoundAspect == aspectRatio &&
                    lastBoundPriority == capturePriority &&
                    lastBoundAnalysis == shouldBindAnalysis &&
                    lastBoundPortraitAnalysis == wantPortraitAnalysis &&
                    lastBoundVideoKey == videoKey &&
                    lastBoundExtensionMode == resolvedExtensionMode

                if (samePipeline && preview != null) {
                    preview?.surfaceProvider = previewView.surfaceProvider
                    applyProControls(proControls, supportsManualSensor)
                    applyFlashMode(
                        flashMode = flashMode,
                        supportsManualSensor = supportsManualSensor,
                        manualExposureEnabled = proControls.manualExposureEnabled
                    )
                    return@addListener
                }

                detachZoomObserver()
                provider.unbindAll()

                val targetAspect = when (aspectRatio) {
                    AspectRatioMode.RATIO_16_9 -> AspectRatio.RATIO_16_9
                    else -> AspectRatio.RATIO_4_3
                }
                val aspectStrategy = AspectRatioStrategy(targetAspect, AspectRatioStrategy.FALLBACK_RULE_AUTO)

                val previewTargetSize = if (ramTier == DeviceRamTier.HIGH) {
                    if (targetAspect == AspectRatio.RATIO_16_9) Size(1920, 1080) else Size(1440, 1080)
                } else {
                    if (targetAspect == AspectRatio.RATIO_16_9) Size(1280, 720) else Size(960, 720)
                }
                val previewSelector = ResolutionSelector.Builder()
                    .setAspectRatioStrategy(aspectStrategy)
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            previewTargetSize,
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                        )
                    )
                    .build()

                // Everyday default targets fast binned ~12 MP stream; Pro High Resolution opts into max sensor resolution
                val stillSelector = if (capturePriority == CapturePriority.PRO_HIGH_RES) {
                    ResolutionSelector.Builder()
                        .setAspectRatioStrategy(aspectStrategy)
                        .setResolutionStrategy(ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY)
                        .build()
                } else {
                    val everydaySize = if (targetAspect == AspectRatio.RATIO_16_9) {
                        Size(4000, 2250)
                    } else {
                        Size(4000, 3000)
                    }
                    ResolutionSelector.Builder()
                        .setAspectRatioStrategy(aspectStrategy)
                        .setResolutionStrategy(
                            ResolutionStrategy(
                                everydaySize,
                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER
                            )
                        )
                        .build()
                }

                val previewBuilder = Preview.Builder()
                    .setResolutionSelector(previewSelector)

                val previewExtender = Camera2Interop.Extender(previewBuilder)
                previewExtender.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AF_MODE,
                    if (cameraMode == CameraMode.VIDEO) {
                        CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_VIDEO
                    } else {
                        CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_PICTURE
                    }
                )
                previewExtender.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AE_ANTIBANDING_MODE,
                    CameraMetadata.CONTROL_AE_ANTIBANDING_MODE_AUTO
                )
                previewExtender.setCaptureRequestOption(
                    CaptureRequest.EDGE_MODE,
                    CameraMetadata.EDGE_MODE_FAST
                )
                previewExtender.setCaptureRequestOption(
                    CaptureRequest.NOISE_REDUCTION_MODE,
                    CameraMetadata.NOISE_REDUCTION_MODE_FAST
                )

                var fpsWindowStartMs = SystemClock.elapsedRealtime()
                var fpsFrameCount = 0
                previewExtender.setSessionCaptureCallback(
                    object : CameraCaptureSession.CaptureCallback() {
                        override fun onCaptureCompleted(
                            session: CameraCaptureSession,
                            request: CaptureRequest,
                            result: TotalCaptureResult
                        ) {
                            fpsFrameCount++
                            val now = SystemClock.elapsedRealtime()
                            var nextFps: Float? = null
                            if (now - fpsWindowStartMs >= 1000L) {
                                nextFps = (fpsFrameCount * 1000f) / (now - fpsWindowStartMs).coerceAtLeast(1L)
                                fpsFrameCount = 0
                                fpsWindowStartMs = now
                            }

                            val af = result.get(TotalCaptureResult.CONTROL_AF_STATE)
                            val cur = _telemetry.value
                            val afChanged = cur.afState != af
                            val throttleElapsed = (now - lastTelemetryEmitMs) >= 300L

                            if (!afChanged && nextFps == null && !throttleElapsed) {
                                return
                            }

                            val iso = result.get(TotalCaptureResult.SENSOR_SENSITIVITY)
                            val exp = result.get(TotalCaptureResult.SENSOR_EXPOSURE_TIME)
                            val focus = result.get(TotalCaptureResult.LENS_FOCUS_DISTANCE)
                            if (afChanged || nextFps != null || cur.iso != iso || cur.exposureTimeNs != exp) {
                                lastTelemetryEmitMs = now
                                _telemetry.value = cur.copy(
                                    iso = iso,
                                    exposureTimeNs = exp,
                                    focusDistance = focus,
                                    afState = af,
                                    previewFps = nextFps ?: cur.previewFps
                                )
                            }
                        }
                    }
                )

                val newPreview = previewBuilder.build().apply {
                    surfaceProvider = previewView.surfaceProvider
                }
                preview = newPreview

                val newAnalysis: ImageAnalysis? = when {
                    wantPortraitAnalysis && onPortraitFrame != null -> {
                        val portraitTarget = when (ramTier) {
                            DeviceRamTier.HIGH -> Size(640, 480)
                            DeviceRamTier.STANDARD -> Size(480, 360)
                            DeviceRamTier.LOW -> Size(320, 240)
                        }
                        val portraitResSelector = ResolutionSelector.Builder()
                            .setAspectRatioStrategy(aspectStrategy)
                            .setResolutionStrategy(
                                ResolutionStrategy(
                                    portraitTarget,
                                    ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                                )
                            )
                            .build()

                        ImageAnalysis.Builder()
                            .setResolutionSelector(portraitResSelector)
                            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()
                            .also { analysis ->
                                // Async ML Kit processor owns ImageProxy.close() inside addOnCompleteListener
                                analysis.setAnalyzer(analysisExecutor) { proxy ->
                                    onPortraitFrame(proxy)
                                }
                            }
                    }

                    shouldBindAnalysis -> {
                        val analysisResSelector = ResolutionSelector.Builder()
                            .setAspectRatioStrategy(aspectStrategy)
                            .setResolutionStrategy(
                                ResolutionStrategy(
                                    Size(320, 240),
                                    ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                                )
                            )
                            .build()

                        ImageAnalysis.Builder()
                            .setResolutionSelector(analysisResSelector)
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()
                            .also { analysis ->
                                analysis.setAnalyzer(analysisExecutor) { proxy ->
                                    proxy.use { frame ->
                                        val wantPeaking = computeFocusPeaking
                                        val wantHistogram = computeHistogram
                                        if (!wantPeaking && !wantHistogram) return@use

                                        val minIntervalMs = if (wantPeaking) 220L else 330L
                                        val now = SystemClock.elapsedRealtime()
                                        if (now - lastAnalysisTimestampMs < minIntervalMs) return@use
                                        lastAnalysisTimestampMs = now

                                        val out = frameAnalyzer.analyzeImageProxy(
                                            image = frame,
                                            computeStats = wantHistogram,
                                            computeFocusPeaking = wantPeaking,
                                            detectMoonScene = false
                                        )
                                        _telemetry.value = _telemetry.value.copy(
                                            analysisDurationMs = out.analysisDurationMs
                                        )
                                        onLiveAnalysis(out)
                                    }
                                }
                            }
                    }

                    else -> null
                }
                imageAnalysis = newAnalysis

                val boundCamera: Camera = if (cameraMode == CameraMode.VIDEO) {
                    val quality = when (videoControls.quality) {
                        VideoQualityOption.UHD_4K -> Quality.UHD
                        VideoQualityOption.FHD_1080P -> Quality.FHD
                        VideoQualityOption.HD_720P -> Quality.HD
                    }
                    val recorder = Recorder.Builder()
                        .setQualitySelector(
                            QualitySelector.from(
                                quality,
                                androidx.camera.video.FallbackStrategy.higherQualityOrLowerThan(Quality.HD)
                            )
                        )
                        .build()
                    val vCap = VideoCapture.Builder(recorder).apply {
                        if (videoControls.stabilizationEnabled) {
                            setVideoStabilizationEnabled(true)
                        }
                        setTargetFrameRate(android.util.Range(videoControls.targetFps, videoControls.targetFps))
                    }.build()
                    videoCapture = vCap
                    imageCapture = null

                    provider.bindToLifecycle(
                        lifecycleOwner,
                        selector,
                        newPreview,
                        vCap
                    )
                } else {
                    val resolvedCaptureMode = when (capturePriority) {
                        CapturePriority.EVERYDAY_FAST -> ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY
                        CapturePriority.PRO_HIGH_RES -> ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY
                    }
                    val resolvedJpegQuality = when (capturePriority) {
                        CapturePriority.EVERYDAY_FAST -> 95
                        CapturePriority.PRO_HIGH_RES -> proJpegQuality.coerceIn(75, 100)
                    }

                    val newCapture = ImageCapture.Builder()
                        .setResolutionSelector(stillSelector)
                        .setCaptureMode(resolvedCaptureMode)
                        .setJpegQuality(resolvedJpegQuality)
                        .setFlashMode(mapFlashMode(flashMode))
                        .build()
                    imageCapture = newCapture
                    videoCapture = null

                    if (newAnalysis != null) {
                        provider.bindToLifecycle(
                            lifecycleOwner,
                            selector,
                            newPreview,
                            newAnalysis,
                            newCapture
                        )
                    } else {
                        provider.bindToLifecycle(
                            lifecycleOwner,
                            selector,
                            newPreview,
                            newCapture
                        )
                    }
                }

                camera = boundCamera
                _isBound.value = true
                lastBoundFacing = lensFacing
                lastBoundMode = cameraMode
                lastBoundAspect = aspectRatio
                lastBoundPriority = capturePriority
                lastBoundAnalysis = shouldBindAnalysis
                lastBoundPortraitAnalysis = wantPortraitAnalysis
                lastBoundVideoKey = videoKey
                lastBoundExtensionMode = resolvedExtensionMode

                attachZoomObserver(boundCamera)

                val bindDurationMs = (SystemClock.elapsedRealtime() - bindStartMs).coerceAtLeast(1L)
                val zoomStateVal = boundCamera.cameraInfo.zoomState.value
                val rawSupported = runCatching {
                    val caps = ImageCapture.getImageCaptureCapabilities(boundCamera.cameraInfo)
                    caps.supportedOutputFormats.contains(ImageCapture.OUTPUT_FORMAT_RAW_JPEG)
                }.getOrDefault(false)

                val captureRes = imageCapture?.resolutionInfo?.resolution
                val previewRes = newPreview.resolutionInfo?.resolution
                val hasFlash = boundCamera.cameraInfo.hasFlashUnit()
                _telemetry.value = _telemetry.value.copy(
                    zoomMin = zoomStateVal?.minZoomRatio ?: 1f,
                    zoomMax = zoomStateVal?.maxZoomRatio ?: 4f,
                    maxCaptureWidth = captureRes?.width ?: 0,
                    maxCaptureHeight = captureRes?.height ?: 0,
                    previewWidth = previewRes?.width ?: 0,
                    previewHeight = previewRes?.height ?: 0,
                    cameraBindDurationMs = bindDurationMs,
                    analysisBound = newAnalysis != null,
                    analysisDurationMs = if (newAnalysis == null) 0L else _telemetry.value.analysisDurationMs,
                    supportsRawOutput = rawSupported,
                    hasFlashUnit = hasFlash
                )

                applyProControls(proControls, supportsManualSensor)
                applyFlashMode(
                    flashMode = flashMode,
                    supportsManualSensor = supportsManualSensor,
                    manualExposureEnabled = proControls.manualExposureEnabled
                )
            }.onFailure { err ->
                _isBound.value = false
                Log.e("LumoraCamera", "Camera bind failed", err)
                onError(err.localizedMessage ?: "Failed to bind camera hardware")
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun hasAnalysisBound(): Boolean = imageAnalysis != null

    fun isFlashAvailable(): Boolean = camera?.cameraInfo?.hasFlashUnit() == true

    fun currentImageCaptureFlashMode(): Int? = imageCapture?.flashMode

    fun setZoomRatio(ratio: Float) {
        val cam = camera ?: return
        val zoomStateVal = cam.cameraInfo.zoomState.value
        val minZ = zoomStateVal?.minZoomRatio ?: 1f
        val maxZ = zoomStateVal?.maxZoomRatio ?: 1f
        cam.cameraControl.setZoomRatio(ratio.coerceIn(minZ, maxZ))
    }

    /**
     * Applies still-photo flash mode strictly to the active bound [ImageCapture] instance
     * and returns an explicit [FlashApplyResult] so UI never shows ON if the camera command failed.
     */
    fun applyFlashMode(
        flashMode: FlashModeOption,
        supportsManualSensor: Boolean = false,
        manualExposureEnabled: Boolean = lastManualExposureActive
    ): FlashApplyResult {
        val cap = imageCapture
        if (cap == null) {
            val deferred = if (supportsManualSensor && manualExposureEnabled && flashMode == FlashModeOption.AUTO) {
                FlashApplyResult(
                    success = false,
                    appliedMode = FlashModeOption.OFF,
                    reason = "Auto flash requires auto exposure"
                )
            } else {
                FlashApplyResult(success = true, appliedMode = flashMode)
            }
            activeFlashMode = deferred.appliedMode
            _flashMode.value = deferred.appliedMode
            Log.d("LumoraCamera", "applyFlashMode($flashMode) deferred: imageCapture not yet bound -> ${deferred.appliedMode}")
            return deferred
        }

        val hasFlash = camera?.cameraInfo?.hasFlashUnit() == true
        val safe = resolveSafeFlashMode(
            requested = flashMode,
            hasFlashUnit = hasFlash,
            supportsManualSensor = supportsManualSensor,
            manualExposureEnabled = manualExposureEnabled
        )
        val mapped = mapFlashMode(safe.appliedMode)
        return try {
            cap.flashMode = mapped
            activeFlashMode = safe.appliedMode
            _flashMode.value = safe.appliedMode
            Log.d(
                "LumoraCamera",
                "Applied ImageCapture.flashMode=$mapped (requested=$flashMode, applied=${safe.appliedMode}, hasFlash=$hasFlash, manualAE=$manualExposureEnabled)"
            )
            safe
        } catch (err: Throwable) {
            Log.e("LumoraCamera", "Failed to apply ImageCapture.flashMode=$mapped", err)
            val fallback = runCatching { mapCameraXToFlashMode(cap.flashMode) }.getOrDefault(activeFlashMode)
            activeFlashMode = fallback
            _flashMode.value = fallback
            FlashApplyResult(
                success = false,
                appliedMode = fallback,
                reason = err.localizedMessage ?: "Camera rejected flash mode change"
            )
        }
    }

    /**
     * Adjusts exposure compensation immediately without rebinding the camera session.
     */
    fun setExposureCompensation(evOffsetNormalized: Float) {
        val cam = camera ?: return
        val range = cam.cameraInfo.exposureState.exposureCompensationRange
        val idx = when {
            evOffsetNormalized >= 0f -> (evOffsetNormalized * range.upper).toInt()
            else -> (-evOffsetNormalized * range.lower).toInt()
        }.coerceIn(range.lower, range.upper)
        cam.cameraControl.setExposureCompensationIndex(idx)
    }

    fun tapToFocus(
        previewView: PreviewView,
        x: Float,
        y: Float,
        lockFocusAndExposure: Boolean
    ) {
        val cam = camera ?: return
        val point = previewView.meteringPointFactory.createPoint(x, y)
        val actionBuilder = FocusMeteringAction.Builder(
            point,
            FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE or FocusMeteringAction.FLAG_AWB
        )
        if (lockFocusAndExposure) {
            actionBuilder.disableAutoCancel()
        } else {
            actionBuilder.setAutoCancelDuration(4, TimeUnit.SECONDS)
        }
        _focusStatus.value = FocusStatus.FOCUSING
        val future = cam.cameraControl.startFocusAndMetering(actionBuilder.build())
        future.addListener({
            val success = runCatching { future.get().isFocusSuccessful }.getOrDefault(false)
            _focusStatus.value = when {
                lockFocusAndExposure -> FocusStatus.LOCKED
                success -> FocusStatus.LOCKED
                else -> FocusStatus.CONTINUOUS
            }
        }, ContextCompat.getMainExecutor(context))
    }

    @androidx.annotation.OptIn(ExperimentalCamera2Interop::class)
    fun applyProControls(state: ProControlsState, supportsManualSensor: Boolean) {
        val cam = camera ?: return
        val expRange = cam.cameraInfo.exposureState.exposureCompensationRange
        if (!state.manualExposureEnabled && expRange.contains(state.exposureCompensationIndex)) {
            cam.cameraControl.setExposureCompensationIndex(state.exposureCompensationIndex)
        }

        val c2Control = Camera2CameraControl.from(cam.cameraControl)
        val options = CaptureRequestOptions.Builder()

        val prevManual = lastManualExposureActive
        val manualActive = shouldOverrideAeMode(supportsManualSensor, state.manualExposureEnabled)
        lastManualExposureActive = manualActive

        // CRITICAL: Never force CONTROL_AE_MODE_ON via Camera2Interop during Auto exposure,
        // because that overrides CameraX's internal CONTROL_AE_MODE_ON_AUTO_FLASH / ALWAYS_FLASH
        // and prevents the physical flash LED from firing!
        if (manualActive) {
            options.setCaptureRequestOption(
                CaptureRequest.CONTROL_AE_MODE,
                CameraMetadata.CONTROL_AE_MODE_OFF
            )
            options.setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, state.iso)
            options.setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, state.shutterSpeedNs)
        } else if (state.aeLocked) {
            options.setCaptureRequestOption(CaptureRequest.CONTROL_AE_LOCK, true)
        }

        if (supportsManualSensor && state.manualFocusEnabled) {
            _focusStatus.value = FocusStatus.MANUAL
            options.setCaptureRequestOption(
                CaptureRequest.CONTROL_AF_MODE,
                CameraMetadata.CONTROL_AF_MODE_OFF
            )
            options.setCaptureRequestOption(
                CaptureRequest.LENS_FOCUS_DISTANCE,
                state.focusDistanceDiopters
            )
        } else {
            _focusStatus.value = if (state.afLocked) FocusStatus.LOCKED else FocusStatus.CONTINUOUS
            if (lastBoundMode != CameraMode.VIDEO) {
                options.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AF_MODE,
                    CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_PICTURE
                )
            }
        }

        if (state.awbLocked) {
            options.setCaptureRequestOption(CaptureRequest.CONTROL_AWB_LOCK, true)
        }
        if (state.whiteBalancePreset.awbMode != CameraMetadata.CONTROL_AWB_MODE_AUTO) {
            options.setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, state.whiteBalancePreset.awbMode)
        }

        c2Control.setCaptureRequestOptions(options.build())

        // If transitioning back from manual exposure to AE, re-apply flash mode so CameraX
        // immediately restores ON_AUTO_FLASH / ON_ALWAYS_FLASH metering.
        if (prevManual && !manualActive && imageCapture != null) {
            applyFlashMode(
                flashMode = activeFlashMode,
                supportsManualSensor = supportsManualSensor,
                manualExposureEnabled = false
            )
        }
    }

    fun capturePhoto(
        onCaptured: (ByteArray, Int, Long) -> Unit,
        onError: (String) -> Unit
    ) {
        val cap = imageCapture ?: run {
            onError("Camera capture pipeline is not ready yet.")
            return
        }
        val shutterMs = SystemClock.elapsedRealtime()
        cap.takePicture(
            captureExecutor,
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    val callbackMs = (SystemClock.elapsedRealtime() - shutterMs).coerceAtLeast(1L)
                    _telemetry.value = _telemetry.value.copy(lastShutterToCaptureMs = callbackMs)
                    image.use { proxy ->
                        val buffer = proxy.planes.firstOrNull()?.buffer ?: return
                        val bytes = ByteArray(buffer.remaining())
                        buffer.get(bytes)
                        onCaptured(bytes, proxy.imageInfo.rotationDegrees, callbackMs)
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    onError(exception.localizedMessage ?: "Photo capture failed")
                }
            }
        )
    }

    /**
     * Bounded, cancellable Night-mode burst capture for 1x same-resolution noise reduction.
     * Never called in default Photo mode.
     */
    fun captureNightBurst(
        frameCount: Int,
        onFrameProgress: (Int, Int) -> Unit,
        onComplete: (List<CapturedFramePayload>) -> Unit,
        onError: (String) -> Unit
    ) {
        val cap = imageCapture ?: run {
            onError("Camera capture pipeline is not ready.")
            return
        }
        val targetCount = frameCount.coerceIn(2, 6)
        burstCancelFlag.set(false)
        val collected = ArrayList<CapturedFramePayload>(targetCount)

        fun takeNext(index: Int) {
            if (burstCancelFlag.get()) {
                if (collected.isNotEmpty()) onComplete(collected) else onError("Night capture cancelled")
                return
            }
            if (index >= targetCount) {
                onComplete(collected)
                return
            }
            cap.takePicture(
                captureExecutor,
                object : ImageCapture.OnImageCapturedCallback() {
                    override fun onCaptureSuccess(image: ImageProxy) {
                        image.use { proxy ->
                            val buffer = proxy.planes.firstOrNull()?.buffer
                            if (buffer != null) {
                                val bytes = ByteArray(buffer.remaining())
                                buffer.get(bytes)
                                collected.add(
                                    CapturedFramePayload(
                                        jpegBytes = bytes,
                                        rotationDegrees = proxy.imageInfo.rotationDegrees
                                    )
                                )
                            }
                        }
                        onFrameProgress(collected.size, targetCount)
                        takeNext(index + 1)
                    }

                    override fun onError(exception: ImageCaptureException) {
                        if (collected.isNotEmpty()) {
                            onComplete(collected)
                        } else {
                            onError(exception.localizedMessage ?: "Night capture failed")
                        }
                    }
                }
            )
        }

        takeNext(0)
    }

    fun cancelBurst() {
        burstCancelFlag.set(true)
    }

    @SuppressLint("MissingPermission")
    fun startVideoRecording(
        includeAudio: Boolean,
        onStart: () -> Unit,
        onStatusDurationMs: (Long) -> Unit,
        onFinalized: (Uri, Long) -> Unit,
        onError: (String) -> Unit
    ) {
        val vCap = videoCapture ?: run {
            onError("Video pipeline is not initialized.")
            return
        }

        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, "LUMORA_VID_$timestamp.mp4")
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/Lumora")
            }
        }
        val outputOptions = MediaStoreOutputOptions.Builder(
            context.contentResolver,
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        ).setContentValues(values).build()

        var pending = vCap.output.prepareRecording(context, outputOptions)
        if (includeAudio) {
            pending = pending.withAudioEnabled()
        }

        activeRecording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
            when (event) {
                is VideoRecordEvent.Start -> onStart()
                is VideoRecordEvent.Status -> {
                    onStatusDurationMs(event.recordingStats.recordedDurationNanos / 1_000_000L)
                }
                is VideoRecordEvent.Finalize -> {
                    activeRecording = null
                    if (event.hasError()) {
                        onError("Video recording error (${event.error})")
                    } else {
                        onFinalized(
                            event.outputResults.outputUri,
                            event.recordingStats.recordedDurationNanos / 1_000_000L
                        )
                    }
                }
            }
        }
    }

    fun stopVideoRecording() {
        activeRecording?.stop()
        activeRecording = null
    }

    fun shutdown() {
        cancelBurst()
        stopVideoRecording()
        detachZoomObserver()
        cameraProvider?.unbindAll()
        camera = null
        _isBound.value = false
        lastBoundFacing = null
        lastBoundMode = null
        lastBoundPortraitAnalysis = null
        analysisExecutor.shutdown()
        captureExecutor.shutdown()
    }

    internal fun shouldOverrideAeModeForFlash(
        supportsManualSensor: Boolean,
        manualExposureEnabled: Boolean
    ): Boolean = shouldOverrideAeMode(supportsManualSensor, manualExposureEnabled)

    internal fun mapFlashMode(option: FlashModeOption): Int = mapFlashModeToCameraX(option)

    companion object {
        fun mapFlashModeToCameraX(option: FlashModeOption): Int = when (option) {
            FlashModeOption.OFF -> ImageCapture.FLASH_MODE_OFF
            FlashModeOption.AUTO -> ImageCapture.FLASH_MODE_AUTO
            FlashModeOption.ON -> ImageCapture.FLASH_MODE_ON
        }

        fun mapCameraXToFlashMode(mode: Int): FlashModeOption = when (mode) {
            ImageCapture.FLASH_MODE_AUTO -> FlashModeOption.AUTO
            ImageCapture.FLASH_MODE_ON -> FlashModeOption.ON
            else -> FlashModeOption.OFF
        }

        fun shouldOverrideAeMode(
            supportsManualSensor: Boolean,
            manualExposureEnabled: Boolean
        ): Boolean = supportsManualSensor && manualExposureEnabled

        fun resolveSafeFlashMode(
            requested: FlashModeOption,
            hasFlashUnit: Boolean,
            supportsManualSensor: Boolean,
            manualExposureEnabled: Boolean
        ): FlashApplyResult {
            if (!hasFlashUnit && requested != FlashModeOption.OFF) {
                return FlashApplyResult(
                    success = false,
                    appliedMode = FlashModeOption.OFF,
                    reason = "Flash unavailable on this camera"
                )
            }
            if (shouldOverrideAeMode(supportsManualSensor, manualExposureEnabled) && requested == FlashModeOption.AUTO) {
                return FlashApplyResult(
                    success = false,
                    appliedMode = FlashModeOption.OFF,
                    reason = "Auto flash requires auto exposure"
                )
            }
            return FlashApplyResult(success = true, appliedMode = requested)
        }
    }
}
