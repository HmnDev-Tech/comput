@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.hamondev.comput.ui

import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hamondev.comput.ComputApp
import com.hamondev.comput.R
import com.hamondev.comput.comput.ComputMode
import com.hamondev.comput.comput.ComputViewModel
import com.hamondev.comput.ui.theme.SeedColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MAX_BACKUP_CHARS = 16 * 1024 * 1024

@Composable
fun SettingsScreen(clearance: Dp) {
    val context = LocalContext.current
    val activity = LocalActivity.current as FragmentActivity
    val prefs = ComputApp.prefs
    val vm: ComputViewModel = viewModel()
    val scope = rememberCoroutineScope()

    var clearing by remember { mutableStateOf(false) }
    var fileError by remember { mutableStateOf<String?>(null) }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                        val buffer = CharArray(8192)
                        buildString {
                            while (true) {
                                val read = reader.read(buffer)
                                if (read < 0) break
                                require(length + read <= MAX_BACKUP_CHARS) { "Backup exceeds $MAX_BACKUP_CHARS characters." }
                                append(buffer, 0, read)
                            }
                        }
                    }
                        ?: error("Empty file")
                }
                val ok = vm.importData(text)
                Toast.makeText(
                    context,
                    if (ok) R.string.settings_import_ok else R.string.settings_import_fail,
                    Toast.LENGTH_SHORT
                ).show()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                fileError = e.message ?: e.javaClass.simpleName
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
                require(json.length <= MAX_BACKUP_CHARS) { "Backup exceeds $MAX_BACKUP_CHARS characters." }
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                        ?: error("Cannot open output")
                }
                Toast.makeText(context, R.string.settings_export_ok, Toast.LENGTH_SHORT).show()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                fileError = e.message ?: e.javaClass.simpleName
            }
        }
    }

    Sections(clearance) {
        Section(stringResource(R.string.settings_appearance), icon = R.drawable.ic_palette_24) {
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
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                SeedColors.entries.forEach { seed ->
                    val selected = prefs.seedColor == seed.index && !prefs.dynamicColor
                    Box(
                        Modifier
                            .size(48.dp)
                            .semantics { contentDescription = seed.name }
                            .clip(CircleShape)
                            .selectable(selected) {
                                prefs.setSeedColor(seed.index)
                                prefs.setDynamicColor(false)
                            }
                            .padding(if (selected) 2.dp else 6.dp)
                            .background(Color(seed.argb), CircleShape),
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

        Section(stringResource(R.string.settings_behavior), icon = R.drawable.ic_tune_24) {
            Text(
                stringResource(R.string.settings_default_mode) + ": " +
                    stringResource(
                        if (prefs.defaultMode == ComputMode.ADB.name) R.string.comput_shell
                        else R.string.comput_external
                    ),
                style = MaterialTheme.typography.bodyMedium
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        if (it && !ComputApp.appLock.available(activity)) return@Switch
                        prefs.setAppLock(it)
                        activity.window.let { win ->
                            val flag = android.view.WindowManager.LayoutParams.FLAG_SECURE
                            if (it) win.addFlags(flag) else win.clearFlags(flag)
                        }
                    }
                )
            }
        }

        Section(stringResource(R.string.settings_data), icon = R.drawable.ic_history_24) {
            FlowRow(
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
            TextButton(onClick = { clearing = true }) {
                Text(stringResource(R.string.settings_clear_history))
            }
        }

        Section(stringResource(R.string.settings_about), icon = R.drawable.ic_outline_info_24) {
            Text(
                "Comput ${context.packageManager.getPackageInfo(context.packageName, 0).versionName}",
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = FontFamily.Monospace
            )
            FlowRow {
                TextButton(onClick = { openUrl(context, "https://github.com/HmnDev-Tech/comput") }) {
                    Text(stringResource(R.string.settings_source))
                }
                TextButton(onClick = { openUrl(context, "https://github.com/HmnDev-Tech/comput/blob/main/NOTICE") }) {
                    Text(stringResource(R.string.settings_licenses))
                }
            }
        }
    }

    if (clearing) AlertDialog(
        onDismissRequest = { clearing = false },
        title = { Text(stringResource(R.string.settings_clear_history)) },
        text = { Text(stringResource(R.string.clear_warning)) },
        confirmButton = {
            TextButton(onClick = { vm.clearHistoryAndMacros(); clearing = false }) {
                Text(stringResource(R.string.settings_clear))
            }
        },
        dismissButton = {
            TextButton(onClick = { clearing = false }) { Text(stringResource(android.R.string.cancel)) }
        }
    )
    fileError?.let { message ->
        AlertDialog(
            onDismissRequest = { fileError = null },
            title = { Text(stringResource(R.string.file_error)) },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = { fileError = null }) { Text(stringResource(R.string.comput_ok)) }
            }
        )
    }
}

@Composable
private fun ThemeModeChip(mode: String, labelRes: Int, prefs: com.hamondev.comput.Preferences) {
    val selected = prefs.themeMode == mode
    FilterChip(
        selected = selected,
        onClick = { prefs.setThemeMode(mode) },
        label = { Text(stringResource(labelRes)) },
    )
}
