package com.project.tukcompass.utills

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// Chat list: "21:07" today, "Yesterday", otherwise "27/11/2026"
fun String?.toChatTimeLabel(): String {
    if (this.isNullOrEmpty()) return ""
    return try {
        val zone = ZoneId.systemDefault()
        val date = Instant.parse(this).atZone(zone)
        val today = LocalDate.now(zone)
        when (date.toLocalDate()) {
            today -> date.format(DateTimeFormatter.ofPattern("HH:mm"))
            today.minusDays(1) -> "Yesterday"
            else -> date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
        }
    } catch (e: Exception) {
        ""
    }
}

// Inside a message bubble: "21:07"
fun String?.toMessageTimeLabel(): String {
    if (this.isNullOrEmpty()) return ""
    return try {
        Instant.parse(this)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("HH:mm"))
    } catch (e: Exception) {
        ""
    }
}

// The calendar day of a message, in the phone's time zone (null if it can't be parsed)
fun String?.toLocalDateOrNull(): LocalDate? {
    if (this.isNullOrEmpty()) return null
    return try {
        Instant.parse(this).atZone(ZoneId.systemDefault()).toLocalDate()
    } catch (e: Exception) {
        null
    }
}

// Date separator text: "Today", "Yesterday", "Mon, 30 Nov", or "30 Nov 2025"
fun LocalDate.toHeaderLabel(): String {
    val today = LocalDate.now()
    return when {
        this == today -> "Today"
        this == today.minusDays(1) -> "Yesterday"
        this.year == today.year ->
            format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault()))
        else ->
            format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()))
    }
}