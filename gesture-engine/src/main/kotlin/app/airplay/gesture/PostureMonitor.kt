package app.airplay.gesture

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager

/** Knows how the phone lies at any moment, for as long as it runs. Use it from the main thread. */
class PostureMonitor(context: Context) {
    private val sensors = context.getSystemService(SensorManager::class.java)
    private val recent = ArrayDeque<FloatArray>()
    private var running = false

    private val listener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            recent += event.values.copyOf(3)
            if (recent.size > SAMPLES) recent.removeFirst()
        }
        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    /** [Posture.UNKNOWN] on a phone without an accelerometer. */
    fun posture(): Posture =
        PostureGuard().apply { recent.forEach { (x, y, z) -> onAcceleration(x, y, z) } }.posture()

    fun start() {
        if (running) return
        val accelerometer = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
        running = sensors.registerListener(listener, accelerometer, PERIOD_US)
    }

    fun stop() {
        if (running) sensors.unregisterListener(listener)
        running = false
        recent.clear()
    }

    private companion object {
        const val PERIOD_US = 100_000
        const val SAMPLES = 10
    }
}
