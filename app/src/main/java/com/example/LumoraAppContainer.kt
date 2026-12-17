package com.example

import android.content.Context
import com.example.camera.DeviceCapabilityManager
import com.example.camera.LumoraCameraController
import com.example.camera.OrientationLevelSensor
import com.example.data.CustomProfileRepository
import com.example.data.LumoraDatabase
import com.example.data.MediaStorageRepository
import com.example.data.SettingsRepository
import com.example.processing.KotlinLumoraProcessingEngine
import com.example.processing.LiveFrameAnalyzer
import com.example.processing.LumoraProcessingEngine
import com.example.processing.MultiFrameSuperResEngine
import com.example.processing.OnnxSuperResInference

class LumoraAppContainer(context: Context) {
    private val appContext = context.applicationContext

    val processingEngine: LumoraProcessingEngine = KotlinLumoraProcessingEngine()
    val multiFrameSuperResEngine: MultiFrameSuperResEngine = MultiFrameSuperResEngine()
    val onnxSuperResInference: OnnxSuperResInference = OnnxSuperResInference(appContext)
    val liveFrameAnalyzer: LiveFrameAnalyzer = LiveFrameAnalyzer(processingEngine, multiFrameSuperResEngine)
    val capabilityManager: DeviceCapabilityManager = DeviceCapabilityManager(appContext)
    val levelSensor: OrientationLevelSensor = OrientationLevelSensor(appContext)
    val database: LumoraDatabase = LumoraDatabase.getInstance(appContext)
    val profileRepository: CustomProfileRepository = CustomProfileRepository(database.lumoraDao())
    val settingsRepository: SettingsRepository = SettingsRepository(appContext)
    val mediaRepository: MediaStorageRepository = MediaStorageRepository(
        context = appContext,
        dao = database.lumoraDao(),
        engine = processingEngine,
        multiFrameEngine = multiFrameSuperResEngine,
        onnxInference = onnxSuperResInference
    )
    val cameraController: LumoraCameraController = LumoraCameraController(
        context = appContext,
        frameAnalyzer = liveFrameAnalyzer
    )
}
