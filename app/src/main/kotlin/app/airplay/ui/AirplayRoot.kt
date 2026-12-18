package app.airplay.ui

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import app.airplay.MainViewModel
import app.airplay.coreui.R

private enum class Tab(val label: String, val icon: Int) {
    HOME("Home", R.drawable.ic_home),
    GESTURES("Gestures", R.drawable.ic_gesture),
    APPS("Apps", R.drawable.ic_apps),
    SETTINGS("Settings", R.drawable.ic_settings),
}

@Composable
fun AirplayRoot(model: MainViewModel, onToggle: (Boolean) -> Unit) {
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    Scaffold(
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.background) {
                Tab.entries.forEach {
                    NavigationBarItem(
                        selected = it == tab,
                        onClick = { tab = it },
                        icon = { Icon(painterResource(it.icon), contentDescription = null) },
                        label = { Text(it.label) },
                    )
                }
            }
        },
    ) { insets ->
        key(tab) { // Gives every tab its own scroll position.
            Column(
                Modifier.fillMaxSize().padding(insets).verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(28.dp),
            ) { TabContent(tab, model, onToggle, openApps = { tab = Tab.APPS }) }
        }
    }
}

@Composable
private fun ColumnScope.TabContent(
    tab: Tab,
    model: MainViewModel,
    onToggle: (Boolean) -> Unit,
    openApps: () -> Unit,
) = when (tab) {
    Tab.HOME -> HomeScreen(model, onToggle, openApps)
    Tab.APPS -> AppsScreen(model)
    Tab.GESTURES -> GesturesScreen(model)
    Tab.SETTINGS -> SettingsScreen(model)
}
