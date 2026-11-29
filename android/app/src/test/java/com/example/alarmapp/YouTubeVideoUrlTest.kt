package com.example.alarmapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class YouTubeVideoUrlTest {
    @Test
    fun extractsIdsFromSupportedVideoUrlFormats() {
        assertEquals("dQw4w9WgXcQ", YouTubeVideoUrl.extractVideoId("youtube.com/watch?v=dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", YouTubeVideoUrl.extractVideoId("https://youtu.be/dQw4w9WgXcQ?si=share"))
        assertEquals("dQw4w9WgXcQ", YouTubeVideoUrl.extractVideoId("https://www.youtube.com/shorts/dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", YouTubeVideoUrl.extractVideoId("https://m.youtube.com/embed/dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", YouTubeVideoUrl.extractVideoId("https://youtube.com/live/dQw4w9WgXcQ"))
    }

    @Test
    fun rejectsNonYoutubeHostsAndNonVideoLinks() {
        assertNull(YouTubeVideoUrl.extractVideoId("https://youtube.com.evil.example/watch?v=dQw4w9WgXcQ"))
        assertNull(YouTubeVideoUrl.extractVideoId("https://youtube.com/channel/UC123"))
        assertNull(YouTubeVideoUrl.extractVideoId("https://youtu.be/not-a-video-id"))
        assertNull(YouTubeVideoUrl.extractVideoId("not a url"))
    }
}
