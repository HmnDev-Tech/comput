package com.hamondev.comput.lab

import android.content.Context
import android.content.Intent
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.hamondev.comput.comput.ComputMode
import com.hamondev.comput.comput.runAdb
import com.hamondev.comput.comput.runTermux
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import com.hamondev.comput.comput.loadSavedMacros
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

private const val WORK_NAME = "comput_macro_scheduler"
private const val LAB_PREFS = "comput_lab"
const val KEY_LAST_RUN = "last_run"
private const val KEY_NAME = "macro_name"
const val KEY_SCHEDULE_MODE = "schedule_mode"
const val KEY_SCHEDULE_MACRO = "schedule_macro"
const val KEY_SCHEDULE_ENABLED = "schedule_enabled"

/**
 * Periodic WorkManager job: runs one saved macro every 15 minutes in the
 * selected mode. Result of the last run is kept in prefs for the Lab UI.
 */
class MacroWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = applicationContext.getSharedPreferences(LAB_PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_SCHEDULE_ENABLED, false)) return Result.success()
        val mode = ComputMode.entries.find { it.name == prefs.getString(KEY_SCHEDULE_MODE, null) }
            ?: return Result.success()
        val command = prefs.getString(KEY_SCHEDULE_MACRO, null)
            ?: return Result.success()
        val sessions = applicationContext.getSharedPreferences("comput_sessions", Context.MODE_PRIVATE)
        val saved = sessions.getString("macros_${mode.name}", null)
        if (!isSavedMacro(saved, prefs.getString(KEY_NAME, null), command)) {
            prefs.edit().remove(KEY_SCHEDULE_ENABLED).remove(KEY_SCHEDULE_MACRO).remove(KEY_NAME).apply()
            return Result.success()
        }
        val output = try {
            val script = com.hamondev.comput.comput.shellCommand(mode, command)
            withTimeoutOrNull(5 * 60_000L) {
                when (mode) {
                    ComputMode.ADB -> runAdb(script)
                    ComputMode.TERMUX -> runTermux(applicationContext, script)
                }
            } ?: "Timeout"
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            "Error: ${error.message ?: error.javaClass.simpleName}"
        }
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        val head = output.lineSequence().firstOrNull()?.take(160) ?: ""
        prefs.edit()
            .putString(KEY_LAST_RUN, "$stamp · ${mode.name} · $head")
            .apply()
        return Result.success()
    }
}

// Older schedules only stored the command. Never substitute new text for an approved script.
internal fun isSavedMacro(raw: String?, name: String?, command: String): Boolean {
    if (raw == null || command.isBlank()) return false
    val macros = loadSavedMacros(raw)
    return if (name != null) macros[name] == command else command in macros.values
}

object MacroScheduler {

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(LAB_PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_SCHEDULE_ENABLED, false)

    fun lastRun(context: Context): String? =
        context.getSharedPreferences(LAB_PREFS, Context.MODE_PRIVATE)
            .getString(KEY_LAST_RUN, null)

    fun matches(context: Context, mode: ComputMode, name: String, command: String): Boolean {
        val prefs = context.getSharedPreferences(LAB_PREFS, Context.MODE_PRIVATE)
        return isEnabled(context) && prefs.getString(KEY_SCHEDULE_MODE, null) == mode.name &&
            prefs.getString(KEY_NAME, name) == name && prefs.getString(KEY_SCHEDULE_MACRO, null) == command
    }

    fun schedule(context: Context, mode: ComputMode, command: String, name: String?) {
        val prefs = context.getSharedPreferences(LAB_PREFS, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean(KEY_SCHEDULE_ENABLED, true)
            .putString(KEY_SCHEDULE_MODE, mode.name)
            .putString(KEY_NAME, name)
            .putString(KEY_SCHEDULE_MACRO, command)
            .apply()
        val request = PeriodicWorkRequestBuilder<MacroWorker>(15, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    fun cancel(context: Context) {
        context.getSharedPreferences(LAB_PREFS, Context.MODE_PRIVATE)
            .edit().remove(KEY_SCHEDULE_ENABLED).remove(KEY_SCHEDULE_MACRO)
            .remove(KEY_NAME).remove(KEY_SCHEDULE_MODE).remove(KEY_LAST_RUN).apply()
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }

    fun rescheduleIfEnabled(context: Context) {
        if (!isEnabled(context)) return
        val prefs = context.getSharedPreferences(LAB_PREFS, Context.MODE_PRIVATE)
        val mode = ComputMode.entries.find { it.name == prefs.getString(KEY_SCHEDULE_MODE, null) }
            ?: return
        val command = prefs.getString(KEY_SCHEDULE_MACRO, null) ?: return
        schedule(context, mode, command, prefs.getString(KEY_NAME, null))
    }
}

/** Re-arm the scheduler after a reboot (WorkManager jobs may be dropped). */
class BootReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            MacroScheduler.rescheduleIfEnabled(context)
        }
    }
}
