package com.example.grabclip.domain.trim

import com.example.grabclip.domain.video.VideoQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClipEditTest {
    private val untouched: ClipEdit = ClipEdit.untouched(TrimSelection.whole(35_000L))

    private val source: VideoQuality = VideoQuality(isAudioOnly = false, height = 1080, resolution = 1080, sizeBytes = 1L)

    @Test
    fun anyChoiceCountsAsAChange() {
        assertFalse(untouched.isChanged)
        assertTrue(untouched.copy(isSmaller = true).isChanged)
        assertTrue(untouched.copy(sound = ClipSound.MUTE).isChanged)
        assertTrue(untouched.copy(selection = untouched.selection.withStart(5_000L)).isChanged)
    }

    @Test
    fun onlyATrimIsAPlainCut() {
        assertTrue(untouched.copy(selection = untouched.selection.withStart(5_000L)).isPlainCut)
        assertFalse(untouched.copy(isSmaller = true).isPlainCut)
        assertFalse(untouched.copy(sound = ClipSound.MUTE).isPlainCut)
    }

    @Test
    fun qualityFollowsTheChoices() {
        assertEquals(source, untouched.qualityOf(source))
        assertEquals(480, untouched.copy(isSmaller = true).qualityOf(source).resolution)
        assertEquals(360, untouched.copy(isSmaller = true).qualityOf(source.copy(resolution = 360)).resolution)
        assertTrue(untouched.copy(sound = ClipSound.ONLY).qualityOf(source).isAudioOnly)
    }

    @Test
    fun soundOnlyIgnoresTheSmallerChoice() {
        assertFalse(untouched.copy(isSmaller = true, sound = ClipSound.ONLY).isShrunk)
    }
}
