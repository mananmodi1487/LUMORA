package io.github.mananmodi1487.lumora.camera

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

data class LevelReading(
    val rollDegrees: Float = 0f,
    val pitchDegrees: Float = 0f,
    val isLevel: Boolean = true,
    val stabilityScore: Float = 1f,
    val isSteady: Boolean = true,
    val hasSensor: Boolean = false
)

class OrientationLevelSensor(context: Context) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val sensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
        ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val _reading = MutableStateFlow(LevelReading(hasSensor = sensor != null))
    val reading: StateFlow<LevelReading> = _reading.asStateFlow()

    private var smoothedRoll = 0f
    private var smoothedPitch = 0f
    private var prevAx = 0f
    private var prevAy = 0f
    private var prevAz = 0f
    private var hasPrev = false
    private var smoothedMotion = 0f

    fun start() {
        val activeSensor = sensor ?: return
        sensorManager?.registerListener(this, activeSensor, SensorManager.SENSOR_DELAY_UI)
    }

    fun stop() {
        sensorManager?.unregisterListener(this)
        hasPrev = false
    }

    override fun onSensorChanged(event: SensorEvent) {
        val ax = event.values[0]
        val ay = event.values[1]
        val az = event.values[2]

        val rawRoll = Math.toDegrees(atan2(ax.toDouble(), ay.toDouble())).toFloat()
        val norm = sqrt(ax * ax + ay * ay + az * az).coerceAtLeast(0.001f)
        val rawPitch = Math.toDegrees(atan2(az.toDouble(), norm.toDouble())).toFloat()

        val normalizedRoll = ((rawRoll + 45f) % 90f) - 45f
        smoothedRoll = smoothedRoll * 0.78f + normalizedRoll * 0.22f
        smoothedPitch = smoothedPitch * 0.78f + rawPitch * 0.22f

        if (hasPrev) {
            val delta = abs(ax - prevAx) + abs(ay - prevAy) + abs(az - prevAz)
            smoothedMotion = smoothedMotion * 0.80f + delta * 0.20f
        }
        prevAx = ax
        prevAy = ay
        prevAz = az
        hasPrev = true

        val stability = (1f - (smoothedMotion / 1.2f)).coerceIn(0f, 1f)

        _reading.value = LevelReading(
            rollDegrees = smoothedRoll,
            pitchDegrees = smoothedPitch,
            isLevel = abs(smoothedRoll) < 1.2f,
            stabilityScore = stability,
            isSteady = stability >= 0.72f,
            hasSensor = true
        )
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
