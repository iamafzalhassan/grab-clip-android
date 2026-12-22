package com.example.grabclip.domain.link

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VideoLinkParserTest {
    @Test
    fun facebookVideoLinksAreRecognised() {
        assertEquals(VideoSource.FACEBOOK, VideoLinkParser.parse("https://fb.watch/abc123/")?.source)
        assertEquals(VideoSource.FACEBOOK, VideoLinkParser.parse("https://www.facebook.com/watch/?v=123456")?.source)
        assertEquals(VideoSource.FACEBOOK, VideoLinkParser.parse("https://www.facebook.com/share/v/1AbCdEf/")?.source)
        assertEquals(VideoSource.FACEBOOK, VideoLinkParser.parse("https://www.facebook.com/reel/987654321")?.source)
        assertEquals(VideoSource.FACEBOOK, VideoLinkParser.parse("https://m.facebook.com/story.php?story_fbid=1&id=2")?.source)
    }

    @Test
    fun instagramVideoLinksAreRecognised() {
        assertEquals(VideoSource.INSTAGRAM, VideoLinkParser.parse("https://www.instagram.com/reel/Cxyz123/")?.source)
        assertEquals(VideoSource.INSTAGRAM, VideoLinkParser.parse("https://www.instagram.com/p/Cxyz123/")?.source)
        assertEquals(VideoSource.INSTAGRAM, VideoLinkParser.parse("https://instagram.com/reels/Cxyz123")?.source)
    }

    @Test
    fun linkIsFoundInsideSurroundingText() {
        val link = VideoLinkParser.parse("Check this out https://www.instagram.com/reel/Cxyz123/?igsh=abc.")

        assertEquals(VideoLink(url = "https://www.instagram.com/reel/Cxyz123/?igsh=abc", source = VideoSource.INSTAGRAM), link)
    }

    @Test
    fun pagesThatAreNotVideosAreRejected() {
        assertNull(VideoLinkParser.parse("https://www.youtube.com/@somechannel"))
        assertNull(VideoLinkParser.parse("https://www.youtube.com/watch"))
        assertNull(VideoLinkParser.parse("https://www.instagram.com/someuser/"))
        assertNull(VideoLinkParser.parse("https://www.instagram.com/reels/"))
        assertNull(VideoLinkParser.parse("https://www.facebook.com/somepage"))
        assertNull(VideoLinkParser.parse("https://www.facebook.com/watch/"))
        assertNull(VideoLinkParser.parse("https://www.tiktok.com/@someuser"))
        assertNull(VideoLinkParser.parse("https://www.tiktok.com/@someuser/video/"))
        assertNull(VideoLinkParser.parse("https://vm.tiktok.com/"))
        assertNull(VideoLinkParser.parse("https://x.com/someuser"))
        assertNull(VideoLinkParser.parse("https://www.reddit.com/r/videos/"))
        assertNull(VideoLinkParser.parse("https://www.pinterest.com/someuser/board/"))
        assertNull(VideoLinkParser.parse("https://notpinterest.com/pin/123456/"))
    }

    @Test
    fun pinterestVideoLinksAreRecognised() {
        assertEquals(VideoSource.PINTEREST, VideoLinkParser.parse("https://www.pinterest.com/pin/123456789/")?.source)
        assertEquals(VideoSource.PINTEREST, VideoLinkParser.parse("https://in.pinterest.com/pin/123456789/")?.source)
        assertEquals(VideoSource.PINTEREST, VideoLinkParser.parse("https://www.pinterest.co.uk/pin/123456789/")?.source)
        assertEquals(VideoSource.PINTEREST, VideoLinkParser.parse("https://pin.it/abc123")?.source)
    }

    @Test
    fun redditVideoLinksAreRecognised() {
        assertEquals(VideoSource.REDDIT, VideoLinkParser.parse("https://www.reddit.com/r/videos/comments/abc123/some_title/")?.source)
        assertEquals(VideoSource.REDDIT, VideoLinkParser.parse("https://old.reddit.com/r/videos/comments/abc123/some_title/")?.source)
        assertEquals(VideoSource.REDDIT, VideoLinkParser.parse("https://www.reddit.com/r/videos/s/AbC123")?.source)
        assertEquals(VideoSource.REDDIT, VideoLinkParser.parse("https://v.redd.it/abc123")?.source)
    }

    @Test
    fun textWithoutSupportedLinkIsRejected() {
        assertNull(VideoLinkParser.parse(null))
        assertNull(VideoLinkParser.parse(""))
        assertNull(VideoLinkParser.parse("just some copied words"))
        assertNull(VideoLinkParser.parse("https://vimeo.com/123456"))
    }

    @Test
    fun theFirstSupportedLinkWins() {
        val link = VideoLinkParser.parse("https://example.com/page https://youtu.be/first https://youtu.be/second")

        assertEquals("https://youtu.be/first", link?.url)
    }

    @Test
    fun tikTokVideoLinksAreRecognised() {
        assertEquals(VideoSource.TIKTOK, VideoLinkParser.parse("https://www.tiktok.com/@someuser/video/7300000000000000000")?.source)
        assertEquals(VideoSource.TIKTOK, VideoLinkParser.parse("https://www.tiktok.com/@someuser/video/7300000000000000000?is_from_webapp=1&sender_device=pc")?.source)
        assertEquals(VideoSource.TIKTOK, VideoLinkParser.parse("https://vm.tiktok.com/ZMabc123/")?.source)
        assertEquals(VideoSource.TIKTOK, VideoLinkParser.parse("https://vt.tiktok.com/ZSabc123/")?.source)
        assertEquals(VideoSource.TIKTOK, VideoLinkParser.parse("https://www.tiktok.com/t/ZTabc123/")?.source)
        assertEquals(VideoSource.TIKTOK, VideoLinkParser.parse("https://m.tiktok.com/v/7300000000000000000.html")?.source)
    }

    @Test
    fun xVideoLinksAreRecognised() {
        assertEquals(VideoSource.X, VideoLinkParser.parse("https://x.com/someuser/status/1234567890?s=20")?.source)
        assertEquals(VideoSource.X, VideoLinkParser.parse("https://twitter.com/someuser/status/1234567890")?.source)
        assertEquals(VideoSource.X, VideoLinkParser.parse("https://mobile.twitter.com/someuser/status/1234567890")?.source)
    }

    @Test
    fun youTubeVideoLinksAreRecognised() {
        assertEquals(VideoSource.YOUTUBE, VideoLinkParser.parse("https://www.youtube.com/watch?v=dQw4w9WgXcQ")?.source)
        assertEquals(VideoSource.YOUTUBE, VideoLinkParser.parse("https://youtu.be/dQw4w9WgXcQ?si=abc")?.source)
        assertEquals(VideoSource.YOUTUBE, VideoLinkParser.parse("https://m.youtube.com/shorts/abc123")?.source)
        assertEquals(VideoSource.YOUTUBE, VideoLinkParser.parse("https://music.youtube.com/watch?v=abc123&list=xyz")?.source)
        assertEquals(VideoSource.YOUTUBE, VideoLinkParser.parse("HTTPS://WWW.YOUTUBE.COM/watch?v=abc123")?.source)
    }
}
