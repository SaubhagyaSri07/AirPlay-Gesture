package app.airplay.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.SystemClock
import android.util.Size
import android.view.Surface
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.lifecycle.LifecycleOwner
import java.util.concurrent.Executors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

data class HandCameraConfig(
    val motion: HandMotionConfig = HandMotionConfig(),
    /** How sure MediaPipe must be, from 0 to 1. */
    val minConfidence: Float = 0.6f,
)

sealed interface HandEvent {
    /** Null when no hand is visible. */
    data class Seen(val hand: HandSighting?) : HandEvent
    data class Detected(val gesture: HandGesture) : HandEvent
    data class Failed(val reason: Throwable) : HandEvent
}

/**
 * Watches for hand gestures with the front camera. Pictures are analysed in memory one at a time
 * and dropped; nothing is stored or sent. Call from the main thread; [onEvent] is called there too.
 */
class HandCamera(
    private val context: Context,
    private val owner: LifecycleOwner,
    private val scope: CoroutineScope,
    private val onEvent: (HandEvent) -> Unit,
) {
    private var config: HandCameraConfig? = null
    private var session: Session? = null
    private var starting: Job? = null

    val running get() = config != null

    /** Starts, or applies a new configuration to a running camera. Needs the camera permission. */
    fun start(newConfig: HandCameraConfig) {
        if (newConfig == config) return
        stop()
        config = newConfig
        starting = scope.launch {
            try {
                val provider = ProcessCameraProvider.awaitInstance(context)
                session = Session(provider, newConfig)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) { // Camera in use, forbidden or broken, or the model failed to load.
                stop()
                onEvent(HandEvent.Failed(e))
            }
        }
    }

    fun stop() {
        starting?.cancel()
        session?.close()
        session = null
        if (config != null) onEvent(HandEvent.Seen(null))
        config = null
    }

    private inner class Session(private val provider: ProcessCameraProvider, config: HandCameraConfig) {
        private val executor = Executors.newSingleThreadExecutor()
        private val recognizer = HandMotionRecognizer(config.motion)
        private var detector: HandDetector? = null
        private var lastRun = 0L
        private var lastSeen = 0L
        @Volatile private var closed = false

        private val analysis = ImageAnalysis.Builder()
            .setResolutionSelector(
                ResolutionSelector.Builder().setResolutionStrategy(
                    ResolutionStrategy(Size(640, 480), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER),
                ).build(),
            )
            // Fixed, so that "up" is always towards the top of the phone.
            .setTargetRotation(Surface.ROTATION_0)
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()

        init {
            analysis.setAnalyzer(executor) { image -> image.use { analyse(it, config.minConfidence) } }
            provider.bindToLifecycle(owner, CameraSelector.DEFAULT_FRONT_CAMERA, analysis)
        }

        private fun analyse(image: ImageProxy, minConfidence: Float) {
            val now = SystemClock.elapsedRealtime()
            // Look less often until a hand shows up.
            val pause = if (now - lastSeen < ALERT_MS) ACTIVE_PAUSE_MS else IDLE_PAUSE_MS
            if (closed || now - lastRun < pause) return
            lastRun = now
            try {
                val hand = (detector ?: HandDetector(context, minConfidence).also { detector = it })
                    .detect(image.uprightMirrored(), now)
                if (hand != null) lastSeen = now
                val gesture = recognizer.onFrame(hand, now)
                report(HandEvent.Seen(hand))
                if (gesture != null) report(HandEvent.Detected(gesture))
            } catch (e: RuntimeException) { // MediaPipe reports its errors this way.
                fail(e)
            } catch (e: LinkageError) { // Its native library or classes could not be loaded.
                fail(e)
            }
        }

        private fun fail(reason: Throwable) {
            closed = true
            report(HandEvent.Failed(reason))
        }

        private fun report(event: HandEvent) {
            scope.launch { if (session === this@Session) onEvent(event) }
        }

        fun close() {
            closed = true
            analysis.clearAnalyzer()
            provider.unbind(analysis)
            // On its own thread, because a picture may still be in progress there.
            executor.execute { detector?.close() }
            executor.shutdown()
        }
    }

    private companion object {
        const val ALERT_MS = 2_000L
        const val ACTIVE_PAUSE_MS = 45L
        const val IDLE_PAUSE_MS = 95L
    }
}

/** Half size, which is plenty for a hand above the phone. */
private fun ImageProxy.uprightMirrored(): Bitmap {
    val matrix = Matrix().apply {
        postRotate(imageInfo.rotationDegrees.toFloat())
        postScale(-0.5f, 0.5f) // The front camera sees the user's right on its left.
    }
    return Bitmap.createBitmap(toBitmap(), 0, 0, width, height, matrix, true)
}
