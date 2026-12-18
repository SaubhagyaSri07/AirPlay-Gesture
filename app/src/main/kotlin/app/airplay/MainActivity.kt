package app.airplay

import android.Manifest
import android.app.UiModeManager
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.airplay.coreui.AirplayTheme
import app.airplay.coreui.windowColor
import app.airplay.data.AppTheme
import app.airplay.ui.AirplayRoot

class MainActivity : ComponentActivity() {
    private val model: MainViewModel by viewModels()
    private val library: LibraryViewModel by viewModels()

    // Detection works without this permission; only its notification would be hidden.
    private val askNotifications =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { model.setEnabled(true) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val theme = model.theme.collectAsStateWithLifecycle().value ?: return@setContent
            val dark = when (theme) {
                AppTheme.DARK -> true
                AppTheme.LIGHT -> false
                AppTheme.SAME_AS_PHONE -> isSystemInDarkTheme()
            }
            // Android resets the status bar icons when its own night mode changes, so follow that too.
            LaunchedEffect(dark, LocalConfiguration.current.uiMode) {
                val bars = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(bars, bars)
                // The manifest keeps the activity alive when the theme changes, so its window needs the new colour.
                window.setBackgroundDrawable(ColorDrawable(windowColor(dark)))
            }
            LaunchedEffect(theme) { rememberForStart(theme) }
            AirplayTheme(dark) { AirplayRoot(model, library, onToggle = ::toggle) }
        }
    }

    /** Gives the window the right colour while the app is still starting. Android keeps this choice. */
    private fun rememberForStart(theme: AppTheme) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        getSystemService(UiModeManager::class.java).setApplicationNightMode(
            when (theme) {
                AppTheme.DARK -> UiModeManager.MODE_NIGHT_YES
                AppTheme.LIGHT -> UiModeManager.MODE_NIGHT_NO
                AppTheme.SAME_AS_PHONE -> UiModeManager.MODE_NIGHT_AUTO
            },
        )
    }

    override fun onStart() {
        super.onStart()
        // Battery managers may have stopped the service since the last visit.
        model.restoreService()
        model.checkAccess()
        library.checkPermission()
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        TouchGuard.onTouch(event)
        return super.dispatchTouchEvent(event)
    }

    override fun onStop() {
        TouchGuard.clear()
        super.onStop()
    }

    private fun toggle(on: Boolean) {
        if (on && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS) // Returns at once if already decided.
        } else {
            model.setEnabled(on)
        }
    }
}
