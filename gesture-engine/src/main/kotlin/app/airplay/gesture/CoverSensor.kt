package app.airplay.gesture

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow

/** The sensor that notices a hand. */
enum class CoverSensor { PROXIMITY, LIGHT }

/** Raw readings: cm for [CoverSensor.PROXIMITY], lux for [CoverSensor.LIGHT]. Both report only changes. */
class CoverSensorSource(context: Context, kind: CoverSensor) {
    private val manager = context.getSystemService(SensorManager::class.java)
    private val sensor = coverSensor(manager, kind)

    val available get() = sensor != null
    val maxRange get() = sensor?.maximumRange ?: 0f

    fun readings(): Flow<Float> = callbackFlow {
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                trySend(event.values[0])
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        val registered = sensor != null &&
            manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_FASTEST, 0)
        if (!registered) close(IllegalStateException("Sensor unavailable"))
        awaitClose { manager.unregisterListener(listener) }
    }.buffer(Channel.UNLIMITED)
}

/** Prefers the wake-up variant, which keeps delivering while the screen is off. */
internal fun coverSensor(manager: SensorManager, kind: CoverSensor): Sensor? {
    val type = when (kind) {
        CoverSensor.PROXIMITY -> Sensor.TYPE_PROXIMITY
        CoverSensor.LIGHT -> Sensor.TYPE_LIGHT
    }
    return manager.getDefaultSensor(type, true) ?: manager.getDefaultSensor(type)
}
