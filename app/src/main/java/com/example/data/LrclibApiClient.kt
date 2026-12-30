package com.example.data

import android.util.Log
import com.example.core.state.CleanedTrackQuery
import com.example.core.state.LyricsCandidate
import com.example.core.state.LyricsEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Lightweight client for the public LRCLIB API (no API key needed).
 * Uses UTF-8 decoding so Bangla and other non-Latin lyrics are preserved cleanly.
 */
object LrclibApiClient {

    private const val TAG = "LrclibApiClient"
    private const val BASE_URL = "https://lrclib.net/api"
    private const val USER_AGENT = "ShurMusic/1.0 (https://lrclib.net)"
    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 10_000

    suspend fun findBestLyrics(
        cleaned: CleanedTrackQuery,
        albumName: String,
        durationSeconds: Int
    ): LyricsCandidate? = withContext(Dispatchers.IO) {
        var lastError: IOException? = null

        // 1. Try exact lookup first when both title and artist are known.
        if (cleaned.title.isNotBlank() && cleaned.artist.isNotBlank()) {
            try {
                val exact = fetchExact(
                    title = cleaned.title,
                    artist = cleaned.artist,
                    album = albumName,
                    durationSeconds = durationSeconds
                )
                if (exact != null && (exact.hasSynced || exact.hasPlain || exact.isInstrumental)) {
                    return@withContext exact
                }
            } catch (e: IOException) {
                lastError = e
                Log.w(TAG, "Exact LRCLIB lookup failed: ${e.message}")
            }
        }

        // 2. Search with cleaned title + artist.
        val primaryQuery = cleaned.searchQuery.ifBlank { cleaned.title }
        if (primaryQuery.isNotBlank()) {
            try {
                val matches = search(primaryQuery)
                val best = LyricsEngine.pickBestCandidate(matches, durationSeconds)
                if (best != null) return@withContext best
            } catch (e: IOException) {
                lastError = e
                Log.w(TAG, "Primary LRCLIB search failed: ${e.message}")
            }
        }

        // 3. Fallback: search with cleaned title alone (helps YouTube uploads with channel names).
        if (cleaned.title.isNotBlank() && !cleaned.title.equals(primaryQuery, ignoreCase = true)) {
            try {
                val matches = search(cleaned.title)
                val best = LyricsEngine.pickBestCandidate(matches, durationSeconds)
                if (best != null) return@withContext best
            } catch (e: IOException) {
                lastError = e
                Log.w(TAG, "Fallback LRCLIB title search failed: ${e.message}")
            }
        }

        if (lastError != null) throw lastError
        null
    }

    suspend fun search(query: String): List<LyricsCandidate> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()
        val encoded = URLEncoder.encode(trimmed, "UTF-8")
        val body = executeGet("$BASE_URL/search?q=$encoded") ?: return@withContext emptyList()
        parseSearchArray(body)
    }

    private fun fetchExact(
        title: String,
        artist: String,
        album: String,
        durationSeconds: Int
    ): LyricsCandidate? {
        val params = buildList {
            add("track_name=${URLEncoder.encode(title.trim(), "UTF-8")}")
            add("artist_name=${URLEncoder.encode(artist.trim(), "UTF-8")}")
            if (album.isNotBlank() && !album.equals("YouTube", ignoreCase = true) &&
                !album.equals("Unknown Album", ignoreCase = true)
            ) {
                add("album_name=${URLEncoder.encode(album.trim(), "UTF-8")}")
            }
            if (durationSeconds > 0) {
                add("duration=$durationSeconds")
            }
        }
        val body = executeGet("$BASE_URL/get?${params.joinToString("&")}") ?: return null
        return parseCandidateObject(JSONObject(body))
    }

    private fun executeGet(urlString: String): String? {
        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/json; charset=utf-8")
        }
        return try {
            val code = connection.responseCode
            when (code) {
                HttpURLConnection.HTTP_OK -> {
                    connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                }
                HttpURLConnection.HTTP_NOT_FOUND -> null
                else -> {
                    Log.w(TAG, "LRCLIB HTTP $code for $urlString")
                    throw IOException("LRCLIB returned HTTP $code")
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    internal fun parseSearchArray(jsonText: String): List<LyricsCandidate> {
        val trimmed = jsonText.trim()
        if (trimmed.isEmpty()) return emptyList()
        val array = JSONArray(trimmed)
        val results = ArrayList<LyricsCandidate>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            parseCandidateObject(obj)?.let(results::add)
        }
        return results
    }

    internal fun parseCandidateObject(obj: JSONObject): LyricsCandidate? {
        val trackName = obj.optString("trackName").ifBlank { obj.optString("name") }.trim()
        val artistName = obj.optString("artistName").trim()
        if (trackName.isEmpty() && artistName.isEmpty()) return null
        val id = if (obj.has("id") && !obj.isNull("id")) obj.optLong("id") else null
        val albumName = obj.optString("albumName").trim()
        val durationSec = if (obj.has("duration") && !obj.isNull("duration")) {
            obj.optDouble("duration", 0.0).toInt().coerceAtLeast(0)
        } else {
            0
        }
        val instrumental = obj.optBoolean("instrumental", false)
        val synced = if (obj.has("syncedLyrics") && !obj.isNull("syncedLyrics")) {
            obj.optString("syncedLyrics").takeIf { it.isNotBlank() }
        } else {
            null
        }
        val plain = if (obj.has("plainLyrics") && !obj.isNull("plainLyrics")) {
            obj.optString("plainLyrics").takeIf { it.isNotBlank() }
        } else {
            null
        }
        return LyricsCandidate(
            lrclibId = id,
            trackName = trackName,
            artistName = artistName,
            albumName = albumName,
            durationSeconds = durationSec,
            isInstrumental = instrumental,
            syncedLyrics = synced,
            plainLyrics = plain
        )
    }
}
