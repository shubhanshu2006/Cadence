package com.cadence.web

import com.metrolist.innertube.YouTube
import com.metrolist.innertube.models.YouTubeClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.util.Collections
import java.util.LinkedHashMap

object StreamUrlResolver {
    @JvmStatic
    @JvmOverloads
    fun resolveBlocking(videoId: String, failedUrl: String? = null): String? = runBlocking {
        withTimeoutOrNull(12000L) { resolveStreamUrl(videoId, failedUrl) }
    }

    // Cache for playback tracking URLs mapping videoId -> videostatsPlaybackUrl
    val playbackTrackingCache = Collections.synchronizedMap(
        object : LinkedHashMap<String, String>(100, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean {
                return size > 100
            }
        }
    )

    // A failed signed URL does not imply every encoding in that response failed.
    private data class Source(
        val videoId: String,
        val client: YouTubeClient,
        val alternate: String?,
        val created: Long = System.nanoTime()
    )

    private val sources = Collections.synchronizedMap(
        object : LinkedHashMap<String, Source>() {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Source>?) =
                size > 64
        }
    )

    private val clients = listOf(
        YouTubeClient.ANDROID_VR_1_61_48,
        YouTubeClient.IOS,
        YouTubeClient.ANDROID_VR_1_43_32,
        YouTubeClient.ANDROID_NO_SDK,
        YouTubeClient.MOBILE
    )

    suspend fun resolveStreamUrl(videoId: String, failedUrl: String? = null): String? = withContext(Dispatchers.IO) {
        val failed = failedUrl?.let { sources[it] }?.takeIf { it.videoId == videoId }
        if (failed?.alternate != null && System.nanoTime() - failed.created < 300_000_000_000L) {
            sources[failed.alternate] = failed.copy(alternate = null)
            println("CadenceStream switching audio format")
            return@withContext failed.alternate
        }
        for (client in clients) {
            ensureActive()
            if (client == failed?.client) continue
            val response = withTimeoutOrNull(4000L) {
                YouTube.player(videoId = videoId, client = client).getOrNull()
            }
            val status = response?.playabilityStatus?.status
            println("CadenceStream ${client.clientName} ${client.clientVersion} status=$status")
            if (response == null || status != "OK") continue
            val formats = response.streamingData?.adaptiveFormats.orEmpty()
                .filter { it.mimeType.startsWith("audio/") && !it.url.isNullOrBlank() && it.url != failedUrl }
                .sortedByDescending { it.bitrate }
            val primary = formats.firstOrNull() ?: continue
            val url = primary.url ?: continue
            val alternatives = formats.filter { it.url != url }
            val alternate = alternatives.firstOrNull {
                it.mimeType.substringBefore(";") != primary.mimeType.substringBefore(";")
            } ?: alternatives.firstOrNull()
            println("CadenceStream audio=${primary.itag} fallback=${alternate?.itag}")
            sources[url] = Source(videoId, client, alternate?.url)
            response.playbackTracking?.videostatsPlaybackUrl?.baseUrl?.let {
                playbackTrackingCache[videoId] = it
            }
            return@withContext url
        }
        null
    }
}
