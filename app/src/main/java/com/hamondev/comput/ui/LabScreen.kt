@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.hamondev.comput.ui

import androidx.compose.foundation.layout.FlowRow
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hamondev.comput.R
import com.hamondev.comput.SheveryBridge
import com.hamondev.comput.comput.ComputViewModel
import com.hamondev.comput.lab.Dashboard
import com.hamondev.comput.lab.MacroScheduler
import com.hamondev.comput.lab.diagnosticReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun LabScreen(clearance: Dp) {
    val context = LocalContext.current
    val vm: ComputViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    val shevery by SheveryBridge.status.collectAsStateWithLifecycle()

    var dashboard by remember { mutableStateOf<Dashboard.Snapshot?>(null) }
    var refreshTick by remember { mutableStateOf(0) }
    androidx.compose.runtime.LaunchedEffect(refreshTick) {
        dashboard = withContext(Dispatchers.IO) { Dashboard.snapshot(context) }
    }

    var schedulerOn by remember { mutableStateOf(MacroScheduler.isEnabled(context)) }
    var lastRun by remember { mutableStateOf(MacroScheduler.lastRun(context)) }
    val scheduled = state.macros.entries.firstOrNull {
        MacroScheduler.matches(context, state.mode, it.key, it.value)
    }?.key
    var macroName by remember(state.mode, state.macros) {
        mutableStateOf(scheduled ?: state.macros.keys.minOrNull().orEmpty())
    }

    Sections(clearance) {
        Section(
            title = stringResource(R.string.lab_dashboard),
            icon = R.drawable.ic_memory_24,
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
                androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
            } else {
                DashboardRow(stringResource(R.string.lab_dashboard_battery), snap.battery)
                DashboardRow(stringResource(R.string.lab_dashboard_memory), snap.memory)
                DashboardRow(stringResource(R.string.lab_dashboard_storage), snap.storage)
                DashboardRow(stringResource(R.string.lab_dashboard_uptime), snap.uptime)
            }
        }

        Section(title = stringResource(R.string.lab_scheduler), icon = R.drawable.ic_schedule_24dp) {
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
                Text(stringResource(R.string.lab_scheduler_macro))
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    macros.forEach { name ->
                        FilterChip(
                            selected = macroName == name && (!schedulerOn || scheduled == name),
                            enabled = !schedulerOn,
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
                Text(stringResource(if (schedulerOn && scheduled == null) R.string.lab_other_mode else R.string.lab_scheduler_enabled), Modifier.weight(1f))
                Switch(
                    checked = schedulerOn,
                    enabled = macros.isNotEmpty() || schedulerOn,
                    onCheckedChange = { enabled ->
                        if (enabled) {
                            val command = state.macros[macroName] ?: return@Switch
                            MacroScheduler.schedule(context, state.mode, command, macroName)
                            schedulerOn = true
                            lastRun = MacroScheduler.lastRun(context)
                        } else {
                            MacroScheduler.cancel(context)
                            lastRun = null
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

        Section(title = stringResource(R.string.lab_diagnostics), icon = R.drawable.ic_bug_24) {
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

        Section(title = stringResource(R.string.lab_quick_actions), icon = R.drawable.ic_launch_24) {
            FlowRow(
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
            FlowRow(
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
