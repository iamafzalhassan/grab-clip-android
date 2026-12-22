package com.example.grabclip.domain.trim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrimSelectionTest {
    private val whole: TrimSelection = TrimSelection.whole(35_000L)

    @Test
    fun aVideoOfOneSecondOrLessCannotBeTrimmed() {
        assertFalse(TrimSelection.whole(600L).isTrimmable)
        assertFalse(TrimSelection.whole(1_000L).isTrimmable)
        assertTrue(TrimSelection.whole(1_001L).isTrimmable)
        assertEquals(TrimSelection.whole(600L), TrimSelection.whole(600L).withStart(300L).withEnd(400L))
    }

    @Test
    fun clampKeepsAPositionInsideTheSelection() {
        val selection = whole.withStart(12_000L).withEnd(30_000L)

        assertEquals(12_000L, selection.clamp(3_000L))
        assertEquals(20_000L, selection.clamp(20_000L))
        assertEquals(30_000L, selection.clamp(34_000L))
    }

    @Test
    fun handlesNeverComeCloserThanOneSecond() {
        val selection = whole.withEnd(10_000L)

        assertEquals(9_000L, selection.withStart(20_000L).startMs)
        assertEquals(1_000L, selection.withEnd(-5L).endMs)
    }

    @Test
    fun handlesStayInsideTheVideo() {
        assertEquals(0L, whole.withStart(-200L).startMs)
        assertEquals(35_000L, whole.withEnd(90_000L).endMs)
    }

    @Test
    fun wholeIsNotTrimmedUntilAHandleMoves() {
        assertFalse(whole.isTrimmed)
        assertTrue(whole.withStart(1L).isTrimmed)
        assertTrue(whole.withEnd(34_999L).isTrimmed)
        assertFalse(whole.withStart(5_000L).withStart(0L).isTrimmed)
    }
}
