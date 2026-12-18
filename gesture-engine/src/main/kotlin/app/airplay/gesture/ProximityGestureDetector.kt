package app.airplay.gesture

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.PowerManager
import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

data class DetectorConfig(
    val sensor: CoverSensor,
    val timing: CoverTiming,
    /** For the proximity sensor. Null uses its default. */
    val threshold: NearThreshold?,
    /** Reject gestures unless the phone lies still and face up. */
    val requireFaceUp: Boolean,
)

sealed interface DetectorEvent {
    /** [value] is in cm or lux. [tooDark] means the light sensor cannot see a hand. */
    data class Reading(val value: Float, val near: Boolean, val tooDark: Boolean = false) : DetectorEvent
    data class Detected(val gesture: ProximityGesture) : DetectorEvent
    data class Rejected(val gesture: ProximityGesture, val posture: Posture) : DetectorEvent
    data object SensorFailed : DetectorEvent
}

/**
 * Connects the sensors to [CoverCounter] and [PostureGuard].
 * [scope] must use a single-threaded dispatcher such as Main, and so must every call.
 */
class ProximityGestureDetector(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onEvent: (DetectorEvent) -> Unit,
) {
    private val sensors = context.getSystemService(SensorManager::class.java)
    private val accelerometer = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val wakeLock = context.getSystemService(PowerManager::class.java)
        .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "airplay:gesture")
        .apply { setReferenceCounted(false) }

    private val counter = CoverCounter()
    private val guard = PostureGuard()
    private var config: DetectorConfig? = null
    private var readings: Job? = null
    private var timer: Job? = null
    private var postureStop: Job? = null
    private var postureListening = false
    private var wasNear = false

    private val postureListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) =
            guard.onAcceleration(event.values[0], event.values[1], event.values[2])
        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    /** Starts, or applies a new configuration to a running detector. */
    fun start(newConfig: DetectorConfig) {
        if (newConfig == config && readings?.isActive == true) return
        stop()
        config = newConfig
        counter.timing = newConfig.timing
        val source = CoverSensorSource(context, newConfig.sensor)
        val threshold = newConfig.threshold ?: NearThreshold.default(source.maxRange)
        val light = LightCoverClassifier()
        readings = scope.launch {
            source.readings()
                .catch { onEvent(DetectorEvent.SensorFailed) }
                .collect { value ->
                    if (newConfig.sensor == CoverSensor.PROXIMITY) {
                        onReading(value, threshold.isNear(value))
                    } else {
                        light.onReading(value, SystemClock.elapsedRealtime())
                            .forEach { onReading(value, it, light.tooDark) }
                    }
                }
        }
    }

    fun stop() {
        readings?.cancel()
        timer?.cancel()
        stopPosture()
        counter.reset()
        wasNear = false
        config = null
        if (wakeLock.isHeld) wakeLock.release()
    }

    private fun onReading(value: Float, near: Boolean, tooDark: Boolean = false) {
        onEvent(DetectorEvent.Reading(value, near, tooDark))
        if (near && !wasNear) {
            // With the screen off the CPU could sleep before the counting window closes.
            wakeLock.acquire(WAKE_MS)
            startPosture()
        }
        wasNear = near
        counter.onReading(near, SystemClock.elapsedRealtime())?.let(::finish)
        scheduleTimeout()
    }

    private fun scheduleTimeout() {
        timer?.cancel()
        val deadline = counter.deadlineMs ?: return
        timer = scope.launch {
            delay((deadline - SystemClock.elapsedRealtime()).coerceAtLeast(0))
            counter.onTimeout(SystemClock.elapsedRealtime())?.let(::finish)
            // delay() can return a millisecond early.
            if (counter.deadlineMs != null) scheduleTimeout()
        }
    }

    private fun finish(gesture: ProximityGesture) {
        val posture = guard.posture()
        stopPosture()
        // UNKNOWN passes: a phone without an accelerometer must still work.
        val blocked = config?.requireFaceUp == true &&
            (posture == Posture.NOT_FACE_UP || posture == Posture.MOVING)
        onEvent(if (blocked) DetectorEvent.Rejected(gesture, posture) else DetectorEvent.Detected(gesture))
    }

    private fun startPosture() {
        if (config?.requireFaceUp != true || accelerometer == null) return
        postureStop?.cancel()
        // A long cover never becomes a gesture, so do not keep the accelerometer running.
        postureStop = scope.launch { delay(WAKE_MS); stopPosture() }
        if (postureListening) return
        guard.reset()
        postureListening = sensors.registerListener(postureListener, accelerometer, POSTURE_PERIOD_US)
    }

    private fun stopPosture() {
        postureStop?.cancel()
        if (postureListening) sensors.unregisterListener(postureListener)
        postureListening = false
    }

    private companion object {
        const val WAKE_MS = 3_000L
        const val POSTURE_PERIOD_US = 40_000
    }
}
