package app.airplay

import android.app.Application
import app.airplay.data.LibraryRepository
import app.airplay.data.SettingsRepository
import app.airplay.media.MediaCommander
import app.airplay.media.MediaSessions

class AirplayApp : Application() {
    val settings by lazy { SettingsRepository(this) }
    val library by lazy { LibraryRepository(this) }
    val sessions by lazy { MediaSessions(this) }
    val commander by lazy { MediaCommander(this, sessions) }
}
