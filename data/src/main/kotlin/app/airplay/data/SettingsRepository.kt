package app.airplay.data

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.airplay.camera.HandGesture
import app.airplay.gesture.ProximityGesture
import app.airplay.media.MediaCommand
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.store by preferencesDataStore(
    name = "gesture_settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

class SettingsRepository(private val context: Context) {
    val settings: Flow<GestureSettings> = context.store.data.map { it.toSettings() }

    suspend fun update(change: (GestureSettings) -> GestureSettings) {
        context.store.edit { prefs ->
            val updated = change(prefs.toSettings()).toPreferences()
            prefs.clear()
            prefs.plusAssign(updated)
        }
    }
}

private val ENABLED = booleanPreferencesKey("enabled")
private val PACE = stringPreferencesKey("pace")
private val COVER_ENABLED = booleanPreferencesKey("cover_enabled")
private val CAMERA_ENABLED = booleanPreferencesKey("camera_enabled")
private val CAMERA_CARE = stringPreferencesKey("camera_care")
private val SENSOR = stringPreferencesKey("sensor")
private val COOLDOWN = longPreferencesKey("cooldown_ms")
private val FACE_UP = booleanPreferencesKey("require_face_up")
private val VIBRATE = booleanPreferencesKey("vibrate")
private val THEME = stringPreferencesKey("theme")
private val THRESHOLD = floatPreferencesKey("threshold_cm")
private val TARGET = stringPreferencesKey("target_package")
private fun actionKey(gesture: ProximityGesture) = stringPreferencesKey("action_${gesture.name}")
private fun handKey(gesture: HandGesture) = stringPreferencesKey("hand_${gesture.name}")

internal fun Preferences.toSettings(): GestureSettings {
    val default = GestureSettings()
    return GestureSettings(
        enabled = this[ENABLED] ?: default.enabled,
        coverEnabled = this[COVER_ENABLED] ?: default.coverEnabled,
        cameraEnabled = this[CAMERA_ENABLED] ?: default.cameraEnabled,
        cameraCare = enumOr(this[CAMERA_CARE], default.cameraCare),
        sensor = enumOr(this[SENSOR], default.sensor),
        pace = enumOr(this[PACE], default.pace),
        cooldownMs = this[COOLDOWN] ?: default.cooldownMs,
        requireFaceUp = this[FACE_UP] ?: default.requireFaceUp,
        vibrate = this[VIBRATE] ?: default.vibrate,
        theme = enumOr(this[THEME], default.theme),
        thresholdCm = this[THRESHOLD],
        targetPackage = this[TARGET],
        actions = ProximityGesture.entries.associateWith {
            enumOr(this[actionKey(it)], default.commandFor(it))
        },
        handActions = HandGesture.entries.associateWith {
            enumOr(this[handKey(it)], default.commandFor(it))
        },
    )
}

internal fun GestureSettings.toPreferences(): Preferences = mutablePreferencesOf().also { prefs ->
    prefs[ENABLED] = enabled
    prefs[COVER_ENABLED] = coverEnabled
    prefs[CAMERA_ENABLED] = cameraEnabled
    prefs[CAMERA_CARE] = cameraCare.name
    prefs[SENSOR] = sensor.name
    prefs[PACE] = pace.name
    prefs[COOLDOWN] = cooldownMs
    prefs[FACE_UP] = requireFaceUp
    prefs[VIBRATE] = vibrate
    prefs[THEME] = theme.name
    thresholdCm?.let { prefs[THRESHOLD] = it }
    targetPackage?.let { prefs[TARGET] = it }
    actions.forEach { (gesture, command) -> prefs[actionKey(gesture)] = command.name }
    handActions.forEach { (gesture, command) -> prefs[handKey(gesture)] = command.name }
}

/** Unknown names, for example from a newer version, fall back instead of crashing. */
private inline fun <reified T : Enum<T>> enumOr(name: String?, fallback: T): T =
    enumValues<T>().firstOrNull { it.name == name } ?: fallback
