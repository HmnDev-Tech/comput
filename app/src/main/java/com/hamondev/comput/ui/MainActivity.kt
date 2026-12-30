@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.hamondev.comput.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.hamondev.comput.ComputApp
import com.hamondev.comput.R
import com.hamondev.comput.ui.theme.ComputTheme
import com.hamondev.comput.ui.theme.LocalReducedMotion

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
                Surface(Modifier.fillMaxSize()) {
                    AppRoot()
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        ComputApp.appLock.onActivityStarted()
        updateSecureFlag()
    }

    override fun onResume() {
        super.onResume()
        updateSecureFlag()
    }

    override fun onStop() {
        ComputApp.appLock.onActivityStopped(isChangingConfigurations)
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
    var destinationName by rememberSaveable { mutableStateOf(Destination.CONSOLE.name) }
    val destination = Destination.entries.firstOrNull { it.name == destinationName }
        ?: Destination.CONSOLE

    val holder = rememberSaveableStateHolder()
    var fullscreen by rememberSaveable { mutableStateOf(false) }
    if (!lock.unlocked) {
        LockScreen(onUnlock = {
            if (activity != null) lock.unlock(activity) { }
        })
        return
    }
    val keyboard = WindowInsets.isImeVisible
    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        val rail = maxWidth >= 720.dp || (maxWidth > maxHeight && maxHeight < 400.dp)
        val floating = !rail && !fullscreen && !keyboard
        Row(Modifier.fillMaxSize()) {
            if (rail && !fullscreen && !keyboard) {
                AppNavigationRail(destination, this@BoxWithConstraints.maxHeight < 400.dp) { destinationName = it.name }
            }
            val reduced = LocalReducedMotion.current
            val reveal = remember(destination) { Animatable(if (reduced) 1f else 0f) }
            val motion = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
            LaunchedEffect(destination, reduced) {
                if (reduced) reveal.snapTo(1f) else reveal.animateTo(1f, motion)
            }
            Box(
                Modifier.weight(1f).fillMaxSize().graphicsLayer {
                    translationY = (1f - reveal.value) * 18.dp.toPx()
                    alpha = reveal.value.coerceIn(0f, 1f)
                },
                contentAlignment = Alignment.TopCenter
            ) {
                val clearance = if (floating) 88.dp else 0.dp
                holder.SaveableStateProvider(destination.name) {
                    when (destination) {
                        Destination.CONSOLE -> ConsoleScreen(clearance, fullscreen) { fullscreen = it }
                        Destination.TERMINAL -> TerminalHomeScreen(clearance)
                        Destination.LAB -> LabScreen(clearance)
                        Destination.SETTINGS -> SettingsScreen(clearance)
                    }
                }
            }
        }
        if (floating) {
            Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp)) {
                FloatingNavigation(destination, (this@BoxWithConstraints.maxWidth / 4 - 8.dp).coerceIn(48.dp, 64.dp)) { destinationName = it.name }
            }
        }
    }
}

@Composable
private fun FloatingNavigation(current: Destination, step: androidx.compose.ui.unit.Dp, select: (Destination) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val position by animateDpAsState(
        step * current.ordinal,
        animationSpec = if (LocalReducedMotion.current) snap() else MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "destination"
    )
    HorizontalFloatingToolbar(
        expanded = true,
        colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(
            toolbarContainerColor = colors.primaryContainer,
            toolbarContentColor = colors.onPrimaryContainer
        )
    ) {
        Box {
            Box(Modifier.offset(x = position).size(step, 48.dp).background(colors.primary, CircleShape))
            Row(Modifier.selectableGroup()) {
                Destination.entries.forEach { item ->
                    val selected = current == item
                    Box(
                        Modifier.size(step, 48.dp).clip(CircleShape)
                            .selectable(selected, role = Role.Tab) { select(item) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(painterResource(item.icon), stringResource(item.label),
                            tint = if (selected) colors.onPrimary else colors.onPrimaryContainer)
                    }
                }
            }
        }
    }
}

@Composable
private fun AppNavigationRail(
    current: Destination,
    compact: Boolean,
    onSelect: (Destination) -> Unit,
) {
    NavigationRail(windowInsets = WindowInsets(0)) {
        Destination.entries.forEach { item ->
            NavigationRailItem(
                selected = current == item,
                onClick = { onSelect(item) },
                icon = {
                    Icon(painterResource(item.icon), contentDescription = stringResource(item.label))
                },
                label = if (compact) null else { { Text(stringResource(item.label)) } }
            )
        }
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
