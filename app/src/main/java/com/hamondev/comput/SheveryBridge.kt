package com.hamondev.comput

import android.content.Context
import android.content.pm.PackageManager
import com.hamondev.shevery.api.SheveryApiConstants
import com.hamondev.shevery.api.SheveryPrivilege
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Snapshot of the Shevery privilege connection for the UI. */
data class SheveryStatus(
    val connecting: Boolean = true,
    val connected: Boolean = false,
    val granted: Boolean = false,
    val uid: Int = -1,
    val version: Int = 0,
    val shellExec: Boolean = false,
) {
    val canRunShell: Boolean get() = connected && granted && shellExec
}

/**
 * Thin wrapper over the fresh Shevery-API 14.x client. Connects through
 * SheveryProvider fast-pull, tracks binder/permission state and exposes a
 * single StateFlow for the console, lab and terminal screens.
 */
object SheveryBridge {

    const val REQUEST_CODE_PERMISSION = 1001

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _status = MutableStateFlow(SheveryStatus())
    val status: StateFlow<SheveryStatus> = _status.asStateFlow()

    private var initialized = false
    private var appContext: Context? = null

    private val binderListener = SheveryPrivilege.OnBinderReceivedListener {
        recheck()
    }
    private val deadListener = SheveryPrivilege.OnBinderDeadListener {
        _status.value = SheveryStatus(connecting = false)
    }
    private val permissionListener =
        SheveryPrivilege.OnPermissionResultListener { _, grantResult ->
            val granted = grantResult == PackageManager.PERMISSION_GRANTED
            _status.value = _status.value.copy(granted = granted)
            // Capabilities are negotiated during attach; give the server a beat.
            scope.launch {
                kotlinx.coroutines.delay(300)
                recheck()
            }
        }

    fun init(context: Context) {
        if (initialized) return
        initialized = true
        val app = context.applicationContext
        appContext = app
        SheveryPrivilege.addBinderReceivedListener(binderListener)
        SheveryPrivilege.addBinderDeadListener(deadListener)
        SheveryPrivilege.addPermissionResultListener(permissionListener)
        SheveryPrivilege.connectAsync(app)
        recheck()
    }

    /** Re-read connection, permission and capability state off the main thread. */
    fun recheck() {
        val app = appContext ?: return
        scope.launch {
            val fresh = withContext(Dispatchers.IO) { readStatus(app) }
            _status.value = fresh
        }
    }

    suspend fun refresh(): SheveryStatus {
        val app = appContext ?: return _status.value
        val fresh = withContext(Dispatchers.IO) { readStatus(app) }
        _status.value = fresh
        return fresh
    }

    /** Ask Shevery to show its ADB privilege dialog for this app. */
    fun requestPermission() {
        val app = appContext ?: return
        scope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    if (!SheveryPrivilege.pingBinder()) {
                        SheveryPrivilege.connectAsync(app)
                        kotlinx.coroutines.delay(800)
                    }
                    if (SheveryPrivilege.pingBinder()) {
                        SheveryPrivilege.requestPermission(REQUEST_CODE_PERMISSION)
                    }
                }
            }
            recheck()
        }
    }

    private fun readStatus(app: Context): SheveryStatus {
        val connected = runCatching { SheveryPrivilege.pingBinder() }.getOrDefault(false)
        if (!connected) {
            // One fast attempt so a freshly started Shevery appears without a tap.
            runCatching { SheveryPrivilege.connectFast(app) }
            if (!runCatching { SheveryPrivilege.pingBinder() }.getOrDefault(false)) {
                return SheveryStatus(connecting = false)
            }
        }
        val granted = runCatching { SheveryPrivilege.isGranted() }.getOrDefault(false)
        val uid = runCatching { SheveryPrivilege.getUid() }.getOrDefault(-1)
        val version = runCatching { SheveryPrivilege.getVersion() }.getOrDefault(0)
        val shell = if (granted) {
            runCatching {
                SheveryPrivilege.hasCapability(SheveryApiConstants.CAP_SHELL_EXEC)
            }.getOrDefault(false)
        } else false
        return SheveryStatus(
            connecting = false,
            connected = true,
            granted = granted,
            uid = uid,
            version = version,
            shellExec = shell,
        )
    }
}
