package com.hamondev.comput.comput

import android.os.ParcelFileDescriptor
import android.system.Os
import android.system.OsConstants
import android.system.StructPollfd
import com.hamondev.shevery.api.SheveryPrivilege
import com.hamondev.comput.SheveryBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import moe.shizuku.server.IShizukuService
import java.io.ByteArrayOutputStream

/**
 * Run a command through the fresh Shevery-API privilege channel (ADB shell,
 * UID 2000). Permission and capability checks happen here so every caller
 * fails with a message the UI can show verbatim.
 */
suspend fun runAdb(command: String): String = withContext(Dispatchers.IO) {
    val status = SheveryBridge.refresh()
    check(status.connected) { "Shevery is not running. Start it via ADB first." }
    check(status.granted) { "ADB privileges are not granted. Tap \"Grant via Shevery\"." }
    check(status.shellExec) { "Shevery did not grant CAP_SHELL_EXEC." }
    val binder = checkNotNull(SheveryPrivilege.getBinder()) { "Start Shevery first." }
    val service = IShizukuService.Stub.asInterface(binder)
    // The server logs argv in debug builds. Send user input over stdin and
    // buffer the complete script before running it, so a full output pipe
    // cannot block the write. No interactive stdin remains after submission.
    val launcher = """script=$(/system/bin/cat) || exit 1; exec /system/bin/sh -c "${'$'}script" """
    val process = service.newProcess(arrayOf("/system/bin/sh", "-c", launcher), null, null)
    var finished = false
    try {
        ParcelFileDescriptor.AutoCloseOutputStream(process.getOutputStream()).use {
            it.write(command.toByteArray())
        }
        process.getInputStream().use { stdout ->
            process.getErrorStream().use { stderr ->
                val out = Pipe(stdout)
                val err = Pipe(stderr)
                val pipes = listOf(out, err)
                var remaining = arrayOf(out.poll, err.poll)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    // The server copies streams asynchronously and can flush after exit.
                    val ready = if (remaining.isEmpty()) 0 else Os.poll(remaining, if (finished) 500 else 100)
                    if (ready > 0) {
                        out.drain()
                        err.drain()
                        if (out.closed || err.closed) {
                            remaining = pipes.filterNot { it.closed }.map { it.poll }.toTypedArray()
                        }
                    }
                    if (finished && ready == 0) break
                    if (!finished) finished = process.waitForTimeout(
                        if (remaining.isEmpty()) 100L else 0L, "MILLISECONDS"
                    )
                }
                formatResult(out.text(), err.text(), process.exitValue())
            }
        }
    } finally {
        if (!finished) runCatching { process.destroy() }
    }
}

private class Pipe(private val descriptor: ParcelFileDescriptor) {
    val poll = StructPollfd().apply {
        fd = descriptor.fileDescriptor
        events = OsConstants.POLLIN.toShort()
    }
    var closed = false
        private set
    private val buffer = ByteArray(8192)
    private val bytes = ByteArrayOutputStream()

    fun drain() {
        if (closed || poll.revents.toInt() == 0) return
        val count = try {
            Os.read(descriptor.fileDescriptor, buffer, 0, buffer.size)
        } catch (e: android.system.ErrnoException) {
            if (e.errno == OsConstants.EINTR || e.errno == OsConstants.EAGAIN) return
            closed = true
            return
        }
        if (count <= 0) {
            closed = true
            return
        }
        bytes.write(buffer, 0, count)
        if (bytes.size() > 2 * OUTPUT_LIMIT) {
            val data = bytes.toByteArray()
            bytes.reset()
            bytes.write(data, data.size - OUTPUT_LIMIT, OUTPUT_LIMIT)
        }
    }

    fun text() = bytes.toString("UTF-8").takeLast(OUTPUT_LIMIT)
}
