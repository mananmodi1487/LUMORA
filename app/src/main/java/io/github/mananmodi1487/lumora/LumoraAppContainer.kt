package io.github.mananmodi1487.lumora

import android.content.Context
import io.github.mananmodi1487.lumora.camera.DeviceCapabilityManager
import io.github.mananmodi1487.lumora.camera.LumoraCameraController
import io.github.mananmodi1487.lumora.camera.OrientationLevelSensor
import io.github.mananmodi1487.lumora.data.CustomProfileRepository
import io.github.mananmodi1487.lumora.data.LumoraDatabase
import io.github.mananmodi1487.lumora.data.MediaStorageRepository
import io.github.mananmodi1487.lumora.data.SettingsRepository
import io.github.mananmodi1487.lumora.processing.LiveFrameAnalyzer
import io.github.mananmodi1487.lumora.processing.LookThumbnailGenerator
import io.github.mananmodi1487.lumora.processing.LumoraProcessingEngine
import io.github.mananmodi1487.lumora.processing.MemoryBudgetManager
import io.github.mananmodi1487.lumora.processing.MultiFrameSuperResEngine
import io.github.mananmodi1487.lumora.processing.PortraitSegmentationEngine
import io.github.mananmodi1487.lumora.processing.RustLumoraProcessingEngine

class LumoraAppContainer(context: Context) {
    private val appContext = context.applicationContext

    val memoryBudgetManager: MemoryBudgetManager = MemoryBudgetManager(appContext)
    val processingEngine: LumoraProcessingEngine = RustLumoraProcessingEngine()
    val portraitSegmentationEngine: PortraitSegmentationEngine by lazy { PortraitSegmentationEngine() }
    val lookThumbnailGenerator: LookThumbnailGenerator = LookThumbnailGenerator(processingEngine)
    val nightBurstEngine: MultiFrameSuperResEngine = MultiFrameSuperResEngine(memoryBudgetManager)
    val liveFrameAnalyzer: LiveFrameAnalyzer = LiveFrameAnalyzer(processingEngine, nightBurstEngine)
    val capabilityManager: DeviceCapabilityManager = DeviceCapabilityManager(appContext)
    val levelSensor: OrientationLevelSensor = OrientationLevelSensor(appContext)
    val database: LumoraDatabase = LumoraDatabase.getInstance(appContext)
    val profileRepository: CustomProfileRepository = CustomProfileRepository(database.lumoraDao())
    val settingsRepository: SettingsRepository = SettingsRepository(appContext)
    val mediaRepository: MediaStorageRepository = MediaStorageRepository(
        context = appContext,
        dao = database.lumoraDao(),
        engine = processingEngine,
        nightBurstEngine = nightBurstEngine,
        portraitSegmentationEngine = portraitSegmentationEngine
    )
    val cameraController: LumoraCameraController = LumoraCameraController(
        context = appContext,
        frameAnalyzer = liveFrameAnalyzer
    )
}
