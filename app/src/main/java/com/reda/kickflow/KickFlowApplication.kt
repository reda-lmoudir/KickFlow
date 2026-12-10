package com.reda.kickflow

import android.app.Application
import android.util.Log
import dagger.hilt.android.HiltAndroidApp
import java.io.File
import java.util.Date

@HiltAndroidApp
class KickFlowApplication : Application() {

    override fun onCreate() {
        // Register FIRST, before super.onCreate() triggers Hilt injection,
        // so even a crash during injection is logged. The log is written to
        // cacheDir/crash.log as before, and mirrored to external files
        // (Android/data/com.reda.kickflow/files/crashes/crash.log), which
        // can be read with the Files app without root or adb. The previous
        // handler still runs, so the process dies exactly as it would have
        // without this.
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val text = "${Date()}\n${Log.getStackTraceString(error)}"
                File(cacheDir, "crash.log").writeText(text)
                runCatching {
                    val dir = File(getExternalFilesDir(null), "crashes")
                    dir.mkdirs()
                    File(dir, "crash.log").writeText(text)
                }
            }
            previous?.uncaughtException(thread, error)
        }
        super.onCreate()
    }
}
