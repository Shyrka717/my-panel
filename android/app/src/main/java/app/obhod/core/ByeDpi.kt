package app.obhod.core

import android.content.Context
import android.util.Log
import java.io.File

/**
 * Runs the bundled ByeDPI (ciadpi) local SOCKS5 proxy. It is shipped as
 * libbyedpi.so inside the APK's native lib dir, which Android extracts and marks
 * executable at install time, so no file is ever written to app storage.
 *
 * It listens only on 127.0.0.1 — nothing is exposed off-device.
 */
class ByeDpi(private val context: Context) {

    @Volatile private var process: Process? = null

    val binary: File
        get() = File(context.applicationInfo.nativeLibraryDir, "libbyedpi.so")

    fun start(host: String, port: Int, strategyArgs: List<String>) {
        stop()
        Diag.proxyExit.value = null
        Logger.log(TAG, "binary=${binary.absolutePath} exists=${binary.exists()} exec=${binary.canExecute()} size=${binary.length()}")
        if (!binary.canExecute()) {
            Diag.status.value = "Ошибка: нет бинарника byedpi (${binary.name})"
            Logger.log(TAG, "byedpi binary missing/not executable")
            return
        }
        val cmd = buildList {
            add(binary.absolutePath)
            add("-i"); add(host)
            add("-p"); add(port.toString())
            // Verbose diagnostics (level 1): logs resolved host, chosen auto
            // group, SNI, and how each connection closed. Lets "не работает" be
            // diagnosed from the log alone, without logcat.
            add("-x"); add("1")
            addAll(strategyArgs)
        }
        Logger.log(TAG, "запуск: ${cmd.joinToString(" ")}")
        runCatching {
            process = ProcessBuilder(cmd).redirectErrorStream(true).start()
            drainLogs(process!!)
        }.onFailure {
            Diag.status.value = "Ошибка запуска byedpi: ${it.message}"
            Logger.log(TAG, "ProcessBuilder.start() упал", it)
        }
    }

    fun isAlive(): Boolean = process?.isAlive == true

    fun stop() {
        process?.let {
            it.destroy()
            runCatching { it.waitFor() }
        }
        process = null
    }

    private fun drainLogs(p: Process) {
        Thread {
            var last = ""
            runCatching {
                p.inputStream.bufferedReader().forEachLine { Logger.log("byedpi", it); last = it }
            }
            // Process ended: record why so the UI can show it.
            runCatching {
                val code = p.exitValue()
                Diag.proxyExit.value = code
                Logger.log(TAG, "byedpi завершился, код=$code" + if (last.isNotBlank()) ", последняя строка: $last" else "")
                if (code != 0) Diag.status.value = "byedpi упал (код $code)" +
                    if (last.isNotBlank()) ": $last" else ""
            }
        }.apply { isDaemon = true }.start()
    }

    companion object {
        private const val TAG = "ByeDpi"

        /** Splits a user-entered argument string, respecting single/double quotes. */
        fun parseArgs(raw: String): List<String> {
            val out = ArrayList<String>()
            val sb = StringBuilder()
            var quote = 0.toChar()
            for (c in raw.trim()) {
                when {
                    quote != 0.toChar() -> if (c == quote) quote = 0.toChar() else sb.append(c)
                    c == '"' || c == '\'' -> quote = c
                    c.isWhitespace() -> if (sb.isNotEmpty()) { out.add(sb.toString()); sb.clear() }
                    else -> sb.append(c)
                }
            }
            if (sb.isNotEmpty()) out.add(sb.toString())
            return out
        }
    }
}
