package com.project.tukcompass.utills

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

// "21:07" today, "Yesterday", otherwise "27/11/2026"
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