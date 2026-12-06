package com.reda.kickflow

import android.app.Application
import android.util.Log
import dagger.hilt.android.HiltAndroidApp
import java.io.File
import java.util.Date

@HiltAndroidApp
class KickFlowApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        // If the app ever dies from an uncaught exception, leave the stack
        // trace on disk (cacheDir/crash.log) so the next bug report can say
        // what happened. The previous handler still runs, so the process
        // dies exactly as it would have without this.
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                File(cacheDir, "crash.log").writeText(
                    "${Date()}\n${Log.getStackTraceString(error)}",
                )
            }
            previous?.uncaughtException(thread, error)
        }
    }
}
