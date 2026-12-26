@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class
)

package com.hamondev.comput.ui

import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hamondev.comput.ComputApp
import com.hamondev.comput.R
import com.hamondev.comput.SheveryBridge
import com.hamondev.comput.SheveryStatus
import com.hamondev.comput.comput.ComputMode
import com.hamondev.comput.comput.ComputState
import com.hamondev.comput.comput.ComputViewModel
import com.hamondev.comput.comput.LocalTerminalActivity
import com.hamondev.comput.ui.theme.LocalReducedMotion
import kotlinx.coroutines.launch

private const val RUN_COMMAND = "com.termux.permission.RUN_COMMAND"

@Composable
fun ConsoleScreen() {
    val activity = LocalActivity.current as ComponentActivity
    val vm: ComputViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    val shevery by SheveryBridge.status.collectAsStateWithLifecycle()
    val termux = state.mode == ComputMode.TERMUX
    val context = LocalContext.current
    val prefs = ComputApp.prefs
    val drafts = remember {
        val example = adbCommands.first()
        mutableStateMapOf(ComputMode.ADB to TextFieldValue(example, TextRange(example.length)))
    }
    val draft = drafts[state.mode] ?: TextFieldValue()
    val invalidCommand = draft.text.length > 16384 || '\u0000' in draft.text
    val canSubmit = !invalidCommand && draft.text.isNotBlank()
    var picker by remember { mutableStateOf<Picker?>(null) }
    var setup by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var stopWaiting by remember(state.running) { mutableStateOf(false) }
    var filter by remember(state.mode) { mutableStateOf<String?>(null) }
    var fullscreen by remember { mutableStateOf(false) }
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
        drafts.remove(state.mode)
    }

    fun insert(text: String) {
        drafts[state.mode] = TextFieldValue(text, TextRange(text.length))
        picker = null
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
            onValueChange = { drafts[state.mode] = it }, onSubmit = ::submit,
            onStop = { if (termux) stopWaiting = true else vm.cancel() }
        )
    }
    val output: @Composable (Modifier) -> Unit = { modifier ->
        OutputCard(
            modifier, state, fullscreen, terminalList, filter,
            onFilter = { filter = it }, onClear = { vm.clear(); filter = null },
            onFullscreenChange = { fullscreen = it }, onSetup = { setup = true }
        )
    }

    if (fullscreen) {
        Column(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            output(Modifier.weight(1f))
            if (filter == null || state.running) editor()
        }
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.comput_title)) },
                actions = {
                    IconButton(onClick = { setup = true }) {
                        Icon(
                            painterResource(R.drawable.ic_help_outline_24dp),
                            contentDescription = stringResource(R.string.comput_guide)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                )
            )
        }
    ) { padding ->
        BoxWithConstraints(
            Modifier.fillMaxSize().padding(padding).navigationBarsPadding().imePadding()
        ) {
            val consoleHeight = (maxHeight - 430.dp).coerceAtLeast(280.dp)
            Column(
                Modifier.align(Alignment.TopCenter).widthIn(max = 880.dp).fillMaxWidth()
                    .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)
                    .padding(top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SheveryStatusCard(
                    status = shevery,
                    onGrant = { SheveryBridge.requestPermission() },
                    onRecheck = { SheveryBridge.recheck() }
                )
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Tool(painter = painterResource(R.drawable.ic_search_24), label = R.string.comput_filter, active = filter != null) {
                        filter = if (filter == null) "" else null
                    }
                    Tool(painter = painterResource(R.drawable.ic_history_24), label = R.string.comput_history) {
                        picker = Picker.HISTORY
                    }
                    Tool(painter = painterResource(R.drawable.ic_symbol_apps_24), label = R.string.comput_macros) {
                        picker = Picker.MACROS
                    }
                    Tool(painter = painterResource(R.drawable.ic_code_24dp), label = R.string.comput_presets) {
                        picker = Picker.PRESETS
                    }
                    Tool(painter = painterResource(R.drawable.ic_close_24), label = R.string.comput_clear, enabled = !state.running) {
                        vm.clear()
                        insert("")
                        filter = null
                    }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalButton(
                        onClick = { activity.startActivity(Intent(activity, LocalTerminalActivity::class.java)) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_terminal_24), null, Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.comput_local))
                    }
                    // Connected button group for the two shell modes.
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
                }
                editor()
                key(state.mode) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        examples.take(5).forEach { example ->
                            FilterChip(
                                selected = draft.text == example, onClick = { insert(example) },
                                shape = CircleShape,
                                label = { Text(example, fontFamily = FontFamily.Monospace) }
                            )
                        }
                    }
                }
                output(Modifier.height(consoleHeight))
            }
        }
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

