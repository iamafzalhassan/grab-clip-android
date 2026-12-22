package com.example.grabclip.domain.trim

object SmallerFile {
    const val SHORT_SIDE: Int = 480

    private const val MAX_BITRATE: Long = 1_000_000L
    private const val MILLIBITS_PER_BYTE: Long = 8_000L
    private const val MIN_BITRATE: Long = 100_000L
    private const val SHRINK_DIVISOR: Long = 2L

    fun bitrate(durationMs: Long, sizeBytes: Long): Int {
        val source = if (durationMs > 0L) sizeBytes * MILLIBITS_PER_BYTE / durationMs else 0L
        val target = if (source > 0L) source / SHRINK_DIVISOR else MAX_BITRATE
        return target.coerceIn(MIN_BITRATE, MAX_BITRATE).toInt()
    }
}
