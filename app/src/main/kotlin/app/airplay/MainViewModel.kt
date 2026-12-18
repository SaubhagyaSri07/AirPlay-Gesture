package app.airplay

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.airplay.data.GestureSettings
import app.airplay.gesture.CalibrationResult
import app.airplay.gesture.CalibrationSamples
import app.airplay.gesture.Calibrator
import app.airplay.gesture.CoverSensor
import app.airplay.gesture.CoverSensorSource
import app.airplay.gesture.HardwareInspector
import app.airplay.media.MediaCommand
import app.airplay.media.CommandResult
import app.airplay.media.chooseSession
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface CalibrationState {
    data object Idle : CalibrationState
    data object KeepClear : CalibrationState
    data object Cover : CalibrationState
    data class Finished(val result: CalibrationResult) : CalibrationState
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as AirplayApp

    val hardware = HardwareInspector(app).inspect()
    val status = GestureStatusHolder.status
    val settings = app.settings.settings.map { it.usableOn(hardware) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GestureSettings())

    /** Null until it has been read, so that the app never starts in the wrong colours. */
    val theme = app.settings.settings.map { it.theme }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Android offers no callback for this, so it is checked while a screen shows it. */
    val musicActive = flow {
        while (true) {
            emit(app.commander.isMusicActive)
            delay(1_000)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), false)

    /** Bumped when the user may have changed notification access in system settings. */
    private val accessCheck = MutableStateFlow(0)

    /** Media sessions of other apps, watched only while the app is on screen. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val sessions = accessCheck.flatMapLatest { app.sessions.observe() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), app.sessions.state())

    /** The session gestures control right now. */
    val target = combine(sessions, settings) { state, settings ->
        state.sessions?.let { chooseSession(it, settings.targetPackage) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)

    val accessComponent get() = app.sessions.accessComponent

    /** Feedback for the on-screen buttons. */
    private val lastResult = MutableStateFlow<Pair<MediaCommand, CommandResult>?>(null)
    val buttonResult = lastResult.asStateFlow()

    private val calibrationState = MutableStateFlow<CalibrationState>(CalibrationState.Idle)
    val calibration = calibrationState.asStateFlow()
    private var calibrating: Job? = null

    fun setEnabled(on: Boolean) {
        viewModelScope.launch {
            app.settings.update { it.copy(enabled = on) } // The running service stops itself when off.
            if (on) GestureService.start(app)
        }
    }

    fun restoreService() {
        viewModelScope.launch {
            // Also while it runs: the camera may have been waiting for the app to be on screen.
            if (app.settings.settings.first().enabled) GestureService.start(app)
        }
    }

    fun change(change: (GestureSettings) -> GestureSettings) {
        viewModelScope.launch { app.settings.update(change) }
    }

    fun appName(packageName: String) = app.sessions.appName(packageName)

    fun checkAccess() = accessCheck.update { it + 1 }

    fun run(command: MediaCommand) {
        viewModelScope.launch {
            val pinned = app.settings.settings.first().targetPackage
            lastResult.value = command to app.commander.execute(command, pinned)
        }
    }

    /** The long cover it asks for is ignored by a running detector, so no music command fires. */
    fun calibrate() {
        calibrating?.cancel()
        calibrating = viewModelScope.launch {
            // Both sensors are watched at once, so a phone needs only one calibration.
            val latest = mutableMapOf<CoverSensor, Float>()
            val readers = CoverSensor.entries.map { sensor ->
                launch { CoverSensorSource(app, sensor).readings().catch { }.collect { latest[sensor] = it } }
            }
            suspend fun sample(): Map<CoverSensor, List<Float>> {
                delay(1_500) // Time to read the instruction and move.
                val samples = CoverSensor.entries.associateWith { mutableListOf<Float>() }
                repeat(20) {
                    latest.forEach { (sensor, value) -> samples.getValue(sensor) += value }
                    delay(100)
                }
                return samples
            }
            calibrationState.value = CalibrationState.KeepClear
            val clear = sample()
            calibrationState.value = CalibrationState.Cover
            val covered = sample()
            readers.forEach { it.cancel() }
            fun of(sensor: CoverSensor) = CalibrationSamples(clear.getValue(sensor), covered.getValue(sensor))
            val result = Calibrator.calibrate(of(CoverSensor.PROXIMITY), of(CoverSensor.LIGHT))
            when (result) {
                is CalibrationResult.Proximity -> app.settings.update {
                    it.copy(sensor = CoverSensor.PROXIMITY, thresholdCm = result.threshold.thresholdCm)
                }
                is CalibrationResult.Light -> app.settings.update { it.copy(sensor = CoverSensor.LIGHT) }
                CalibrationResult.TooDark, CalibrationResult.NotNoticed -> Unit
            }
            calibrationState.value = CalibrationState.Finished(result)
        }
    }

    fun cancelCalibration() {
        calibrating?.cancel()
        calibrationState.value = CalibrationState.Idle
    }
}
