package app.airplay.media

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Test

class MediaCommandTest {
    @Test fun `only transport commands use media keys`() {
        assertEquals(
            mapOf(
                MediaCommand.PLAY_PAUSE to KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                MediaCommand.NEXT to KeyEvent.KEYCODE_MEDIA_NEXT,
                MediaCommand.PREVIOUS to KeyEvent.KEYCODE_MEDIA_PREVIOUS,
            ),
            MediaCommand.entries.mapNotNull { c -> c.keyCode()?.let { c to it } }.toMap(),
        )
    }
}
