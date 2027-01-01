package dev.nat.hub.ui

import android.os.SystemClock
import android.util.Log

/** Pengukuran ringan: `adb logcat -s GameRackPerf`. Hanya mencatat langkah yang lebih lama dari [minMs]. */
object Perf {
    const val TAG = "GameRackPerf"

    inline fun <T> time(label: String, minMs: Long = 0L, block: () -> T): T {
        val t0 = SystemClock.elapsedRealtime()
        val r = block()
        val dt = SystemClock.elapsedRealtime() - t0
        if (dt >= minMs) Log.i(TAG, "$label ${dt}ms")
        return r
    }
}
