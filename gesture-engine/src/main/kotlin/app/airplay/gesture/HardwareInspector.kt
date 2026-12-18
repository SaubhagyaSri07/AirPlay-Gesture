package app.airplay.gesture

import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager

data class SensorInfo(val label: String, val present: Boolean, val detail: String)

data class HardwareReport(
    val proximity: SensorInfo,
    val light: SensorInfo,
    val frontCamera: SensorInfo,
    val accelerometer: SensorInfo,
    val gyroscope: SensorInfo,
) {
    fun has(sensor: CoverSensor) = when (sensor) {
        CoverSensor.PROXIMITY -> proximity.present
        CoverSensor.LIGHT -> light.present
    }

    val canDetectCovers get() = proximity.present || light.present

    val all get() = listOf(proximity, light, frontCamera, accelerometer, gyroscope)
}

class HardwareInspector(private val context: Context) {
    private val sensors = context.getSystemService(SensorManager::class.java)

    fun inspect() = HardwareReport(
        proximity = sensor("Proximity sensor", coverSensor(sensors, CoverSensor.PROXIMITY)) {
            "${it.name}, range ${it.maximumRange} cm, ${wake(it)}"
        },
        light = sensor("Light sensor", coverSensor(sensors, CoverSensor.LIGHT)) { "${it.name}, ${wake(it)}" },
        frontCamera = context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FRONT).let {
            SensorInfo("Front camera", it, if (it) "Available for camera gestures (coming later)" else "Not found")
        },
        accelerometer = sensor("Accelerometer", sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)) { it.name },
        gyroscope = sensor("Gyroscope", sensors.getDefaultSensor(Sensor.TYPE_GYROSCOPE)) { it.name },
    )

    private fun wake(sensor: Sensor) =
        if (sensor.isWakeUpSensor) "can wake the phone" else "may pause when the screen is off"

    private fun sensor(label: String, sensor: Sensor?, describe: (Sensor) -> String) =
        SensorInfo(label, sensor != null, sensor?.let(describe) ?: "Not found")
}
