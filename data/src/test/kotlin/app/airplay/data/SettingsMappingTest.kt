package app.airplay.data

import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import app.airplay.camera.HandGesture
import app.airplay.gesture.CoverSensor
import app.airplay.gesture.ProximityGesture
import app.airplay.media.MediaCommand
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsMappingTest {
    @Test fun `empty storage gives the defaults`() =
        assertEquals(GestureSettings(), emptyPreferences().toSettings())

    @Test fun `every field survives a round trip`() {
        val changed = GestureSettings(
            enabled = true,
            coverEnabled = false,
            cameraEnabled = true,
            cameraCare = CameraCare.CAREFUL,
            sensor = CoverSensor.LIGHT,
            handActions = GestureSettings.DEFAULT_HAND_ACTIONS + (HandGesture.FIST to MediaCommand.NONE),
            pace = GesturePace.QUICK,
            cooldownMs = 1_500,
            requireFaceUp = false,
            vibrate = false,
            theme = AppTheme.SAME_AS_PHONE,
            thresholdCm = 3.5f,
            targetPackage = "com.example.player",
            actions = mapOf(
                ProximityGesture.SINGLE to MediaCommand.MUTE,
                ProximityGesture.DOUBLE to MediaCommand.NONE,
                ProximityGesture.TRIPLE to MediaCommand.VOLUME_UP,
            ),
        )
        assertEquals(changed, changed.toPreferences().toSettings())
    }

    @Test fun `unknown stored names fall back`() {
        val stored = preferencesOf(
            stringPreferencesKey("pace") to "WARP",
            stringPreferencesKey("action_SINGLE") to "TELEPORT",
        )
        assertEquals(GestureSettings(), stored.toSettings())
    }

    @Test fun `settings reach the detector`() {
        val config = GestureSettings(pace = GesturePace.RELAXED, cooldownMs = 400, thresholdCm = 2f).detectorConfig()
        assertEquals(1_100L, config.timing.windowMs)
        assertEquals(400L, config.timing.cooldownMs)
        assertEquals(2f, config.threshold?.thresholdCm)
    }
}
