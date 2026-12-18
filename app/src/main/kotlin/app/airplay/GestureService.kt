package app.airplay

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import app.airplay.data.GestureSettings
import app.airplay.gesture.DetectorEvent
import app.airplay.gesture.HardwareInspector
import app.airplay.gesture.ProximityGesture
import app.airplay.gesture.ProximityGestureDetector
import app.airplay.media.CommandOutcome
import kotlinx.coroutines.launch

/** Keeps listening for gestures while other apps are open or the screen is off. */
class GestureService : LifecycleService() {
    private val app get() = application as AirplayApp
    private lateinit var detector: ProximityGestureDetector
    private val hardware by lazy { HardwareInspector(this).inspect() }
    private var settings = GestureSettings()

    override fun onCreate() {
        super.onCreate()
        detector = ProximityGestureDetector(this, lifecycleScope, ::onDetectorEvent)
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
        if (!enterForeground()) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!GestureStatusHolder.status.value.running) {
            GestureStatusHolder.update { it.copy(running = true, error = null) }
            lifecycleScope.launch {
                app.settings.settings.collect {
                    settings = it
                    if (it.enabled) detector.start(it.usableOn(hardware).detectorConfig()) else stopSelf()
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        detector.stop()
        GestureStatusHolder.update { it.copy(running = false, near = false, reading = null, tooDark = false) }
        super.onDestroy()
    }

    private fun onDetectorEvent(event: DetectorEvent) {
        when (event) {
            is DetectorEvent.Reading -> {
                if (BuildConfig.DEBUG) Log.d(TAG, "${if (event.near) "near" else "far"} ${event.value}")
                GestureStatusHolder.update { it.copy(near = event.near, reading = event.value, tooDark = event.tooDark) }
            }
            is DetectorEvent.Detected -> onGesture(event.gesture)
            is DetectorEvent.Rejected -> {
                Log.i(TAG, "${event.gesture} rejected: ${event.posture}")
                GestureStatusHolder.log(event.gesture, settings.commandFor(event.gesture), null, event.posture)
            }
            DetectorEvent.SensorFailed -> {
                GestureStatusHolder.update { it.copy(error = "The sensor is not available. Choose the other one in Gestures.") }
                lifecycleScope.launch { app.settings.update { it.copy(enabled = false) } }
            }
        }
    }

    private fun onGesture(gesture: ProximityGesture) {
        val command = settings.commandFor(gesture)
        lifecycleScope.launch {
            val result = app.commander.execute(command, settings.targetPackage)
            Log.i(TAG, "$gesture -> $command: ${result.outcome} ${result.appName.orEmpty()}")
            GestureStatusHolder.log(gesture, command, result, null)
            val acted = result.outcome == CommandOutcome.SENT || result.outcome == CommandOutcome.DONE
            if (settings.vibrate && acted) {
                getSystemService(Vibrator::class.java)
                    ?.vibrate(VibrationEffect.createOneShot(25, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
    }

    private fun enterForeground(): Boolean {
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
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        return try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
            true
        } catch (e: IllegalStateException) {
            // Android 12+ can refuse when it restarts the service in the background.
            Log.w(TAG, "Could not enter the foreground", e)
            false
        }
    }

    companion object {
        private const val TAG = "AirplayGesture"
        private const val CHANNEL = "gestures"
        private const val NOTIFICATION_ID = 1
        private const val ACTION_STOP = "app.airplay.STOP"

        /** Call only while the app is on screen. */
        fun start(context: Context) =
            ContextCompat.startForegroundService(context, Intent(context, GestureService::class.java))
    }
}
