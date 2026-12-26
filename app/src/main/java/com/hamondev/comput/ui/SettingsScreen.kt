@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.hamondev.comput.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hamondev.comput.ComputApp
import com.hamondev.comput.R
import com.hamondev.comput.SheveryBridge
import com.hamondev.comput.comput.ComputMode
import com.hamondev.comput.comput.ComputViewModel
import com.hamondev.comput.ui.theme.SeedColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

@Composable
fun SettingsScreen(onOpenLicenses: () -> Unit = {}) {
    val context = LocalContext.current
    val prefs = ComputApp.prefs
    val vm: ComputViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    val shevery by SheveryBridge.status.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var showImportError by remember { mutableStateOf<String?>(null) }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error("Empty file")
                }
                val ok = vm.importData(text)
                Toast.makeText(
                    context,
                    if (ok) R.string.settings_import_ok else R.string.settings_import_fail,
                    Toast.LENGTH_SHORT
                ).show()
            } catch (e: Exception) {
                showImportError = e.message ?: e.javaClass.simpleName
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val json = vm.exportData()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                        ?: error("Cannot open output")
                }
                Toast.makeText(context, R.string.settings_export_ok, Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                showImportError = e.message ?: e.javaClass.simpleName
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.nav_settings)) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                )
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Appearance -----------------------------------------------------
            SettingsCard(stringResource(R.string.settings_appearance)) {
                Text(stringResource(R.string.settings_theme_mode))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ThemeModeChip("system", R.string.settings_theme_system, prefs)
                    ThemeModeChip("light", R.string.settings_theme_light, prefs)
                    ThemeModeChip("dark", R.string.settings_theme_dark, prefs)
                    ThemeModeChip("black", R.string.settings_theme_black, prefs)
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.settings_dynamic_color))
                    Switch(
                        checked = prefs.dynamicColor,
                        onCheckedChange = { prefs.setDynamicColor(it) }
                    )
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SeedColors.entries.forEach { seed ->
                        val selected = prefs.seedColor == seed.index && !prefs.dynamicColor
                        Box(
                            Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(seed.argb))
                                .clickable {
                                    prefs.setSeedColor(seed.index)
                                    prefs.setDynamicColor(false)
                                }
                                .then(
                                    if (selected) Modifier.background(
                                        MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                                        CircleShape
                                    ) else Modifier
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    painterResource(R.drawable.ic_symbol_check_24),
                                    contentDescription = null,
                                    Modifier.size(18.dp),
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.settings_reduced_motion))
                    Switch(
                        checked = prefs.reducedMotion,
                        onCheckedChange = { prefs.setReducedMotion(it) }
                    )
                }
            }

            // Behavior -------------------------------------------------------
            SettingsCard(stringResource(R.string.settings_behavior)) {
                Text(
                    stringResource(R.string.settings_default_mode) + ": " +
                        stringResource(
                            if (prefs.defaultMode == ComputMode.ADB.name) R.string.comput_shell
                            else R.string.comput_external
                        ),
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = { prefs.setDefaultMode("ADB") }) {
                        Text(stringResource(R.string.comput_shell))
                    }
                    FilledTonalButton(onClick = { prefs.setDefaultMode("TERMUX") }) {
                        Text(stringResource(R.string.comput_external))
                    }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.settings_app_lock))
                    Switch(
                        checked = prefs.appLock,
                        onCheckedChange = {
                            prefs.setAppLock(it)
                            (context as? FragmentActivity)?.window?.let { win ->
                                val flag = android.view.WindowManager.LayoutParams.FLAG_SECURE
                                if (it) win.addFlags(flag) else win.clearFlags(flag)
                            }
                        }
                    )
                }
                if (prefs.appLock) {
                    FilledTonalButton(onClick = {
                        (context as? FragmentActivity)?.let { activity ->
                            ComputApp.appLock.unlock(activity) { /* no-op: user just authenticated */ }
                        }
                    }) {
                        Text(stringResource(R.string.lock_unlock))
                    }
                }
            }

            // Data ------------------------------------------------------------
            SettingsCard(stringResource(R.string.settings_data)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(onClick = {
                        exportLauncher.launch("comput-export.json")
                    }) {
                        Text(stringResource(R.string.settings_export), maxLines = 1)
                    }
                    FilledTonalButton(onClick = {
                        importLauncher.launch(arrayOf("application/json"))
                    }) {
                        Text(stringResource(R.string.settings_import), maxLines = 1)
                    }
                }
                TextButton(onClick = { vm.clearHistoryAndMacros() }) {
                    Text(stringResource(R.string.settings_clear_history))
                }
            }

            // About ------------------------------------------------------------
            SettingsCard(stringResource(R.string.settings_about)) {
                Text(
                    "Comput 1.0.0",
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    stringResource(R.string.settings_about_text),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = {
                        val intent = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://github.com/HmnDev-Tech/comput")
                        )
                        runCatching { context.startActivity(intent) }
                    }) { Text(stringResource(R.string.settings_source)) }
                    TextButton(onClick = onOpenLicenses) {
                        Text(stringResource(R.string.settings_licenses))
                    }
                }
                val sheveryLabel = when {
                    shevery.connecting -> stringResource(R.string.shevery_connecting)
                    shevery.canRunShell -> stringResource(R.string.shevery_granted)
                    shevery.connected -> stringResource(R.string.shevery_status_no_permission)
                    else -> stringResource(R.string.shevery_status_not_running)
                }
                Text(
                    stringResource(R.string.settings_shevery_status, sheveryLabel),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    showImportError?.let { message ->
        AlertDialog(
            onDismissRequest = { showImportError = null },
            title = { Text(stringResource(R.string.settings_import_fail)) },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = { showImportError = null }) { Text(stringResource(R.string.comput_ok)) }
            }
        )
    }
}

@Composable
private fun ThemeModeChip(mode: String, labelRes: Int, prefs: com.hamondev.comput.Preferences) {
    val selected = prefs.themeMode == mode
    AssistChip(
        onClick = { prefs.setThemeMode(mode) },
        label = { Text(stringResource(labelRes)) },
        border = if (selected) {
            androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
        } else null
    )
}

@Composable
private fun SettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}
