@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class
)

package com.hamondev.comput.ui

import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hamondev.comput.R
import com.hamondev.comput.SheveryBridge
import com.hamondev.comput.comput.ComputMode
import com.hamondev.comput.comput.ComputState
import com.hamondev.comput.comput.ComputViewModel
import com.hamondev.comput.comput.MAX_COMMAND_LENGTH
import com.hamondev.comput.ui.theme.LocalReducedMotion
import kotlinx.coroutines.launch

private const val RUN_COMMAND = "com.termux.permission.RUN_COMMAND"

@Composable
fun ConsoleScreen(clearance: Dp, fullscreen: Boolean, onFullscreen: (Boolean) -> Unit) {
    val vm: ComputViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    val shevery by SheveryBridge.status.collectAsStateWithLifecycle()
    val termux = state.mode == ComputMode.TERMUX
    val context = LocalContext.current
    var adb by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    var external by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    val draft = if (termux) external else adb
    fun edit(value: TextFieldValue) {
        if (value.text.length > MAX_COMMAND_LENGTH) {
            Toast.makeText(context, R.string.comput_command_limit, Toast.LENGTH_SHORT).show()
            return
        }
        if (termux) external = value else adb = value
    }
    val invalidCommand = draft.text.length > MAX_COMMAND_LENGTH || '\u0000' in draft.text
    val canSubmit = !invalidCommand && draft.text.isNotBlank()
    var picker by remember { mutableStateOf<Picker?>(null) }
    var setup by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var stopWaiting by remember(state.running) { mutableStateOf(false) }
    var filter by remember(state.mode) { mutableStateOf<String?>(null) }
    BackHandler(fullscreen) { onFullscreen(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        // Never replay a command automatically after leaving the app to grant access.
        if (granted) Toast.makeText(context, R.string.comput_permission_granted, Toast.LENGTH_LONG).show()
        else setup = true
    }

    val focus = LocalFocusManager.current
    fun submit() {
        if (state.running || !canSubmit) return
        if (termux && context.checkSelfPermission(RUN_COMMAND) != PackageManager.PERMISSION_GRANTED) {
            permission.launch(RUN_COMMAND)
            return
        }
        focus.clearFocus()
        filter = null
        vm.run(draft.text)
        edit(TextFieldValue())
    }

    fun insert(text: String) {
        edit(TextFieldValue(text, TextRange(text.length)))
        picker = null
        filter = null
    }

    val terminalList = rememberLazyListState()
    LaunchedEffect(state.mode, state.output, filter) {
        if (state.output.isNotEmpty()) {
            val last = state.output.removeSuffix("\n").count { it == '\n' }
            terminalList.scrollToItem(if (filter.isNullOrEmpty()) last else 0)
        }
    }
    val examples = if (termux) termuxCommands else adbCommands
    val editor: @Composable () -> Unit = {
        CommandEditor(
            state, draft, fullscreen, invalidCommand, canSubmit,
            onValueChange = ::edit, onSubmit = ::submit,
            onStop = { if (termux) stopWaiting = true else vm.cancel() }
        )
    }
    val keyboard = WindowInsets.isImeVisible
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.widthIn(max = 840.dp).fillMaxSize().padding(horizontal = 12.dp)
            .padding(top = 4.dp, bottom = clearance + 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (!fullscreen && !keyboard) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
                ) {
                    ComputMode.entries.forEachIndexed { index, mode ->
                        val active = mode == state.mode
                        ToggleButton(
                            checked = active,
                            onCheckedChange = { vm.select(mode) },
                            enabled = !state.running,
                            shapes = when (index) {
                                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                ComputMode.entries.lastIndex ->
                                    ButtonGroupDefaults.connectedTrailingButtonShapes()
                                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                            },
                            modifier = Modifier.weight(1f).semantics { role = Role.RadioButton }
                        ) {
                            Text(
                                stringResource(
                                    if (mode == ComputMode.ADB) R.string.comput_shell
                                    else R.string.comput_external
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                IconButton(onClick = { setup = true }) {
                    Icon(painterResource(R.drawable.ic_help_outline_24dp), stringResource(R.string.comput_guide))
                }
            }
            if (!termux && !shevery.canRunShell) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        stringResource(when {
                            shevery.connecting -> R.string.shevery_connecting
                            !shevery.connected -> R.string.shevery_status_not_running
                            !shevery.granted -> R.string.shevery_status_no_permission
                            else -> R.string.shevery_capability_missing
                        }),
                        Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant
                    )
                    if (!shevery.connecting) {
                        val grant = shevery.connected && !shevery.granted
                        TextButton(onClick = {
                            if (grant) SheveryBridge.requestPermission() else SheveryBridge.recheck()
                        }) {
                            Text(stringResource(if (grant) R.string.shevery_grant else R.string.shevery_recheck))
                        }
                    }
                }
            }
        }
        OutputCard(
            Modifier.weight(1f), state, fullscreen, terminalList, filter,
            onFilter = { filter = it }, onClear = { vm.clear(); filter = null },
            onFullscreenChange = onFullscreen, onInsert = ::insert
        )
        if (!fullscreen && !keyboard) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Picker.entries.forEach { kind ->
                    FilledTonalButton(
                        onClick = { picker = kind },
                        contentPadding = PaddingValues(horizontal = 14.dp)
                    ) { Text(stringResource(kind.title)) }
                }
            }
        }
        if (filter == null || state.running) editor()
    }
    if (setup) GuideBottomSheet(showTermux = termux, onDismiss = { setup = false })
    picker?.let { kind ->
        CommandPicker(
            kind, state, examples, canSubmit, onDismiss = { picker = null },
            onDelete = vm::deleteMacro, onSave = { picker = null; saving = true }, onPick = ::insert
        )
    }
    if (saving) {
        SaveMacro(state.macros.keys, onDismiss = { saving = false }) { name ->
            vm.saveMacro(name, draft.text)
            saving = false
        }
    }
    if (stopWaiting) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { stopWaiting = false },
            text = { Text(stringResource(R.string.comput_stop_warning)) },
            confirmButton = {
                TextButton(onClick = { stopWaiting = false; vm.cancel() }) {
                    Text(stringResource(R.string.comput_stop_waiting))
                }
            },
            dismissButton = {
                TextButton(onClick = { stopWaiting = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun CommandEditor(
    state: ComputState,
    draft: TextFieldValue,
    fullscreen: Boolean,
    invalidCommand: Boolean,
    canSubmit: Boolean,
    onValueChange: (TextFieldValue) -> Unit,
    onSubmit: () -> Unit,
    onStop: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val termux = state.mode == ComputMode.TERMUX
    val reduced = LocalReducedMotion.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        TextField(
            value = draft,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(22.dp),
            textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
            colors = androidx.compose.material3.TextFieldDefaults.colors(
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent
            ),
            placeholder = { Text(stringResource(R.string.comput_command), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = {
                Text("$", style = MaterialTheme.typography.titleMedium, color = colors.primary)
            },
            trailingIcon = if (draft.text.isNotEmpty()) {
                {
                    IconButton(onClick = { onValueChange(TextFieldValue()) }) {
                        Icon(
                            painterResource(R.drawable.ic_close_24),
                            contentDescription = stringResource(R.string.comput_clear_input)
                        )
                    }
                }
            } else null,
            supportingText = if (invalidCommand) {
                { Text(stringResource(R.string.comput_command_limit)) }
            } else null,
            isError = invalidCommand,
            maxLines = if (fullscreen) 2 else 3,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Ascii, autoCorrectEnabled = false, imeAction = ImeAction.Go
            ),
            keyboardActions = KeyboardActions(onGo = { onSubmit() })
        )
        // Shape-morph run/stop button: pill when running, extra-large when idle.
        val radius by animateDpAsState(
            targetValue = if (state.running) 28.dp else 18.dp,
            animationSpec = if (reduced) snap() else MaterialTheme.motionScheme.defaultSpatialSpec(),
            label = "run-button-radius"
        )
        FilledIconButton(
            onClick = {
                if (state.running) onStop() else onSubmit()
            },
            enabled = state.running || canSubmit,
            modifier = Modifier.size(56.dp),
            shape = RoundedCornerShape(radius),
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = if (state.running) colors.errorContainer else colors.primary,
                contentColor = if (state.running) colors.onErrorContainer else colors.onPrimary
            )
        ) {
            if (state.running) {
                Icon(
                    painterResource(R.drawable.ic_symbol_stop_24),
                    contentDescription = stringResource(
                        if (termux) R.string.comput_stop_waiting else R.string.comput_stop
                    )
                )
            } else {
                Icon(
                    painterResource(R.drawable.ic_outline_play_arrow_24),
                    contentDescription = stringResource(R.string.comput_run)
                )
            }
        }
    }
}

@Composable
private fun OutputCard(
    modifier: Modifier,
    state: ComputState,
    fullscreen: Boolean,
    terminalList: LazyListState,
    filter: String?,
    onFilter: (String?) -> Unit,
    onClear: () -> Unit,
    onFullscreenChange: (Boolean) -> Unit,
    onInsert: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val termux = state.mode == ComputMode.TERMUX
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(30.dp), color = colors.surfaceContainerLow) {
        Column {
            Surface(color = colors.surfaceContainerLow) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        stringResource(
                            if (fullscreen || WindowInsets.isImeVisible) {
                                if (termux) R.string.comput_external else R.string.comput_shell
                            } else R.string.comput_output
                        ),
                        modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium
                    )
                    IconButton(enabled = state.output.isNotEmpty() || filter != null, onClick = { onFilter(if (filter == null) "" else null) }) {
                        Icon(
                            painterResource(R.drawable.ic_search_24),
                            contentDescription = stringResource(R.string.comput_filter)
                        )
                    }
                    IconButton(
                        enabled = state.output.isNotEmpty(),
                        onClick = {
                            context.getSystemService(android.content.ClipboardManager::class.java)
                                ?.setPrimaryClip(
                                    android.content.ClipData.newPlainText("output", state.output)
                                )
                        }
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_content_copy_24),
                            contentDescription = stringResource(R.string.comput_copy)
                        )
                    }
                    if (!fullscreen) IconButton(
                        onClick = onClear,
                        enabled = !state.running && state.output.isNotEmpty()
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_close_24),
                            contentDescription = stringResource(R.string.comput_clear)
                        )
                    }
                    IconButton(onClick = { onFullscreenChange(!fullscreen) }) {
                        Icon(
                            painterResource(
                                if (fullscreen) R.drawable.ic_fullscreen_exit_24
                                else R.drawable.ic_fullscreen_24
                            ),
                            contentDescription = stringResource(
                                if (fullscreen) R.string.comput_exit_fullscreen else R.string.comput_fullscreen
                            )
                        )
                    }
                }
            }
            if (state.running) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (filter != null) {
                TextField(
                    value = filter.orEmpty(), onValueChange = { onFilter(it) },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    placeholder = { Text(stringResource(R.string.comput_filter)) },
                    leadingIcon = {
                        Icon(painterResource(R.drawable.ic_search_24), null)
                    },
                    trailingIcon = {
                        IconButton(onClick = { onFilter(null); focus.clearFocus() }) {
                            Icon(
                                painterResource(R.drawable.ic_close_24),
                                contentDescription = stringResource(android.R.string.cancel)
                            )
                        }
                    }
                )
            }
            Transcript(state.output, filter.orEmpty(), termux, terminalList, onInsert)
        }
    }
}

