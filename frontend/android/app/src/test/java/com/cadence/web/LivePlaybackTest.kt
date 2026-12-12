package com.cadence.web

import java.net.HttpURLConnection
import java.net.URL
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class LivePlaybackTest {
    @Test fun selectedStreamServesAudio() {
        val id = System.getenv("CADENCE_TEST_VIDEO")
        assumeTrue(!id.isNullOrBlank())
        val url = checkNotNull(StreamUrlResolver.resolveBlocking(id!!))
        checkAudio(url)
        val replacement = checkNotNull(StreamUrlResolver.resolveBlocking(id, url))
        check(replacement != url)
        checkAudio(replacement)
    }

    private fun checkAudio(url: String) {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.setRequestProperty("Range", "bytes=0-1023")
        conn.readTimeout = 8000
        conn.connectTimeout = 8000
        try {
            assertTrue("HTTP ${conn.responseCode}", conn.responseCode in listOf(200, 206))
            assertTrue(conn.contentType.startsWith("audio/"))
            conn.inputStream.use { assertTrue(it.read() >= 0) }
        } finally {
            conn.disconnect()
        }
    }
}
