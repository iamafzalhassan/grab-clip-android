package com.example.grabclip.data.remote

import com.example.grabclip.domain.video.VideoError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class ExtractorErrorsTest {
    @Test
    fun classifyFallsBackToFailed() {
        assertEquals(VideoError.FAILED, ExtractorErrors.classify(null))
        assertEquals(VideoError.FAILED, ExtractorErrors.classify("ERROR: something nobody planned for"))
    }

    @Test
    fun classifyRecognisesAFullDisk() {
        assertEquals(VideoError.NO_SPACE, ExtractorErrors.classify("ERROR: unable to write data: [Errno 28] No space left on device"))
    }

    @Test
    fun classifyRecognisesALinkThatIsNotAVideo() {
        assertEquals(VideoError.UNSUPPORTED, ExtractorErrors.classify("ERROR: Unsupported URL: https://example.com/page"))
        assertEquals(VideoError.UNSUPPORTED, ExtractorErrors.classify("ERROR: [twitter] 123: No video could be found in this tweet"))
        assertEquals(VideoError.UNSUPPORTED, ExtractorErrors.classify("ERROR: [Reddit] abc: No media found"))
    }

    @Test
    fun classifyRecognisesAMissingConnection() {
        assertEquals(VideoError.OFFLINE, ExtractorErrors.classify("ERROR: Unable to download webpage: <urlopen error [Errno 7] No address associated with hostname>"))
        assertEquals(VideoError.OFFLINE, ExtractorErrors.classify("ERROR: [Errno -2] Name or service not known"))
    }

    @Test
    fun classifyRecognisesARemovedVideo() {
        assertEquals(VideoError.UNAVAILABLE, ExtractorErrors.classify("ERROR: [youtube] abc123: Video unavailable"))
    }

    @Test
    fun classifyRecognisesAVideoThatNeedsAnAccount() {
        assertEquals(VideoError.LOGIN_REQUIRED, ExtractorErrors.classify("ERROR: [Instagram] abc: Requested content is not available, rate-limit reached or login required"))
        assertEquals(VideoError.LOGIN_REQUIRED, ExtractorErrors.classify("ERROR: [youtube] abc: Sign in to confirm your age"))
    }

    @Test
    fun isOutOfSpaceLooksThroughEveryCause() {
        val full = IOException("write failed: ENOSPC (No space left on device)")

        assertTrue(ExtractorErrors.isOutOfSpace(full))
        assertTrue(ExtractorErrors.isOutOfSpace(IOException("muxer error", IllegalStateException(full))))
        assertFalse(ExtractorErrors.isOutOfSpace(IOException("permission denied")))
        assertFalse(ExtractorErrors.isOutOfSpace(IOException()))
    }
}
