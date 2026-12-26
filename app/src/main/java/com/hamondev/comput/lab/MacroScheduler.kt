package com.hamondev.comput.lab

import android.content.Context
import android.content.Intent
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.hamondev.comput.comput.ComputMode
import com.hamondev.comput.comput.runAdb
import com.hamondev.comput.comput.runTermux
import kotlinx.coroutines.runBlocking
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

private const val WORK_NAME = "comput_macro_scheduler"
private const val LAB_PREFS = "comput_lab"
const val KEY_LAST_RUN = "last_run"
const val KEY_SCHEDULE_MODE = "schedule_mode"
const val KEY_SCHEDULE_MACRO = "schedule_macro"
const val KEY_SCHEDULE_ENABLED = "schedule_enabled"

/**
 * Periodic WorkManager job: runs one saved macro every 15 minutes in the
 * selected mode. Result of the last run is kept in prefs for the Lab UI.
 */
class MacroWorker(appContext: Context, params: WorkerParameters) : Worker(appContext, params) {

    override fun doWork(): Result {
        val prefs = applicationContext.getSharedPreferences(LAB_PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_SCHEDULE_ENABLED, false)) return Result.success()
        val mode = runCatching {
            ComputMode.valueOf(prefs.getString(KEY_SCHEDULE_MODE, "ADB") ?: "ADB")
        }.getOrDefault(ComputMode.ADB)
        val command = prefs.getString(KEY_SCHEDULE_MACRO, null)
            ?: return Result.success()
        val output = try {
            val script = com.hamondev.comput.comput.shellCommand(mode, command)
            runBlocking {
                kotlinx.coroutines.withTimeout(5 * 60_000L) {
                    when (mode) {
                        ComputMode.ADB -> runAdb(script)
                        ComputMode.TERMUX -> runTermux(applicationContext, script)
                    }
                }
            }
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

object MacroScheduler {

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(LAB_PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_SCHEDULE_ENABLED, false)

    fun lastRun(context: Context): String? =
        context.getSharedPreferences(LAB_PREFS, Context.MODE_PRIVATE)
            .getString(KEY_LAST_RUN, null)

    fun schedule(context: Context, mode: ComputMode, command: String) {
        val prefs = context.getSharedPreferences(LAB_PREFS, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean(KEY_SCHEDULE_ENABLED, true)
            .putString(KEY_SCHEDULE_MODE, mode.name)
            .putString(KEY_SCHEDULE_MACRO, command)
            .apply()
        val request = PeriodicWorkRequestBuilder<MacroWorker>(15, TimeUnit.MINUTES)
            .setConstraints(Constraints.NONE)
            .setInputData(workDataOf("mode" to mode.name))
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    fun cancel(context: Context) {
        context.getSharedPreferences(LAB_PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_SCHEDULE_ENABLED, false).apply()
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }

    fun rescheduleIfEnabled(context: Context) {
        if (!isEnabled(context)) return
        val prefs = context.getSharedPreferences(LAB_PREFS, Context.MODE_PRIVATE)
        val mode = runCatching {
            ComputMode.valueOf(prefs.getString(KEY_SCHEDULE_MODE, "ADB") ?: "ADB")
        }.getOrDefault(ComputMode.ADB)
        val command = prefs.getString(KEY_SCHEDULE_MACRO, null) ?: return
        schedule(context, mode, command)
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
