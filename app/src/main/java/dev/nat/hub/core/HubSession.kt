package dev.nat.hub.core

/**
 * Atribusi sesi ke peluncuran lewat Hub (H2: "hanya game yang dibuka lewat Hub"). Kotlin murni.
 * Hub mencatat waktu tiap game dibuka; sebuah sesi (dari event UsageStats) dianggap sesi Hub bila
 * mulainya tidak lebih dari 5 detik sebelum sampai 10 menit sesudah peluncuran itu.
 */
object HubSession {
    const val BEFORE_SLACK_MS = 5_000L
    const val WINDOW_MS = 10 * 60_000L

    fun isHubSession(hubOpenAt: Long, sessionStart: Long): Boolean =
        hubOpenAt > 0L && sessionStart >= hubOpenAt - BEFORE_SLACK_MS && sessionStart - hubOpenAt <= WINDOW_MS
}
