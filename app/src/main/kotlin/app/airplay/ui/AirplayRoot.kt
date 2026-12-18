package app.airplay.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.airplay.LibraryViewModel
import app.airplay.MainViewModel
import app.airplay.coreui.R
import app.airplay.coreui.SwipeDownToClose

private enum class Tab(val label: String, val icon: Int) {
    HOME("Home", R.drawable.ic_home),
    LIBRARY("Library", R.drawable.ic_library),
    GESTURES("Gestures", R.drawable.ic_gesture),
    APPS("Apps", R.drawable.ic_apps),
    SETTINGS("Settings", R.drawable.ic_settings),
}

@Composable
fun AirplayRoot(model: MainViewModel, library: LibraryViewModel, onToggle: (Boolean) -> Unit) {
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    var playerOpen by rememberSaveable { mutableStateOf(false) }
    val target by model.target.collectAsStateWithLifecycle()
    val hasAudio by library.hasPermission.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize()) {
        Scaffold(
            bottomBar = {
                Column {
                    // Home already shows this song when the built-in player is the one in control.
                    if (tab != Tab.HOME || target?.packageName != LocalContext.current.packageName) {
                        MiniPlayer(library, onOpen = { playerOpen = true })
                    }
                    NavigationBar(containerColor = MaterialTheme.colorScheme.background) {
                        Tab.entries.forEach {
                            NavigationBarItem(
                                selected = it == tab,
                                onClick = { tab = it },
                                icon = { Icon(painterResource(it.icon), contentDescription = null) },
                                label = { Text(it.label, maxLines = 1) },
                            )
                        }
                    }
                }
            },
        ) { insets ->
            if (tab == Tab.LIBRARY) {
                LibraryScreen(library, Modifier.padding(insets))
            } else {
                key(tab) { // Gives every tab its own scroll position.
                    Column(
                        Modifier.fillMaxSize().padding(insets).verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(28.dp),
                    ) { TabContent(tab, model, hasAudio, onToggle, openApps = { tab = Tab.APPS }, openPlayer = { playerOpen = true }) }
                }
            }
        }
        AnimatedVisibility(
            playerOpen,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
        ) {
            SwipeDownToClose(playerOpen, onClose = { playerOpen = false }) {
                PlayerScreen(library, onClose = { playerOpen = false })
            }
        }
    }
}

@Composable
private fun ColumnScope.TabContent(
    tab: Tab,
    model: MainViewModel,
    hasAudio: Boolean,
    onToggle: (Boolean) -> Unit,
    openApps: () -> Unit,
    openPlayer: () -> Unit,
) = when (tab) {
    Tab.HOME -> HomeScreen(model, onToggle, openApps, openPlayer)
    Tab.LIBRARY -> Unit // Drawn by AirplayRoot, because it scrolls by itself.
    Tab.APPS -> AppsScreen(model)
    Tab.GESTURES -> GesturesScreen(model)
    Tab.SETTINGS -> SettingsScreen(model, hasAudio)
}
