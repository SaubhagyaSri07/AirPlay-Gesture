package app.airplay

import app.airplay.camera.HandGesture
import app.airplay.camera.HandSighting
import app.airplay.gesture.Posture
import app.airplay.gesture.ProximityGesture
import app.airplay.media.CommandResult
import app.airplay.media.MediaCommand
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** A gesture from either engine. */
sealed interface MusicGesture {
    data class Cover(val gesture: ProximityGesture) : MusicGesture
    data class Hand(val gesture: HandGesture) : MusicGesture
}

data class GestureLogEntry(
    val id: Long,
    val gesture: MusicGesture,
    val command: MediaCommand,
    /** Null when the gesture was rejected. */
    val result: CommandResult?,
    /** Why the gesture was rejected. */
    val rejectedFor: Posture?,
)

data class GestureStatus(
    val running: Boolean = false,
    val near: Boolean = false,
    /** In cm or lux, depending on the sensor in use. */
    val reading: Float? = null,
    val tooDark: Boolean = false,
    val error: String? = null,
    val cameraOn: Boolean = false,
    val cameraProblem: String? = null,
    /** Where the camera sees a hand right now. */
    val hand: HandSighting? = null,
    val log: List<GestureLogEntry> = emptyList(),
)

/** Shared between the service and the screens, which live in the same process. */
object GestureStatusHolder {
    private val state = MutableStateFlow(GestureStatus())
    val status: StateFlow<GestureStatus> = state.asStateFlow()

    fun update(change: (GestureStatus) -> GestureStatus) = state.update(change)

    fun log(gesture: MusicGesture, command: MediaCommand, result: CommandResult?, rejectedFor: Posture?) =
        state.update {
            val id = (it.log.firstOrNull()?.id ?: 0) + 1
            it.copy(log = (listOf(GestureLogEntry(id, gesture, command, result, rejectedFor)) + it.log).take(20))
        }
}