/**
 * Hero card: fresh Shevery-API state with a morphing MaterialShapes badge.
 * Single-select permission flow: grant through Shevery, recheck, run.
 */
@Composable
private fun SheveryStatusCard(
    status: SheveryStatus,
    onGrant: () -> Unit,
    onRecheck: () -> Unit,
) {
    val reduced = LocalReducedMotion.current
    val turn = if (reduced) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "shevery-badge")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(12_000)),
            label = "shevery-badge-turn"
        ).value
    }
    val colors = MaterialTheme.colorScheme
    Surface(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = when {
            status.canRunShell -> colors.primaryContainer
            status.connected -> colors.secondaryContainer
            else -> colors.surfaceContainerHigh
        }
    ) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Decorative status badge: one abstract shape per card, rotating.
            Surface(
                Modifier.size(48.dp).rotate(if (reduced) 0f else turn),
                shape = MaterialShapes.Cookie9Sided.toShape(),
                color = colors.primary
            ) {
                BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (status.connecting) {
                        CircularProgressIndicator(
                            Modifier.size(20.dp),
                            color = colors.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            painterResource(
                                when {
                                    status.canRunShell -> R.drawable.ic_symbol_check_24
                                    status.connected -> R.drawable.ic_adb_24dp
                                    else -> R.drawable.ic_warning_24
                                }
                            ),
                            contentDescription = null,
                            Modifier.size(24.dp),
                            tint = colors.onPrimary
                        )
                    }
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(R.string.shevery_status_title),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    when {
                        status.connecting -> stringResource(R.string.shevery_connecting)
                        status.canRunShell -> stringResource(
                            R.string.shevery_status_connected, status.uid, status.version
                        )
                        status.connected && !status.granted ->
                            stringResource(R.string.shevery_status_no_permission)
                        status.connected -> stringResource(R.string.shevery_capability_missing)
                        else -> stringResource(R.string.shevery_status_not_running)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            }
            when {
                status.connected && !status.granted -> FilledTonalButton(onClick = onGrant) {
                    Text(stringResource(R.string.shevery_grant))
                }
                !status.connected -> TextButton(onClick = onRecheck) {
                    Text(stringResource(R.string.shevery_recheck))
                }
            }
        }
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
    val examples = if (termux) termuxCommands else adbCommands
    val reduced = LocalReducedMotion.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = draft,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(22.dp),
            textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
            label = { Text(stringResource(R.string.comput_command)) },
            placeholder = { Text(examples.first(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
                containerColor = if (state.running) colors.errorContainer else colors.primaryContainer,
                contentColor = if (state.running) colors.onErrorContainer else colors.onPrimaryContainer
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
    onSetup: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val termux = state.mode == ComputMode.TERMUX
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = colors.surfaceContainerLow) {
        Column {
            Surface(color = colors.surfaceContainerHigh) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        stringResource(
                            if (fullscreen) {
                                if (termux) R.string.comput_external else R.string.comput_shell
                            } else R.string.comput_output
                        ),
                        modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium
                    )
                    if (fullscreen) IconButton(onClick = { onFilter(if (filter == null) "" else null) }) {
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
            Transcript(state.output, filter.orEmpty(), termux, terminalList, onSetup)
        }
    }
}

@Composable
private fun Tool(
    painter: androidx.compose.ui.graphics.painter.Painter? = null,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    label: Int,
    active: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val reduced = LocalReducedMotion.current
    val radius by animateDpAsState(
        if (pressed || active) 16.dp else 28.dp,
        animationSpec = if (reduced) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "comput-action-radius"
    )
    FilledIconButton(
        onClick = onClick, enabled = enabled, modifier = Modifier.size(52.dp),
        shape = RoundedCornerShape(radius), interactionSource = source,
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = if (active) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.primaryContainer,
            contentColor = if (active) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onPrimaryContainer
        )
    ) {
        if (painter != null) Icon(painter, stringResource(label))
        else if (icon != null) Icon(icon, stringResource(label))
    }
}

// Convenience overload for vector icons (material-icons-core set).
@Composable
private fun Tool(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: Int,
    active: Boolean = false,
    onClick: () -> Unit
) = Tool(painter = null, icon = icon, label = label, active = active, onClick = onClick)

@Composable
private fun Transcript(
    output: String,
    query: String,
    termux: Boolean,
    list: LazyListState,
    onSetup: () -> Unit
) {
    if (output.isEmpty()) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
            Text(
                stringResource(if (termux) R.string.comput_termux_hint else R.string.comput_adb_hint),
                style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (termux) TextButton(onClick = onSetup) {
                Text(stringResource(R.string.comput_setup))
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
