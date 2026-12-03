package com.cadence.web

import com.getcapacitor.JSArray
import com.getcapacitor.JSObject
import com.getcapacitor.Plugin
import com.getcapacitor.PluginCall
import com.getcapacitor.PluginMethod
import com.getcapacitor.annotation.CapacitorPlugin
import com.metrolist.innertube.YouTube
import com.metrolist.innertube.models.SongItem
import com.metrolist.innertube.models.WatchEndpoint
import kotlinx.coroutines.*

@CapacitorPlugin(name = "MusicCatalog")
class MusicCatalogPlugin : Plugin() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @PluginMethod
    fun search(call: PluginCall) {
        val query = call.getString("query") ?: return call.reject("Missing query")
        respond(call) {
            YouTube.search(query, YouTube.SearchFilter.FILTER_SONG).getOrThrow().items.filterIsInstance<SongItem>()
        }
    }

    @PluginMethod
    fun radio(call: PluginCall) {
        val id = call.getString("videoId") ?: return call.reject("Missing video ID")
        respond(call) {
            YouTube.next(WatchEndpoint(videoId = id, playlistId = "RDAMVM$id"))
                .getOrThrow().items.filter { it.id != id }
        }
    }

    private fun respond(call: PluginCall, lookup: suspend () -> List<SongItem>) {
        scope.launch {
            try {
                val songs = withTimeout(10000) { lookup() }
                val items = JSArray()
                for (song in songs.distinctBy { it.id }) {
                    val artists = JSArray()
                    song.artists.forEach { artists.put(JSObject().put("name", it.name)) }
                    items.put(JSObject().apply {
                        put("id", song.id)
                        put("title", song.title)
                        put("artists", artists)
                        put("thumbnailUrl", song.thumbnail)
                        song.duration?.let { put("durationSeconds", it) }
                    })
                }
                call.resolve(JSObject().put("items", items))
            } catch (error: Exception) {
                call.reject("Music lookup failed", error)
            }
        }
    }

    override fun handleOnDestroy() {
        scope.cancel()
        super.handleOnDestroy()
    }
}