@Composable
private fun Transcript(
    output: String,
    query: String,
    termux: Boolean,
    list: LazyListState,
    onInsert: (String) -> Unit
) {
    if (output.isEmpty()) {
        val colors = MaterialTheme.colorScheme
        val examples = if (termux) listOf("pwd", "uname -a", "pkg list-installed")
            else listOf("adb shell id", "dumpsys battery", "pm list packages -3")
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val angle by animateFloatAsState(
                if (termux) 24f else 0f,
                animationSpec = if (LocalReducedMotion.current) snap() else MaterialTheme.motionScheme.defaultSpatialSpec(),
                label = "shell mark"
            )
            Box(Modifier.padding(bottom = 16.dp), contentAlignment = Alignment.Center) {
                Surface(
                    Modifier.size(84.dp).rotate(angle),
                    shape = MaterialShapes.Cookie9Sided.toShape(), color = colors.tertiaryContainer
                ) {}
                Icon(painterResource(R.drawable.ic_terminal_24), null, Modifier.size(40.dp),
                    tint = colors.onTertiaryContainer)
            }
            examples.forEachIndexed { i, command ->
                val outer = 24.dp
                val top = if (i == 0) outer else 6.dp
                val bottom = if (i == examples.lastIndex) outer else 6.dp
                Surface(
                    onClick = { onInsert(command) },
                    modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth(),
                    shape = RoundedCornerShape(top, top, bottom, bottom),
                    color = colors.surfaceContainerHigh
                ) {
                    Row(Modifier.heightIn(min = 52.dp).padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(command, Modifier.weight(1f), fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.bodyMedium)
                        Icon(painterResource(R.drawable.ic_arrow_downward_24), null,
                            Modifier.size(20.dp), tint = colors.primary)
                    }
                }
            }
        }
        return
    }
    val lines = remember(output, query) {
        output.removeSuffix("\n").lineSequence().filter { it.contains(query, ignoreCase = true) }.toList()
    }
    val scope = rememberCoroutineScope()
    val reduced = LocalReducedMotion.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        SelectionContainer {
            LazyColumn(state = list, contentPadding = PaddingValues(12.dp), modifier = Modifier.fillMaxSize()) {
                if (lines.isEmpty()) item { Text(stringResource(R.string.comput_no_results)) }
                items(lines) { line ->
                    val colors = MaterialTheme.colorScheme
                    val color = when {
                        line.startsWith("$ ") -> colors.primary
                        line == "[exit 0]" -> colors.tertiary
                        line.startsWith("[exit ") || line.startsWith("E: ") -> colors.error
                        else -> colors.onSurface
                    }
                    val highlighted = buildAnnotatedString {
                        append(line)
                        if (query.isNotEmpty()) {
                            var pos = line.indexOf(query, ignoreCase = true)
                            while (pos >= 0) {
                                addStyle(
                                    SpanStyle(
                                        background = colors.tertiaryContainer,
                                        color = colors.onTertiaryContainer
                                    ),
                                    pos, pos + query.length
                                )
                                pos = line.indexOf(query, pos + query.length, ignoreCase = true)
                            }
                        }
                    }
                    Text(
                        highlighted, fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodyMedium, color = color
                    )
                }
            }
        }
        if (list.canScrollForward && lines.isNotEmpty()) {
            SmallFloatingActionButton(
                modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp),
                onClick = {
                    scope.launch {
                        if (reduced) list.scrollToItem(lines.lastIndex)
                        else list.animateScrollToItem(lines.lastIndex)
                    }
                }
            ) {
                Icon(
                    painterResource(R.drawable.ic_arrow_downward_24),
                    contentDescription = stringResource(R.string.comput_bottom)
                )
            }
        }
    }
}

