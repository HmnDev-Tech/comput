package com.hamondev.comput.lab

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MacroSchedulerTest {
    private val saved = """{"device":"id","files":"ls"}"""

    @Test fun requiresBothTheNameAndTheApprovedCommand() {
        assertTrue(isSavedMacro(saved, "device", "id"))
        assertFalse(isSavedMacro(saved, "device", "ls"))
        assertFalse(isSavedMacro(saved, "deleted", "id"))
        assertFalse(isSavedMacro("{}", "device", "id"))
    }

    @Test fun checksLegacyMultilineMacrosWithoutCoercingInvalidValues() {
        val old = """{"list":["id","ls"],"broken":[42]}"""
        assertTrue(isSavedMacro(old, "list", "id\nls"))
        assertFalse(isSavedMacro(old, "list", "ls"))
        assertFalse(isSavedMacro(old, "broken", "42"))
    }

    @Test fun legacyScheduleRequiresAnExactMatch() {
        assertTrue(isSavedMacro(saved, null, "ls"))
        assertFalse(isSavedMacro(saved, null, "ls -a"))
        assertFalse(isSavedMacro(null, null, "ls"))
        assertFalse(isSavedMacro("bad", null, "ls"))
    }
}
