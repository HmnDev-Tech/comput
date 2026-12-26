@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.hamondev.comput.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ButtonGroupDefaults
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hamondev.comput.ComputApp
import com.hamondev.comput.R
import com.hamondev.comput.SheveryBridge
import com.hamondev.comput.comput.ComputMode
import com.hamondev.comput.comput.ComputViewModel
import com.hamondev.comput.lab.Dashboard
import com.hamondev.comput.lab.MacroScheduler
import com.hamondev.comput.lab.diagnosticReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LabScreen() {
    val context = LocalContext.current
    val prefs = ComputApp.prefs
    val vm: ComputViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    val shevery by SheveryBridge.status.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var dashboard by remember { mutableStateOf<Dashboard.Snapshot?>(null) }
    var refreshTick by remember { mutableStateOf(0) }
    androidx.compose.runtime.LaunchedEffect(refreshTick) {
        dashboard = withContext(Dispatchers.IO) { Dashboard.snapshot(context) }
    }

    var schedulerOn by remember { mutableStateOf(MacroScheduler.isEnabled(context)) }
    var lastRun by remember { mutableStateOf(MacroScheduler.lastRun(context)) }
    var macroName by remember { mutableStateOf(state.macros.keys.firstOrNull() ?: "") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.lab_title)) },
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
            Text(
                stringResource(R.string.lab_disclaimer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // --- Auto rish -------------------------------------------------
            LabCard(title = stringResource(R.string.lab_embedded_rish)) {
                Text(
                    stringResource(R.string.lab_embedded_rish_summary),
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.lab_scheduler_enabled))
                    Switch(
                        checked = prefs.autoRish,
                        onCheckedChange = { prefs.setAutoRish(it) }
                    )
                }
            }

            // --- Terminal tweaks -------------------------------------------
            LabCard(title = stringResource(R.string.settings_terminal)) {
                Text(
                    stringResource(R.string.lab_terminal_size) + ": ${prefs.terminalFontSize}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Slider(
                    value = prefs.terminalFontSize.toFloat(),
                    onValueChange = { prefs.setTerminalFontSize(it.toInt()) },
                    valueRange = 8f..28f,
                    steps = 19
                )
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.lab_keep_screen_on))
                    Switch(
                        checked = prefs.keepScreenOn,
                        onCheckedChange = { prefs.setKeepScreenOn(it) }
                    )
                }
            }

            // --- Dashboard --------------------------------------------------
            LabCard(
                title = stringResource(R.string.lab_dashboard),
                trailing = {
                    IconButton(onClick = { refreshTick++ }) {
                        Icon(
                            painterResource(R.drawable.ic_refresh_24),
                            contentDescription = stringResource(R.string.lab_dashboard_refresh)
                        )
                    }
                }
            ) {
                val snap = dashboard
                if (snap == null) {
                    Text(stringResource(R.string.shevery_connecting))
                } else {
                    DashboardRow(stringResource(R.string.lab_dashboard_battery), snap.battery)
                    DashboardRow(stringResource(R.string.lab_dashboard_memory), snap.memory)
                    DashboardRow(stringResource(R.string.lab_dashboard_storage), snap.storage)
                    DashboardRow(stringResource(R.string.lab_dashboard_uptime), snap.uptime)
                }
            }

            // --- Macro scheduler --------------------------------------------
            LabCard(title = stringResource(R.string.lab_scheduler)) {
                Text(
                    stringResource(R.string.lab_scheduler_summary),
                    style = MaterialTheme.typography.bodyMedium
                )
                val macros = state.macros.keys.sorted()
                if (macros.isEmpty()) {
                    Text(
                        stringResource(R.string.lab_scheduler_no_macros),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    if (macroName !in macros) macroName = macros.first()
                    Text(stringResource(R.string.lab_scheduler_macro))
                    // Simple chip selector instead of a dropdown menu.
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        macros.take(4).forEach { name ->
                            AssistChip(
                                onClick = { macroName = name },
                                label = { Text(name, maxLines = 1) }
                            )
                        }
                    }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.lab_scheduler_enabled))
                    Switch(
                        checked = schedulerOn,
                        enabled = macros.isNotEmpty() || schedulerOn,
                        onCheckedChange = { enabled ->
                            if (enabled) {
                                val command = state.macros[macroName] ?: return@Switch
                                MacroScheduler.schedule(context, state.mode, command)
                                schedulerOn = true
                                lastRun = MacroScheduler.lastRun(context)
                            } else {
                                MacroScheduler.cancel(context)
                                schedulerOn = false
                            }
                        }
                    )
                }
                Text(
                    stringResource(
                        R.string.lab_scheduler_last,
                        lastRun ?: stringResource(R.string.lab_scheduler_none)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // --- Diagnostics -------------------------------------------------
            LabCard(title = stringResource(R.string.lab_diagnostics)) {
                FilledTonalButton(
                    onClick = {
                        val report = diagnosticReport(context, shevery)
                        context.getSystemService(ClipboardManager::class.java)
                            ?.setPrimaryClip(ClipData.newPlainText("diagnostics", report))
                        Toast.makeText(context, R.string.lab_report_copied, Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        painterResource(R.drawable.ic_share_24), null, Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.lab_diagnostics_copy))
                }
            }

            // --- Quick actions ----------------------------------------------
            LabCard(title = stringResource(R.string.lab_quick_actions)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(onClick = { SheveryBridge.recheck() }) {
                        Text(stringResource(R.string.lab_action_recheck_shevery), maxLines = 1)
                    }
                    FilledTonalButton(onClick = {
                        context.startActivity(Intent(Settings.ACTION_SETTINGS))
                    }) {
                        Text(stringResource(R.string.lab_action_open_settings), maxLines = 1)
                    }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(onClick = {
                        context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
                    }) {
                        Text(stringResource(R.string.lab_action_wifi_settings), maxLines = 1)
                    }
                    FilledTonalButton(onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_POWER_USAGE_SUMMARY))
                        }.onFailure {
                            context.startActivity(Intent(Settings.ACTION_SETTINGS))
                        }
                    }) {
                        Text(stringResource(R.string.lab_action_battery_settings), maxLines = 1)
                    }
                }
                FilledTonalButton(
                    onClick = {
                        context.startActivity(Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.lab_action_storage_settings), maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun LabCard(
    title: String,
    trailing: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                trailing()
            }
            content()
        }
    }
}

@Composable
private fun DashboardRow(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary
        )
    }
}