private enum class Picker(val title: Int) {
    HISTORY(R.string.comput_history), MACROS(R.string.comput_macros), PRESETS(R.string.comput_presets)
}

private val adbCommands = listOf(
    "pm list packages -3", "dumpsys battery", "logcat -d -t 100", "adb shell id", "wm size",
    "wm density", "pm list packages -s", "pm list packages -d", "getprop ro.product.model",
    "getprop ro.build.version.release", "df -h", "ls -la /sdcard", "du -sh /sdcard/Download", "ip addr"
)
private val termuxCommands = listOf(
    "pkg update", "pkg upgrade -y", "pkg install -y ", "pkg search ", "pkg list-installed",
    "pkg show ", "apt list --upgradable", "pwd", "ls -la", "uname -a"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CommandPicker(
    kind: Picker, state: ComputState, examples: List<String>, canSave: Boolean,
    onDismiss: () -> Unit, onDelete: (String) -> Unit, onSave: () -> Unit, onPick: (String) -> Unit
) {
    val entries = when (kind) {
        Picker.MACROS -> state.macros.keys.toList()
        Picker.HISTORY -> state.history
        Picker.PRESETS -> examples
    }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            item {
                Text(
                    stringResource(kind.title), style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            }
            if (kind == Picker.MACROS) item {
                FilledTonalButton(onClick = onSave, enabled = canSave, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.comput_save_macro))
                }
            }
            if (entries.isEmpty()) item {
                Text(
                    stringResource(
                        if (kind == Picker.MACROS) R.string.comput_empty_macros
                        else R.string.comput_empty_history
                    ),
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            }
            itemsIndexed(entries) { index, key ->
                val macro = kind == Picker.MACROS
                val command = if (macro) state.macros.getValue(key) else key
                val top = if (index == 0) 24.dp else 4.dp
                val bottom = if (index == entries.lastIndex) 24.dp else 4.dp
                Surface(
                    onClick = { onPick(command) },
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(top, top, bottom, bottom)
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f).padding(vertical = 16.dp)) {
                            if (macro) Text(key, style = MaterialTheme.typography.titleSmall)
                            Text(
                                command, style = MaterialTheme.typography.bodyMedium,
                                fontFamily = FontFamily.Monospace, maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (macro) IconButton(onClick = { onDelete(key) }) {
                            Icon(
                                painterResource(R.drawable.ic_delete_24),
                                contentDescription = stringResource(R.string.comput_macro_delete, key)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SaveMacro(names: Set<String>, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    val duplicate = name.trim() in names
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.comput_save_macro)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.comput_macro_hint))
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = name, onValueChange = { if (it.length <= 64) name = it },
                    singleLine = true, label = { Text(stringResource(R.string.comput_macro_name)) },
                    supportingText = if (duplicate) {
                        { Text(stringResource(R.string.comput_duplicate)) }
                    } else null,
                    isError = duplicate
                )
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank() && !duplicate, onClick = { onSave(name.trim()) }) {
                Text(stringResource(android.R.string.ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
        }
    )
}
