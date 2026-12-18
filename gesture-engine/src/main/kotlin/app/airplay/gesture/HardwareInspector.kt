package app.airplay.gesture

import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager

data class SensorInfo(val label: String, val present: Boolean, val detail: String)

data class HardwareReport(
    val proximity: SensorInfo,
    val frontCamera: SensorInfo,
    val accelerometer: SensorInfo,
    val gyroscope: SensorInfo,
) {
    val all get() = listOf(proximity, frontCamera, accelerometer, gyroscope)
}

class HardwareInspector(private val context: Context) {
    private val sensors = context.getSystemService(SensorManager::class.java)

    fun inspect() = HardwareReport(
        proximity = sensor("Proximity sensor", proximitySensor(sensors)) {
            val wake = if (it.isWakeUpSensor) "can wake the phone" else "may pause when the screen is off"
            "${it.name}, range ${it.maximumRange} cm, $wake"
        },
        frontCamera = context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FRONT).let {
            SensorInfo("Front camera", it, if (it) "Available for camera gestures (coming later)" else "Not found")
        },
        accelerometer = sensor("Accelerometer", sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)) { it.name },
        gyroscope = sensor("Gyroscope", sensors.getDefaultSensor(Sensor.TYPE_GYROSCOPE)) { it.name },
    )

    private fun sensor(label: String, sensor: Sensor?, describe: (Sensor) -> String) =
        SensorInfo(label, sensor != null, sensor?.let(describe) ?: "Not found")
}

/** Prefers the wake-up variant, which keeps delivering while the screen is off. */
internal fun proximitySensor(manager: SensorManager): Sensor? =
    manager.getDefaultSensor(Sensor.TYPE_PROXIMITY, true) ?: manager.getDefaultSensor(Sensor.TYPE_PROXIMITY)
