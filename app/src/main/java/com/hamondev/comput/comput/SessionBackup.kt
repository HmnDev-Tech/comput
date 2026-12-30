package com.hamondev.comput.comput

import org.json.JSONObject
import org.json.JSONTokener

internal data class BackupEntry(val history: List<String>, val macros: Map<String, String>)

// Validate the entire snapshot before touching either live session.
internal fun parseBackup(raw: String): Map<ComputMode, BackupEntry> {
    val tokens = JSONTokener(raw)
    val root = tokens.nextValue() as JSONObject
    require(tokens.nextClean() == '\u0000')
    return ComputMode.entries.associateWith { mode ->
        val entry = root.getJSONObject(mode.name)
        val lines = entry.getJSONArray("history")
        val history = List(lines.length()) { command(lines.get(it)) }.take(HISTORY_LIMIT)
        val macros = entry.getJSONObject("macros")
        val scripts = macros.keys().asSequence().associateWith { name ->
            require(name.isNotBlank() && name.length <= 64 && '\u0000' !in name)
            command(macros.get(name))
        }
        BackupEntry(history, scripts)
    }
}

private fun command(value: Any): String {
    require(value is String && value.isNotBlank() && value.length <= MAX_COMMAND_LENGTH && '\u0000' !in value)
    return value
}

internal fun loadSavedMacros(raw: String): Map<String, String> {
    val json = runCatching { JSONObject(raw) }.getOrNull() ?: return emptyMap()
    return buildMap {
        for (name in json.keys()) {
            val command = when (val value = json.opt(name)) {
                is String -> value
                is org.json.JSONArray -> {
                    val lines = (0 until value.length()).map { value.opt(it) }
                    if (lines.any { it !is String }) continue
                    lines.joinToString("\n")
                }
                else -> continue
            }
            if (command.isNotBlank()) put(name, command)
        }
    }
}
