package app.airplay

import android.os.SystemClock
import android.view.MotionEvent

/**
 * A finger on the screen is also a hand above the sensors: sliding a page down looks like
 * "volume down" to the camera and like a cover to the light sensor. So gestures rest while
 * AIRPLAY is being touched and shortly after. Touches in other apps cannot be seen.
 */
object TouchGuard {
    private var touching = false
    private var lastTouchMs = Long.MIN_VALUE / 2

    /** True while the hand above the phone is busy with the screen. */
    val active get() = touching || SystemClock.elapsedRealtime() - lastTouchMs < LINGER_MS

    fun onTouch(event: MotionEvent) {
        touching = event.actionMasked != MotionEvent.ACTION_UP && event.actionMasked != MotionEvent.ACTION_CANCEL
        lastTouchMs = SystemClock.elapsedRealtime()
    }

    /** Call when the screen goes away, because the end of a touch may never arrive. */
    fun clear() {
        touching = false
    }

    /** Time for the hand to leave, plus the wait for a second cover. */
    private const val LINGER_MS = 1_500L
}
