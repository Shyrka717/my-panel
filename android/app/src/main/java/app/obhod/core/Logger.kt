package app.obhod.core

import android.content.Context
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Append-only file logger. Writes to the app's external files dir so the user
 * can retrieve the log (via the Share button, or a file manager at
 * Android/data/app.obhod/files/logs/obhod.log). Rotated at ~1 MB.
 */
object Logger {
    private const val TAG = "Obhod"
    private const val MAX_BYTES = 1_000_000L
    private val ts = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US)

    @Volatile private var file: File? = null
    private val lock = Any()

    fun init(context: Context) {
        val base = context.getExternalFilesDir(null) ?: context.filesDir
        val dir = File(base, "logs").apply { mkdirs() }
        file = File(dir, "obhod.log")
    }

    fun logFile(): File? = file

    fun log(tag: String, msg: String, tr: Throwable? = null) {
        Log.println(if (tr == null) Log.INFO else Log.ERROR, "$TAG/$tag", msg + (tr?.let { "\n" + Log.getStackTraceString(it) } ?: ""))
        val f = file ?: return
        synchronized(lock) {
            runCatching {
                if (f.length() > MAX_BYTES) {
                    val keep = f.readText().takeLast((MAX_BYTES / 2).toInt())
                    f.writeText("...(обрезано)\n$keep")
                }
                f.appendText("${ts.format(Date())} [$tag] $msg\n")
                if (tr != null) f.appendText(Log.getStackTraceString(tr) + "\n")
            }
        }
    }

    fun clear() {
        synchronized(lock) { runCatching { file?.writeText("") } }
    }
}
