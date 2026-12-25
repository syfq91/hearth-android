package com.hearth.android.core.api

import android.content.Context
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

object DiagLog {
    private const val TAG = "HearthDiag"
    private const val MAX_FILE_BYTES = 256L * 1024L

    private val executor =
        Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "hearth-diag-log").apply { isDaemon = true }
        }

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)

    @Volatile
    private var logDir: File? = null

    fun init(context: Context) {
        val dir = File(context.applicationContext.filesDir, "logs")
        logDir = dir
        log("app", "diag_init")
    }

    fun log(
        tag: String,
        message: String,
    ) {
        val ts = System.currentTimeMillis()
        runCatching { Log.d(TAG, "[$tag] $message") }
        val dir = logDir ?: return
        executor.execute {
            runCatching {
                if (!dir.exists()) dir.mkdirs()
                val current = File(dir, "hearth-diag.log")
                if (current.exists() && current.length() >= MAX_FILE_BYTES) {
                    val prev = File(dir, "hearth-diag.log.1")
                    if (prev.exists()) prev.delete()
                    current.renameTo(prev)
                }
                val stamp = dateFormat.format(Date(ts))
                current.appendText("$stamp [$tag] $message\n")
            }
        }
    }

    fun exportText(): String {
        val dir = logDir ?: return "(diag log not initialized)"
        val prev = File(dir, "hearth-diag.log.1")
        val current = File(dir, "hearth-diag.log")
        val text =
            buildString {
                if (prev.exists()) append(prev.readText())
                if (current.exists()) append(current.readText())
            }
        return text.ifBlank { "(empty)" }
    }

    fun clear() {
        val dir = logDir ?: return
        executor.execute {
            runCatching {
                File(dir, "hearth-diag.log.1").delete()
                File(dir, "hearth-diag.log").delete()
            }
        }
    }
}
