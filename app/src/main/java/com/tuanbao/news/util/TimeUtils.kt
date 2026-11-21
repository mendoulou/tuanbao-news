package com.tuanbao.news.util

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

val CCTV_ZONE: ZoneId = ZoneId.of("Asia/Shanghai")

private val DATE_TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
private val BASIC_DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.BASIC_ISO_DATE
private val CLOCK_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

fun nowMillis(): Long = System.currentTimeMillis()

fun today(): LocalDate = LocalDate.now(CCTV_ZONE)

fun dateOf(epochMs: Long): LocalDate = Instant.ofEpochMilli(epochMs).atZone(CCTV_ZONE).toLocalDate()

fun parseDateTime(value: String): LocalDateTime? =
    runCatching { LocalDateTime.parse(value, DATE_TIME_FORMAT) }.getOrNull()

fun basicDate(date: LocalDate): String = date.format(BASIC_DATE_FORMAT)

fun parseLength(value: String): Int {
    val parts = value.split(":").mapNotNull { it.trim().toIntOrNull() }
    return when (parts.size) {
        3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
        2 -> parts[0] * 60 + parts[1]
        else -> 0
    }
}

fun formatDuration(seconds: Int): String {
    if (seconds <= 0) return ""
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return if (h > 0) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%d:%02d", m, s)
    }
}

fun formatClock(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%02d:%02d", m, s)
    }
}

fun formatDateZh(date: LocalDate): String = "${date.monthValue}月${date.dayOfMonth}日"

fun weekdayZh(date: LocalDate): String =
    date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.SIMPLIFIED_CHINESE)

fun formatTimeZh(epochMs: Long): String =
    Instant.ofEpochMilli(epochMs).atZone(CCTV_ZONE).format(CLOCK_FORMAT)

fun relativeDayLabel(date: LocalDate, today: LocalDate): String = when (date) {
    today -> "今天"
    today.minusDays(1) -> "昨天"
    today.minusDays(2) -> "前天"
    else -> formatDateZh(date)
}

fun countdownText(startMs: Long, nowMs: Long): String {
    val diff = (startMs - nowMs).coerceAtLeast(0)
    val hours = diff / 3_600_000
    val minutes = (diff % 3_600_000) / 60_000
    return when {
        hours > 0 -> "还有 ${hours} 小时 ${minutes} 分"
        minutes > 0 -> "还有 ${minutes} 分钟"
        else -> "马上开始"
    }
}
