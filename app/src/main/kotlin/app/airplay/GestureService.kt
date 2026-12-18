package app.airplay

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import app.airplay.data.GestureSettings
import app.airplay.camera.HandCamera
import app.airplay.camera.HandEvent
import app.airplay.gesture.DetectorEvent
import app.airplay.gesture.HardwareInspector
import app.airplay.gesture.Posture
import app.airplay.gesture.PostureMonitor
import app.airplay.gesture.ProximityGestureDetector
import app.airplay.media.CommandOutcome
import app.airplay.media.MediaCommand
import kotlinx.coroutines.launch

/** Keeps watching for gestures while other apps are open or the screen is off. */
class GestureService : LifecycleService() {
    private val app get() = application as AirplayApp
    private val hardware by lazy { HardwareInspector(this).inspect() }
    private lateinit var covers: ProximityGestureDetector
    private lateinit var camera: HandCamera
    private lateinit var posture: PostureMonitor
    private var settings: GestureSettings? = null
    private var lastCoverMs = 0L
    private var lastHandMs = 0L

    /** The camera needs a lot of power, so it rests with the screen. */
    private val screen = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = updateCamera()
    }

    override fun onCreate() {
        super.onCreate()
        covers = ProximityGestureDetector(this, lifecycleScope, ::onCoverEvent)
        camera = HandCamera(this, this, lifecycleScope, ::onHandEvent)
        posture = PostureMonitor(this)
        val changes = IntentFilter(Intent.ACTION_SCREEN_ON).apply { addAction(Intent.ACTION_SCREEN_OFF) }
        ContextCompat.registerReceiver(this, screen, changes, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (intent?.action == ACTION_STOP) {
            lifecycleScope.launch {
                app.settings.update { it.copy(enabled = false) }
                stopSelf()
            }
            return START_NOT_STICKY
        }
        if (!enterForeground(withCamera = camera.running)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!GestureStatusHolder.status.value.running) {
            GestureStatusHolder.update { it.copy(running = true, error = null) }
            lifecycleScope.launch { app.settings.settings.collect(::apply) }
        } else {
            updateCamera() // The app came to the front, which is when Android lets the camera start.
        }
        return START_STICKY
    }

    private fun apply(latest: GestureSettings) {
        settings = latest
        if (!latest.enabled) {
            stopSelf()
            return
        }
        val usable = latest.usableOn(hardware)
        if (latest.coverEnabled && hardware.canDetectCovers) {
            covers.start(usable.detectorConfig())
        } else {
            covers.stop()
            GestureStatusHolder.update { it.copy(near = false, reading = null, tooDark = false) }
        }
        updateCamera()
    }

    private fun updateCamera() {
        val current = settings ?: return
        val wanted = current.enabled && current.cameraEnabled && hardware.frontCamera.present
        val problem = when {
            !wanted -> null
            !canUseCamera() -> "Allow the camera in AIRPLAY's app info to use hand gestures."
            !getSystemService(PowerManager::class.java).isInteractive -> null
            enterForeground(withCamera = true) -> {
                camera.start(current.cameraConfig())
                if (current.requireFaceUp) posture.start() else posture.stop()
                GestureStatusHolder.update { it.copy(cameraOn = true, cameraProblem = null) }
                return
            }
            else -> OPEN_TO_RESUME
        }
        stopCamera()
        GestureStatusHolder.update { it.copy(cameraOn = false, cameraProblem = problem) }
    }

    private fun stopCamera() {
        camera.stop()
        posture.stop()
    }

    private fun canUseCamera() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    override fun onDestroy() {
        unregisterReceiver(screen)
        covers.stop()
        stopCamera()
        GestureStatusHolder.update { GestureStatus(error = it.error, log = it.log) }
        super.onDestroy()
    }

    private fun onCoverEvent(event: DetectorEvent) {
        when (event) {
            is DetectorEvent.Reading -> {
                if (BuildConfig.DEBUG) Log.d(TAG, "${if (event.near) "near" else "far"} ${event.value}")
                GestureStatusHolder.update { it.copy(near = event.near, reading = event.value, tooDark = event.tooDark) }
            }
            is DetectorEvent.Detected -> {
                if (TouchGuard.active) return
                val now = SystemClock.elapsedRealtime()
                // A hand making a camera gesture can also cover the sensor. The first to notice wins.
                if (now - lastHandMs < SAME_HAND_MS) return
                lastCoverMs = now
                perform(MusicGesture.Cover(event.gesture), settings?.commandFor(event.gesture))
            }
            is DetectorEvent.Rejected -> {
                if (TouchGuard.active) return
                Log.i(TAG, "${event.gesture} rejected: ${event.posture}")
                val command = settings?.commandFor(event.gesture) ?: return
                GestureStatusHolder.log(MusicGesture.Cover(event.gesture), command, null, event.posture)
            }
            DetectorEvent.SensorFailed -> {
                GestureStatusHolder.update { it.copy(error = "The sensor is not available. Choose the other one in Gestures.") }
                lifecycleScope.launch {
                    app.settings.update { if (it.cameraEnabled) it.copy(coverEnabled = false) else it.copy(enabled = false) }
                }
            }
        }
    }

    private fun onHandEvent(event: HandEvent) {
        when (event) {
            is HandEvent.Seen -> GestureStatusHolder.update { it.copy(hand = event.hand) }
            is HandEvent.Detected -> {
                val now = SystemClock.elapsedRealtime()
                if (TouchGuard.active || now - lastCoverMs < SAME_HAND_MS) return
                val gesture = MusicGesture.Hand(event.gesture)
                val command = settings?.commandFor(event.gesture) ?: return
                val lying = posture.posture()
                // UNKNOWN passes: the guard is off, or the phone has no accelerometer.
                if (lying == Posture.MOVING || lying == Posture.NOT_FACE_UP) {
                    Log.i(TAG, "$gesture rejected: $lying")
                    GestureStatusHolder.log(gesture, command, null, lying)
                    return
                }
                lastHandMs = now
                perform(gesture, command)
            }
            is HandEvent.Failed -> {
                Log.w(TAG, "Camera stopped", event.reason)
                stopCamera()
                GestureStatusHolder.update { it.copy(cameraOn = false, cameraProblem = OPEN_TO_RESUME) }
            }
        }
    }

    private fun perform(gesture: MusicGesture, command: MediaCommand?) {
        val current = settings ?: return
        if (command == null) return
        lifecycleScope.launch {
            val result = app.commander.execute(command, current.targetPackage)
            Log.i(TAG, "$gesture -> $command: ${result.outcome} ${result.appName.orEmpty()}")
            GestureStatusHolder.log(gesture, command, result, null)
            val acted = result.outcome == CommandOutcome.SENT || result.outcome == CommandOutcome.DONE
            if (current.vibrate && acted) {
                getSystemService(Vibrator::class.java)
                    ?.vibrate(VibrationEffect.createOneShot(25, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
    }

    private fun enterForeground(withCamera: Boolean): Boolean {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.channel_name), NotificationManager.IMPORTANCE_LOW),
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, GestureService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(getString(R.string.notification_text))
            .setContentIntent(open)
            .setOngoing(true)
            .setSilent(true)
            .addAction(0, getString(R.string.notification_stop), stop)
            .build()
        var type = 0
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            type = ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        }
        if (withCamera && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
        }
        return try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
            true
        } catch (e: IllegalStateException) {
            // Android 12+ can refuse when it restarts the service in the background.
            Log.w(TAG, "Could not enter the foreground", e)
            false
        } catch (e: SecurityException) {
            // Android 14+ lets the camera start only while the app is on screen.
            Log.w(TAG, "Camera not allowed now", e)
            false
        }
    }

    companion object {
        private const val TAG = "AirplayGesture"
        private const val OPEN_TO_RESUME = "The camera is not running. Open AIRPLAY to start it again."
        private const val SAME_HAND_MS = 1_500L
        private const val CHANNEL = "gestures"
        private const val NOTIFICATION_ID = 1
        private const val ACTION_STOP = "app.airplay.STOP"

        /** Call only while the app is on screen. */
        fun start(context: Context) =
            ContextCompat.startForegroundService(context, Intent(context, GestureService::class.java))
    }
}
