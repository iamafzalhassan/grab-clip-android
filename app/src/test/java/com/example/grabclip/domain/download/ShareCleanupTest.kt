package com.example.grabclip.domain.download

import com.example.grabclip.domain.video.VideoQuality
import org.junit.Assert.assertEquals
import org.junit.Test

class ShareCleanupTest {
    @Test
    fun aKeptVideoSharedWholeStaysAndItsUnusedClipGoes() {
        val full = video(isKept = true, uri = "content://full")
        val clip = video(isKept = true, uri = "content://clip")

        assertEquals(emptySet<String>(), ShareCleanup.locationsToDelete(clip = null, shared = full, video = full))
        assertEquals(setOf("content://clip"), ShareCleanup.locationsToDelete(clip = clip, shared = full, video = full))
    }

    @Test
    fun aPathIsPreferredOverAUri() {
        val full = video(isKept = false, uri = "content://full").copy(path = "/storage/full.mp4")

        assertEquals(setOf("/storage/full.mp4"), ShareCleanup.locationsToDelete(clip = null, shared = full, video = full))
    }

    @Test
    fun keepingLeavesOnlyTheSharedClip() {
        val full = video(isKept = true, uri = "content://full")
        val clip = video(isKept = true, uri = "content://clip")

        assertEquals(setOf("content://full"), ShareCleanup.locationsToDelete(clip = clip, shared = clip, video = full))
    }

    @Test
    fun notKeepingRemovesEverything() {
        val full = video(isKept = false, uri = "content://full")
        val clip = video(isKept = false, uri = "content://clip")

        assertEquals(setOf("content://full", "content://clip"), ShareCleanup.locationsToDelete(clip = clip, shared = clip, video = full))
    }

    private fun video(isKept: Boolean, uri: String): DownloadedVideo = DownloadedVideo(
        isKept = isKept,
        sizeBytes = 1L,
        mimeType = "video/mp4",
        path = "",
        title = "Title",
        uri = uri,
        quality = VideoQuality(isAudioOnly = false, height = 720, resolution = 720, sizeBytes = 1L),
    )
}
