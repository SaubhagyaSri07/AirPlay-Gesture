package app.airplay.camera

import android.content.Context
import android.graphics.Bitmap
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.gesturerecognizer.GestureRecognizer
import com.google.mediapipe.tasks.vision.gesturerecognizer.GestureRecognizerResult

/** Finds a hand and its pose in a picture with MediaPipe, entirely on the phone. */
internal class HandDetector(context: Context, private val minConfidence: Float) : AutoCloseable {
    private val recognizer = GestureRecognizer.createFromOptions(
        context,
        GestureRecognizer.GestureRecognizerOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetPath("gesture_recognizer.task").build())
            .setRunningMode(RunningMode.VIDEO)
            .setNumHands(1)
            .setMinHandDetectionConfidence(minConfidence)
            .setMinHandPresenceConfidence(minConfidence)
            .setMinTrackingConfidence(minConfidence)
            .build(),
    )

    /** [upright] must look the way a mirror would: the user's right is on the right. Blocks. */
    fun detect(upright: Bitmap, timeMs: Long): HandSighting? =
        BitmapImageBuilder(upright).build().use { recognizer.recognizeForVideo(it, timeMs).toSighting() }

    private fun GestureRecognizerResult.toSighting(): HandSighting? {
        val points = landmarks().firstOrNull() ?: return null
        val palm = PALM_POINTS.map { points[it] }
        val pose = gestures().firstOrNull()?.firstOrNull()
        return HandSighting(
            x = palm.map { it.x() }.average().toFloat(),
            y = palm.map { it.y() }.average().toFloat(),
            pose = when {
                pose == null || pose.score() < minConfidence -> HandPose.OTHER
                pose.categoryName() == "Open_Palm" -> HandPose.PALM
                pose.categoryName() == "Closed_Fist" -> HandPose.FIST
                else -> HandPose.OTHER
            },
        )
    }

    override fun close() = recognizer.close()

    private companion object {
        /** Wrist and knuckles. Fingers would make the position jump when they bend. */
        val PALM_POINTS = listOf(0, 5, 9, 13, 17)
    }
}
