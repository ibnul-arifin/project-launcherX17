package com.senzaproject.xios.core.common

import android.content.Context
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Mencatat crash tak terduga ke file log lokal (filesDir/logs). Tidak ada data yang dikirim keluar. */
object CrashLogger {
    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val dir = File(app.filesDir, "logs").apply { mkdirs() }
                val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
                File(dir, "crash-$stamp.log").writeText(
                    "Thread: ${thread.name}\n" + Log.getStackTraceString(error)
                )
                dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(10)?.forEach { it.delete() }
            }
            previous?.uncaughtException(thread, error)
        }
    }
}
