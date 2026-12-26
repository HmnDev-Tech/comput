package com.hamondev.comput.lab

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import com.hamondev.comput.ComputApp
import com.hamondev.comput.SheveryBridge
import com.hamondev.comput.SheveryStatus
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Local facts for the Lab dashboard (no privileged calls needed). */
object Dashboard {

    data class Snapshot(
        val battery: String,
        val memory: String,
        val storage: String,
        val uptime: String,
    )

    fun snapshot(context: Context): Snapshot {
        val batteryManager = context.getSystemService(BatteryManager::class.java)
        val level = batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        val tempTenths = context.registerReceiver(
            null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED)
        )?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
        val battery = if (level in 0..100) {
            if (tempTenths > 0) "$level% · ${"%.1f".format(Locale.US, tempTenths / 10f)}°C"
            else "$level%"
        } else unavailable(context)

        val am = context.getSystemService(ActivityManager::class.java)
        val info = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(info)
        val totalGb = info.totalMem / 1_073_741_824.0
        val availMb = info.availMem / 1_048_576.0
        val memory = "%.1f GB / %.0f MB free".format(Locale.US, totalGb, availMb)

        val stat = StatFs(Environment.getDataDirectory().path)
        val totalBytes = stat.totalBytes
        val freeBytes = stat.availableBytes
        val storage = "%.0f GB / %.0f GB free".format(
            Locale.US, totalBytes / 1_073_741_824.0, freeBytes / 1_073_741_824.0
        )

        val uptimeMs = SystemClock.elapsedRealtime()
        val hours = uptimeMs / 3_600_000
        val minutes = (uptimeMs % 3_600_000) / 60_000
        val uptime = "%d h %d min".format(Locale.US, hours, minutes)

        return Snapshot(battery, memory, storage, uptime)
    }

    private fun unavailable(context: Context) = context.getString(
        com.hamondev.comput.R.string.lab_dashboard_unavailable
    )
}

/** Plain-text diagnostics report for the clipboard. */
fun diagnosticReport(context: Context, shevery: SheveryStatus): String {
    val prefs = ComputApp.prefs
    val lines = buildList {
        add("Comput diagnostics")
        add("Generated: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())}")
        val sdkLabel = if (Build.VERSION.SDK_INT >= 36) {
            val major = Build.VERSION.SDK_INT_FULL / 100_000
            val minor = Build.VERSION.SDK_INT_FULL % 100_000
            if (minor > 0) "$major.$minor" else "$major"
        } else {
            Build.VERSION.SDK_INT.toString()
        }
        add("App: 1.0.0 (SDK $sdkLabel)")
        add("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})")
        add("")
        add("Shevery: connected=${shevery.connected} granted=${shevery.granted} " +
                "shellExec=${shevery.shellExec} uid=${shevery.uid} version=${shevery.version}")
        val termux = runCatching {
            context.packageManager.getPackageInfo("com.termux", 0)
        }.getOrNull()
        add("External Termux: ${termux?.versionName ?: "not installed"}")
        add("RUN_COMMAND: ${if (context.checkSelfPermission("com.termux.permission.RUN_COMMAND") == PackageManager.PERMISSION_GRANTED) "granted" else "denied"}")
        val root = File(context.noBackupFilesDir, "comput-termux")
        add("PRoot env: ${if (File(root, "arch").exists()) File(root, "arch").readText().trim() else "not prepared"}")
        val native = File(context.applicationInfo.nativeLibraryDir)
        add("libproot: ${File(native, "libproot.so").exists()}")
        add("libcomput-rish: ${File(native, "libcomput-rish.so").exists()}")
        add("")
        add("Theme: ${prefs.themeMode} dynamic=${prefs.dynamicColor} seed=${prefs.seedColor}")
        add("Motion: reduced=${prefs.reducedMotion}")
        add("Terminal: font=${prefs.terminalFontSize} keepScreenOn=${prefs.keepScreenOn} autoRish=${prefs.autoRish}")
        add("Default mode: ${prefs.defaultMode} appLock=${prefs.appLock}")
    }
    return lines.joinToString("\n")
}
