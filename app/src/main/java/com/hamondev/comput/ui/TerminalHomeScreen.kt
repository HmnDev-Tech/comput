@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.hamondev.comput.ui

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamondev.comput.ComputApp
import com.hamondev.comput.R
import com.hamondev.comput.comput.LocalTerminalActivity

@Composable
fun TerminalHomeScreen(clearance: Dp) {
    val context = LocalContext.current
    val prefs = ComputApp.prefs
    Sections(clearance) {
        Surface(
            color = MaterialTheme.colorScheme.tertiaryContainer,
            shape = RoundedCornerShape(32.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(stringResource(R.string.terminal_hero_title), style = MaterialTheme.typography.headlineMedium)
                Text(
                    if (prefs.autoRish) "$ rish" else "$ bash",
                    fontSize = prefs.terminalFontSize.sp,
                    fontFamily = FontFamily.Monospace
                )
                Button(
                    onClick = { context.startActivity(Intent(context, LocalTerminalActivity::class.java)) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                ) {
                    Icon(painterResource(R.drawable.ic_terminal_24), null)
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(R.string.terminal_open))
                }
                Text(stringResource(R.string.comput_local_warning), style = MaterialTheme.typography.bodySmall)
            }
        }
        Section(title = stringResource(R.string.lab_embedded_rish), icon = R.drawable.ic_adb_24dp) {
            Text(
                stringResource(R.string.lab_embedded_rish_summary),
                style = MaterialTheme.typography.bodyMedium
            )
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.auto_start))
                Switch(
                    checked = prefs.autoRish,
                    onCheckedChange = { prefs.setAutoRish(it) }
                )
            }
        }

        Section(title = stringResource(R.string.settings_terminal), icon = R.drawable.ic_terminal_24) {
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

    }
}
