package com.hamondev.comput.comput

enum class ComputMode { ADB, TERMUX }

data class ComputState(
    val mode: ComputMode = ComputMode.ADB,
    val running: Boolean = false,
    val output: String = "",
    val history: List<String> = emptyList(),
    val macros: Map<String, String> = emptyMap()
) {
    fun start(command: String) = copy(
        running = true,
        history = (listOf(command) + (history - command)).take(HISTORY_LIMIT),
        output = (output + "$ " + command + "\n").takeLast(OUTPUT_LIMIT)
    )

    fun finish(result: String) = copy(
        running = false,
        output = (output + result.trimEnd() + "\n").takeLast(OUTPUT_LIMIT)
    )
}

const val OUTPUT_LIMIT = 65536
const val HISTORY_LIMIT = 50
const val MAX_COMMAND_LENGTH = 16384

fun shellCommand(mode: ComputMode, input: String): String {
    require(input.isNotBlank() && input.length <= MAX_COMMAND_LENGTH && '\u0000' !in input) {
        "Expected a command of 1–$MAX_COMMAND_LENGTH characters without NUL."
    }
    if (mode == ComputMode.TERMUX) return input
    val command = input.trimStart()
    if (!Regex("^adb(\\s|$)").containsMatchIn(command)) return input
    val shell = Regex("^adb[ \\t]+shell[ \\t]+").find(command)
    require(shell != null && command.substring(shell.value.length).isNotBlank()) {
        "Use adb shell <command> or a device command directly. Host-side adb is unavailable."
    }
    return command.substring(shell.value.length)
}

fun formatResult(stdout: String?, stderr: String?, exitCode: Int?): String =
    listOfNotNull(
        stdout?.trimEnd()?.takeIf { it.isNotEmpty() },
        stderr?.trimEnd()?.takeIf { it.isNotEmpty() },
        "[exit ${exitCode ?: "?"}]"
    ).joinToString("\n").takeLast(OUTPUT_LIMIT)
