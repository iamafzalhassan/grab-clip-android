package com.example.grabclip.domain.trim

import org.junit.Assert.assertEquals
import org.junit.Test

class SmallerFileTest {
    @Test
    fun bitrateIsHalfTheSource() {
        assertEquals(600_000, SmallerFile.bitrate(durationMs = 10_000L, sizeBytes = 1_500_000L))
    }

    @Test
    fun bitrateStaysWithinItsLimits() {
        assertEquals(1_000_000, SmallerFile.bitrate(durationMs = 10_000L, sizeBytes = 50_000_000L))
        assertEquals(100_000, SmallerFile.bitrate(durationMs = 10_000L, sizeBytes = 100_000L))
    }

    @Test
    fun unknownSizeOrLengthUsesTheHighestLimit() {
        assertEquals(1_000_000, SmallerFile.bitrate(durationMs = 0L, sizeBytes = 1_500_000L))
        assertEquals(1_000_000, SmallerFile.bitrate(durationMs = 10_000L, sizeBytes = 0L))
    }
}
