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

/** Raw proximity distances in cm. The sensor reports only changes, so this costs almost nothing. */
class ProximitySource(context: Context) {
    private val manager = context.getSystemService(SensorManager::class.java)
    private val sensor = proximitySensor(manager)

    val available get() = sensor != null
    val maxRangeCm get() = sensor?.maximumRange ?: 0f

    fun distances(): Flow<Float> = callbackFlow {
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                trySend(event.values[0])
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        val registered = sensor != null &&
            manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_FASTEST, 0)
        if (!registered) close(IllegalStateException("Proximity sensor unavailable"))
        awaitClose { manager.unregisterListener(listener) }
    }.buffer(Channel.UNLIMITED)
}
