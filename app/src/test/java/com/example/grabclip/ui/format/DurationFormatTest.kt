package com.example.grabclip.ui.format

import org.junit.Assert.assertEquals
import org.junit.Test

class DurationFormatTest {
    @Test
    fun formatShowsHoursOnlyWhenThereAreSome() {
        assertEquals("1:02:03", DurationFormat.format(3723))
        assertEquals("59:59", DurationFormat.format(3599))
    }

    @Test
    fun formatShowsMinutesAndPaddedSeconds() {
        assertEquals("0:00", DurationFormat.format(0))
        assertEquals("1:05", DurationFormat.format(65))
        assertEquals("12:48", DurationFormat.format(768))
    }

    @Test
    fun formatTenthsAddsOneDecimal() {
        assertEquals("0:00.0", DurationFormat.formatTenths(-5L))
        assertEquals("0:05.3", DurationFormat.formatTenths(5_390L))
        assertEquals("1:02:03.9", DurationFormat.formatTenths(3_723_900L))
    }

    @Test
    fun formatTreatsANegativeLengthAsZero() {
        assertEquals("0:00", DurationFormat.format(-5))
    }
}
