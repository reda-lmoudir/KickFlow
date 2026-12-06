package com.reda.kickflow.data.settings

import java.io.File

// Reads the crash trace left by the uncaught-exception handler
// (KickFlowApplication writes cacheDir/crash.log). Null when no crash was
// ever recorded, so the Diagnostics screen can say so instead of crashing
// itself on a missing file.
fun readCrashLog(cacheDir: File): String? = runCatching {
    val file = File(cacheDir, "crash.log")
    if (!file.isFile) null
    else file.readText().takeIf { it.isNotBlank() }?.takeLast(6_000)
}.getOrNull()

fun clearCrashLog(cacheDir: File) {
    runCatching { File(cacheDir, "crash.log").delete() }
}
