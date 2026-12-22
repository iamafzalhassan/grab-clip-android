package com.example.grabclip.domain.trim

import androidx.compose.runtime.Immutable

@Immutable
data class TrimSelection(val durationMs: Long, val endMs: Long, val startMs: Long) {
    companion object {
        private const val MIN_LENGTH_MS: Long = 1_000L

        fun whole(durationMs: Long): TrimSelection = TrimSelection(durationMs = durationMs, endMs = durationMs, startMs = 0L)
    }

    val isTrimmable: Boolean get() = durationMs > MIN_LENGTH_MS
    val isTrimmed: Boolean get() = startMs > 0L || endMs < durationMs

    fun clamp(positionMs: Long): Long = positionMs.coerceIn(startMs, endMs)

    fun withEnd(positionMs: Long): TrimSelection = if (isTrimmable) copy(endMs = positionMs.coerceIn(startMs + MIN_LENGTH_MS, durationMs)) else this

    fun withStart(positionMs: Long): TrimSelection = if (isTrimmable) copy(startMs = positionMs.coerceIn(0L, endMs - MIN_LENGTH_MS)) else this
}
