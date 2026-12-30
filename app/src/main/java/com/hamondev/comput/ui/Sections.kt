@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.hamondev.comput.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hamondev.comput.R

@Composable
internal fun Sections(clearance: Dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.widthIn(max = 680.dp).fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp).padding(top = 12.dp, bottom = clearance + 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = content
    )
}

@Composable
internal fun Section(
    title: String,
    icon: Int,
    trailing: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = colors.surfaceContainer
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    Modifier.size(42.dp),
                    shape = when (icon) {
                        R.drawable.ic_palette_24, R.drawable.ic_memory_24 -> MaterialShapes.Cookie9Sided.toShape()
                        R.drawable.ic_terminal_24, R.drawable.ic_schedule_24dp -> MaterialShapes.Sunny.toShape()
                        else -> RoundedCornerShape(15.dp)
                    },
                    color = colors.secondaryContainer
                ) {
                    Icon(painterResource(icon), null, Modifier.padding(10.dp))
                }
                Text(title, Modifier.weight(1f).padding(start = 12.dp), style = MaterialTheme.typography.titleLarge)
                trailing()
            }
            content()
        }
    }
}
