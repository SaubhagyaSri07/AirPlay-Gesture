package app.airplay

import app.airplay.data.GestureSettings
import app.airplay.gesture.CoverSensor
import app.airplay.gesture.HardwareReport

/** Switches to the other sensor on phones that lack the chosen one. */
fun GestureSettings.usableOn(hardware: HardwareReport): GestureSettings =
    if (hardware.has(sensor)) this
    else copy(sensor = CoverSensor.entries.firstOrNull(hardware::has) ?: sensor)
