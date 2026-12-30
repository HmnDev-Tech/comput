package com.hamondev.comput.comput

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SessionBackupTest {
    private val entry = """{"history":["id"],"macros":{"info":"id\npwd"}}"""
    private fun backup(second: String) = """{"ADB":$entry,"TERMUX":$second}"""

    @Test fun restoresBothModesAndMultilineCommands() {
        val data = parseBackup(backup(entry))
        assertEquals(listOf("id"), data.getValue(ComputMode.ADB).history)
        assertEquals("id\npwd", data.getValue(ComputMode.TERMUX).macros["info"])
    }

    @Test fun rejectsMissingOrMalformedSecondSession() {
        for (raw in listOf("{}", backup("{}"), backup(entry) + "junk", backup(entry.replace("\"id\"", "42")))) {
            assertThrows(Exception::class.java) { parseBackup(raw) }
        }
    }

    @Test fun rejectsInvalidMacros() {
        for (bad in listOf(" ", "x\\u0000", "x".repeat(MAX_COMMAND_LENGTH + 1))) {
            assertThrows(Exception::class.java) { parseBackup(backup(entry.replace("id\\npwd", bad))) }
        }
    }
}
