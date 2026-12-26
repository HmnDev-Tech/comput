package com.hamondev.comput.comput

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hamondev.comput.ComputApp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

class ComputViewModel(application: Application) : AndroidViewModel(application) {
    private val preferences =
        application.getSharedPreferences("comput_sessions", Context.MODE_PRIVATE)
    private val sessions = ComputMode.entries.associateWith { mode ->
        ComputState(
            mode = mode,
            history = loadHistory(mode),
            macros = loadMacros(mode)
        )
    }.toMutableMap()
    private val initialMode = runCatching {
        ComputMode.valueOf(ComputApp.prefs.defaultMode)
    }.getOrDefault(ComputMode.ADB)
    private val current = MutableStateFlow(sessions.getValue(initialMode))
    val state = current.asStateFlow()
    private var active: Job? = null

    fun select(mode: ComputMode) {
        val previous = current.value
        if (previous.running || previous.mode == mode) return
        sessions[previous.mode] = previous
        current.value = sessions.getValue(mode)
    }

    fun clear() {
        val session = current.value
        current.value = session.copy(output = "")
        persistHistory(session.mode, session.history)
    }

    fun run(command: String) {
        val session = current.value
        if (session.running) return
        val script = try {
            shellCommand(session.mode, command)
        } catch (error: IllegalArgumentException) {
            current.value = session.finish(error.message.orEmpty())
            return
        }
        val started = session.start(command)
        current.value = started
        persistHistory(session.mode, started.history)
        active = viewModelScope.launch {
            val stopped = if (session.mode == ComputMode.TERMUX) {
                "Stopped waiting. The command may still be running in Termux."
            } else "Stopped."
            val output = try {
                withTimeout(30 * 60_000L) {
                    when (session.mode) {
                        ComputMode.ADB -> runAdb(script)
                        ComputMode.TERMUX -> runTermux(getApplication(), script)
                    }
                }
            } catch (_: TimeoutCancellationException) {
                "Timeout. $stopped"
            } catch (_: CancellationException) {
                stopped
            } catch (error: Exception) {
                error.message ?: error.javaClass.simpleName
            }
            current.value = current.value.finish(output)
        }
    }

    fun cancel() {
        active?.cancel()
    }

    fun saveMacro(name: String, command: String) {
        if (name.isBlank() || name.length > 64 || command.isBlank() || command.length > MAX_COMMAND_LENGTH) return
        storeMacros(current.value.macros + (name.trim() to command))
    }

    fun deleteMacro(name: String) {
        storeMacros(current.value.macros - name)
    }

    /** JSON snapshot of history and macros for all modes (Settings export). */
    fun exportData(): String {
        val root = JSONObject()
        for (mode in ComputMode.entries) {
            val session = if (mode == current.value.mode) current.value else sessions[mode] ?: continue
            val entry = JSONObject()
            entry.put("history", JSONArray(session.history))
            entry.put("macros", JSONObject(session.macros))
            root.put(mode.name, entry)
        }
        return root.toString(2)
    }

    /** Replace history and macros from an exported snapshot. */
    fun importData(raw: String): Boolean {
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return false
        return try {
            sessions[current.value.mode] = current.value
            for (mode in ComputMode.entries) {
                val entry = root.optJSONObject(mode.name) ?: continue
                val history = buildList {
                    val array = entry.optJSONArray("history") ?: JSONArray()
                    for (i in 0 until array.length()) {
                        val line = array.optString(i)
                        if (line.isNotBlank()) add(line)
                    }
                }.take(HISTORY_LIMIT)
                val macros = buildMap {
                    val json = entry.optJSONObject("macros") ?: JSONObject()
                    for (name in json.keys()) {
                        val command = json.optString(name)
                        if (command.isNotBlank()) put(name, command)
                    }
                }
                val previous = if (mode == current.value.mode) current.value else sessions.getValue(mode)
                sessions[mode] = previous.copy(history = history, macros = macros)
                persistHistory(mode, history)
                storeMacrosFor(mode, macros)
            }
            current.value = sessions.getValue(current.value.mode)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun clearHistoryAndMacros() {
        for (mode in ComputMode.entries) {
            val previous = if (mode == current.value.mode) current.value else sessions.getValue(mode)
            sessions[mode] = previous.copy(history = emptyList(), macros = emptyMap())
            persistHistory(mode, emptyList())
            storeMacrosFor(mode, emptyMap())
        }
        current.value = sessions.getValue(current.value.mode)
    }

    private fun storeMacros(macros: Map<String, String>) {
        val session = current.value
        storeMacrosFor(session.mode, macros)
        current.value = session.copy(macros = macros)
    }

    private fun storeMacrosFor(mode: ComputMode, macros: Map<String, String>) {
        preferences.edit().putString("macros_${mode.name}", JSONObject(macros).toString()).apply()
    }

    private fun persistHistory(mode: ComputMode, history: List<String>) {
        preferences.edit()
            .putString("history_${mode.name}", JSONArray(history).toString())
            .apply()
    }

    private fun loadHistory(mode: ComputMode): List<String> {
        val raw = preferences.getString("history_${mode.name}", null) ?: return emptyList()
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val line = array.optString(i)
                if (line.isNotBlank()) add(line)
            }
        }.take(HISTORY_LIMIT)
    }

    // Old Comput stored arrays of commands in settings. Only offer them for
    // manual review in ADB mode. Never replay them on migration or selection.
    private fun loadMacros(mode: ComputMode): Map<String, String> {
        val raw = preferences.getString("macros_${mode.name}", null) ?: return emptyMap()
        val json = runCatching { JSONObject(raw) }.getOrNull() ?: return emptyMap()
        return buildMap {
            for (name in json.keys()) {
                val lines = json.optJSONArray(name)
                val command = if (lines != null) {
                    (0 until lines.length()).joinToString("\n") { lines.optString(it) }
                } else json.optString(name)
                if (command.isNotBlank()) put(name, command)
            }
        }
    }
}
