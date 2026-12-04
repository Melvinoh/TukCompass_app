package com.project.tukcompass.utills

import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

// "just now", "5 min ago", "4 hr ago", "2 d ago", then "12 Nov 2026"
fun String?.toTimeAgo(): String {
    if (this.isNullOrBlank()) return ""
    val instant = parseServerTime(this) ?: return ""
    val seconds = Duration.between(instant, Instant.now()).seconds

    return when {
        seconds < 60 -> "just now"
        seconds < 3_600 -> "${seconds / 60} min ago"
        seconds < 86_400 -> "${seconds / 3_600} hr ago"
        seconds < 7 * 86_400 -> "${seconds / 86_400} d ago"
        else -> instant.atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("d MMM yyyy"))
    }
}

// Reads both "2026-12-04T10:00:00.000Z" and "2026-12-04 10:00:00" (UTC)
private fun parseServerTime(text: String): Instant? {
    return try {
        Instant.parse(text)
    } catch (e: Exception) {
        try {
            LocalDateTime.parse(text.replace(" ", "T")).toInstant(ZoneOffset.UTC)
        } catch (e2: Exception) {
            null
        }
    }
}