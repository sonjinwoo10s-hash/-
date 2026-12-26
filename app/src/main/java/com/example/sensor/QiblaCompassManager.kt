package com.example.sensor

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

enum class QiblaSensorSource(val arabicLabel: String) {
    ROTATION_VECTOR("مستشعر الدوران الذكي"),
    ACCEL_MAGNETOMETER("مقياس التسارع والمغناطيسية"),
    UNAVAILABLE("غير متوفر على هذا الجهاز")
}

data class QiblaSensorState(
    val azimuthDeg: Float = 0f,
    val magneticDeclinationDeg: Float = 0f,
    val accuracy: Int = SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM,
    val sensorSource: QiblaSensorSource = QiblaSensorSource.UNAVAILABLE,
    val isHardwareAvailable: Boolean = false,
    val isRunning: Boolean = false
) {
    val isInterferenceDetected: Boolean
        get() = isHardwareAvailable && isRunning && (
            accuracy == SensorManager.SENSOR_STATUS_UNRELIABLE ||
                accuracy == SensorManager.SENSOR_STATUS_ACCURACY_LOW
            )

    val accuracyLabelArabic: String
        get() = when (accuracy) {
            SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> "دقة عالية"
            SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> "دقة متوسطة"
            SensorManager.SENSOR_STATUS_ACCURACY_LOW -> "دقة منخفضة — حرّك الهاتف على شكل ∞"
            else -> "تشويش مغناطيسي — ابتعد عن المعادن"
        }
}

object QiblaMath {
    private const val KAABA_LAT = 21.422487
    private const val KAABA_LNG = 39.826206

    fun calculateQiblaBearing(lat: Double, lng: Double): Float {
        val phi1 = Math.toRadians(lat)
        val phi2 = Math.toRadians(KAABA_LAT)
        val deltaLambda = Math.toRadians(KAABA_LNG - lng)
        val y = sin(deltaLambda)
        val x = cos(phi1) * tan(phi2) - sin(phi1) * cos(deltaLambda)
        val deg = Math.toDegrees(atan2(y, x))
        return normalizeDegrees(deg.toFloat())
    }

    fun calculateDistanceKm(lat: Double, lng: Double): Int {
        val earthRadiusKm = 6371.0
        val dLat = Math.toRadians(KAABA_LAT - lat)
        val dLon = Math.toRadians(KAABA_LNG - lng)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat)) * cos(Math.toRadians(KAABA_LAT)) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return (earthRadiusKm * c).roundToInt()
    }

    fun normalizeDegrees(deg: Float): Float = ((deg % 360f) + 360f) % 360f

    /**
     * Computes shortest signed angular delta from [currentDeg] to [targetDeg] in range [-180, 180].
     */
    fun shortestAngleDelta(currentDeg: Float, targetDeg: Float): Float {
        val diff = normalizeDegrees(targetDeg - currentDeg)
        return if (diff > 180f) diff - 360f else diff
    }

    /**
     * Smooths circular compass angles cleanly across the 0° / 360° boundary.
     */
    fun smoothAzimuth(previousDeg: Float, newDeg: Float, alpha: Float = 0.22f): Float {
        val delta = shortestAngleDelta(previousDeg, newDeg)
        return normalizeDegrees(previousDeg + delta * alpha.coerceIn(0.05f, 1f))
    }

    fun isAlignedToQibla(headingDeg: Float, qiblaBearingDeg: Float, toleranceDeg: Float = 6f): Boolean {
        return abs(shortestAngleDelta(headingDeg, qiblaBearingDeg)) <= toleranceDeg
    }
}

