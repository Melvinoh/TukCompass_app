package com.project.tukcompass.utills

import com.project.tukcompass.R
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

// Which tick to show for a message status
fun statusIconRes(status: String?): Int = when (status) {
    "sending" -> R.drawable.ic_tick_pending
    "sent" -> R.drawable.ic_tick_sent
    "delivered" -> R.drawable.ic_tick_delivered
    "read" -> R.drawable.ic_tick_read
    else -> 0   // no tick (for example a message from the other person)
}

// Statuses only ever move forward: sending -> sent -> delivered -> read
fun statusRank(status: String?): Int = when (status) {
    "sending" -> 0
    "sent" -> 1
    "delivered" -> 2
    "read" -> 3
    else -> 1
}

// "last seen today at 21:07", "last seen yesterday at 21:07", "last seen 27/11/2026"
fun String?.toLastSeenLabel(): String {
    if (this.isNullOrEmpty()) return ""
    return try {
        val zone = ZoneId.systemDefault()
        val date = Instant.parse(this).atZone(zone)
        val today = LocalDate.now(zone)
        val time = date.format(DateTimeFormatter.ofPattern("HH:mm"))
        when (date.toLocalDate()) {
            today -> "last seen today at $time"
            today.minusDays(1) -> "last seen yesterday at $time"
            else -> "last seen ${date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))}"
        }
    } catch (e: Exception) {
        ""
    }
}