@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.hamondev.comput.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.hamondev.comput.ComputApp
import com.hamondev.comput.R
import com.hamondev.comput.ui.theme.ComputTheme

enum class Destination(
    @StringRes val label: Int,
    @DrawableRes val icon: Int,
) {
    CONSOLE(R.string.nav_console, R.drawable.ic_terminal_outline_24),
    TERMINAL(R.string.nav_terminal, R.drawable.ic_launch_24),
    LAB(R.string.nav_lab, R.drawable.ic_science_24),
    SETTINGS(R.string.nav_settings, R.drawable.ic_settings_outline_24dp),
}

class MainActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ComputTheme {
                AppRoot()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        ComputApp.appLock.onAppForeground()
        updateSecureFlag()
    }

    override fun onResume() {
        super.onResume()
        updateSecureFlag()
    }

    override fun onStop() {
        if (!isChangingConfigurations) ComputApp.appLock.onAppBackground()
        super.onStop()
    }

    private fun updateSecureFlag() {
        val secure = android.view.WindowManager.LayoutParams.FLAG_SECURE
        if (ComputApp.prefs.appLock) {
            window.addFlags(secure)
        } else {
            window.clearFlags(secure)
        }
    }
}

@Composable
fun AppRoot() {
    val lock = ComputApp.appLock
    val activity = LocalActivity.current as? FragmentActivity
    if (!lock.unlocked) {
        LockScreen(onUnlock = {
            if (activity != null) lock.unlock(activity) { }
        })
        return
    }
    var destinationName by rememberSaveable { mutableStateOf(Destination.CONSOLE.name) }
    val destination = Destination.entries.firstOrNull { it.name == destinationName }
        ?: Destination.CONSOLE

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val expanded = maxWidth >= 720.dp
        if (expanded) {
            Row(Modifier.fillMaxSize()) {
                AppNavigationRail(destination) { destinationName = it.name }
                Box(Modifier.weight(1f).fillMaxSize()) {
                    DestinationContent(destination)
                }
            }
        } else {
            Scaffold(
                bottomBar = {
                    NavigationBar {
                        Destination.entries.forEach { item ->
                            NavigationBarItem(
                                selected = destination == item,
                                onClick = { destinationName = item.name },
                                icon = {
                                    Icon(
                                        painterResource(item.icon),
                                        contentDescription = stringResource(item.label)
                                    )
                                },
                                label = { Text(stringResource(item.label)) }
                            )
                        }
                    }
                }
            ) { padding ->
                Box(Modifier.fillMaxSize().padding(padding)) {
                    DestinationContent(destination)
                }
            }
        }
    }
}

@Composable
private fun AppNavigationRail(
    current: Destination,
    onSelect: (Destination) -> Unit,
) {
    NavigationRail {
        Destination.entries.forEach { item ->
            NavigationRailItem(
                selected = current == item,
                onClick = { onSelect(item) },
                icon = {
                    Icon(painterResource(item.icon), contentDescription = stringResource(item.label))
                },
                label = { Text(stringResource(item.label)) }
            )
        }
    }
}

@Composable
private fun DestinationContent(destination: Destination) {
    when (destination) {
        Destination.CONSOLE -> ConsoleScreen()
        Destination.TERMINAL -> TerminalHomeScreen()
        Destination.LAB -> LabScreen()
        Destination.SETTINGS -> SettingsScreen()
    }
}

@Composable
private fun LockScreen(onUnlock: () -> Unit) {
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            painterResource(R.drawable.ic_lock_24),
            contentDescription = null,
            Modifier.size(64.dp)
        )
        Text(stringResource(R.string.lock_title), style = androidx.compose.material3.MaterialTheme.typography.headlineSmall)
        Text(
            stringResource(R.string.lock_subtitle),
            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium
        )
        FilledTonalButton(onClick = onUnlock) {
            Text(stringResource(R.string.lock_unlock))
        }
    }
}

/** Open a URL in the browser, falling back to a copyable link. */
fun openUrl(context: android.content.Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: Exception) {
        val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)
        clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("url", url))
    }
}