class QiblaCompassSensor(
    context: Context,
    private val onAzimuthChanged: (Float) -> Unit,
    private val onStateChanged: ((QiblaSensorState) -> Unit)? = null
) : SensorEventListener {

    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val displayManager = appContext.getSystemService(DisplayManager::class.java)

    private val rotationVectorSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val accelerometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val magnetometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

    private val gravity = FloatArray(3)
    private val geomagnetic = FloatArray(3)
    private val rotationMatrix = FloatArray(9)
    private val remappedMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)

    private var hasGravity = false
    private var hasMagnetic = false
    private var smoothedAzimuth: Float? = null
    private var magneticDeclinationDeg: Float = 0f
    private var currentAccuracy: Int = SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM
    private var running: Boolean = false

    val sensorSource: QiblaSensorSource = when {
        rotationVectorSensor != null -> QiblaSensorSource.ROTATION_VECTOR
        accelerometer != null && magnetometer != null -> QiblaSensorSource.ACCEL_MAGNETOMETER
        else -> QiblaSensorSource.UNAVAILABLE
    }

    val isAvailable: Boolean
        get() = sensorSource != QiblaSensorSource.UNAVAILABLE

    fun updateLocation(latitude: Double, longitude: Double, altitudeMeters: Double = 0.0) {
        magneticDeclinationDeg = runCatching {
            GeomagneticField(
                latitude.toFloat(),
                longitude.toFloat(),
                altitudeMeters.toFloat(),
                System.currentTimeMillis()
            ).declination
        }.getOrDefault(0f)
        emitState()
    }

    fun start(): Boolean {
        if (!isAvailable) {
            running = false
            emitState()
            return false
        }
        val started = if (rotationVectorSensor != null) {
            sensorManager.registerListener(this, rotationVectorSensor, SensorManager.SENSOR_DELAY_UI)
        } else {
            val ok1 = sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI)
            val ok2 = sensorManager.registerListener(this, magnetometer, SensorManager.SENSOR_DELAY_UI)
            ok1 && ok2
        }
        running = started
        emitState()
        return started
    }

    fun stop() {
        sensorManager.unregisterListener(this)
        running = false
        emitState()
    }

    private fun readDisplayRotation(): Int {
        return displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
    }

    private fun computeTrueAzimuthFromRotationMatrix(rawMatrix: FloatArray): Float {
        val (axisX, axisY) = when (readDisplayRotation()) {
            Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
            Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
            Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
            else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
        }
        SensorManager.remapCoordinateSystem(rawMatrix, axisX, axisY, remappedMatrix)
        SensorManager.getOrientation(remappedMatrix, orientationAngles)
        val magneticAzimuth = QiblaMath.normalizeDegrees(Math.toDegrees(orientationAngles[0].toDouble()).toFloat())
        return QiblaMath.normalizeDegrees(magneticAzimuth + magneticDeclinationDeg)
    }

    private fun dispatchAzimuth(rawTrueAzimuth: Float) {
        val prev = smoothedAzimuth
        val next = if (prev == null) rawTrueAzimuth else QiblaMath.smoothAzimuth(prev, rawTrueAzimuth, alpha = 0.22f)
        smoothedAzimuth = next
        onAzimuthChanged(next)
        emitState()
    }

    private fun emitState() {
        onStateChanged?.invoke(
            QiblaSensorState(
                azimuthDeg = smoothedAzimuth ?: 0f,
                magneticDeclinationDeg = magneticDeclinationDeg,
                accuracy = currentAccuracy,
                sensorSource = sensorSource,
                isHardwareAvailable = isAvailable,
                isRunning = running
            )
        )
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_ROTATION_VECTOR -> {
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                dispatchAzimuth(computeTrueAzimuthFromRotationMatrix(rotationMatrix))
            }
            Sensor.TYPE_ACCELEROMETER -> {
                val alpha = 0.85f
                gravity[0] = alpha * gravity[0] + (1 - alpha) * event.values[0]
                gravity[1] = alpha * gravity[1] + (1 - alpha) * event.values[1]
                gravity[2] = alpha * gravity[2] + (1 - alpha) * event.values[2]
                hasGravity = true
                emitFromAccelMag()
            }
            Sensor.TYPE_MAGNETIC_FIELD -> {
                val alpha = 0.85f
                geomagnetic[0] = alpha * geomagnetic[0] + (1 - alpha) * event.values[0]
                geomagnetic[1] = alpha * geomagnetic[1] + (1 - alpha) * event.values[1]
                geomagnetic[2] = alpha * geomagnetic[2] + (1 - alpha) * event.values[2]
                hasMagnetic = true
                emitFromAccelMag()
            }
        }
    }

    private fun emitFromAccelMag() {
        if (!hasGravity || !hasMagnetic) return
        if (SensorManager.getRotationMatrix(rotationMatrix, null, gravity, geomagnetic)) {
            dispatchAzimuth(computeTrueAzimuthFromRotationMatrix(rotationMatrix))
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        if (sensor == null) return
        if (sensor.type == Sensor.TYPE_ROTATION_VECTOR || sensor.type == Sensor.TYPE_MAGNETIC_FIELD) {
            currentAccuracy = accuracy
            emitState()
        }
    }
}
