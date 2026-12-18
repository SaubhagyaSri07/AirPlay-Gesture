package app.airplay

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import app.airplay.coreui.AirplayTheme
import app.airplay.ui.AirplayRoot

class MainActivity : ComponentActivity() {
    private val model: MainViewModel by viewModels()
    private val library: LibraryViewModel by viewModels()

    // Detection works without this permission; only its notification would be hidden.
    private val askNotifications =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { model.setEnabled(true) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        setContent {
            AirplayTheme { AirplayRoot(model, library, onToggle = ::toggle) }
        }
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
