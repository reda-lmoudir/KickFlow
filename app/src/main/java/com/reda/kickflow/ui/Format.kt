package com.reda.kickflow.ui

import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

fun formatViewerCount(count: Long): String = when {
    count < 1_000 -> count.toString()
    count < 1_000_000 -> {
        val value = count / 1_000.0
        val text = String.format(Locale.US, "%.1f", value).trimEnd('0').trimEnd('.')
        "${text}K"
    }
    else -> {
        val value = count / 1_000_000.0
        val text = String.format(Locale.US, "%.1f", value).trimEnd('0').trimEnd('.')
        "${text}M"
    }
}

fun formatDurationMs(durationMs: Long): String {
    val totalSeconds = (durationMs / 1_000).coerceAtLeast(0)
    return formatDurationSec(totalSeconds)
}

fun formatDurationSec(totalSeconds: Long): String {
    val seconds = totalSeconds.coerceAtLeast(0)
    val hours = seconds / 3_600
    val minutes = (seconds % 3_600) / 60
    val remaining = seconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, remaining)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, remaining)
    }
}

private val dateFormat: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)

// Dates are formatted in UTC so the same timestamp always renders the same.
fun formatDate(epochMs: Long?): String = epochMs?.let {
    Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).format(dateFormat)
}.orEmpty()


// 1.2 GB, 340 MB, 12 KB — decimal units, like the system's file sizes.
fun formatFileSize(bytes: Long): String {
    val value = bytes.coerceAtLeast(0)
    return when {
        value < 1_000 -> "$value B"
        value < 1_000_000 -> String.format(Locale.US, "%.0f KB", value / 1_000.0)
        value < 1_000_000_000 -> String.format(Locale.US, "%.0f MB", value / 1_000_000.0)
        else -> String.format(Locale.US, "%.1f GB", value / 1_000_000_000.0)
    }
}
