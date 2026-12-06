package com.reda.kickflow.kick

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

// Kick timestamps come in two shapes: ISO-8601 and "yyyy-MM-dd HH:mm:ss" (no T,
// no zone). Accept both, reading the latter as UTC.
private val kickTimestampFormat: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

fun parseKickTimestamp(raw: String?): Long? = raw?.let {
    runCatching { Instant.parse(it).toEpochMilli() }.getOrNull()
        ?: runCatching {
            LocalDateTime.parse(it, kickTimestampFormat).toInstant(ZoneOffset.UTC).toEpochMilli()
        }.getOrNull()
}
