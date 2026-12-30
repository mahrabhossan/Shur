package com.example.online

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.util.Log
import com.example.core.model.Track
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException
import org.schabi.newpipe.extractor.exceptions.ExtractionException
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.exceptions.SignInConfirmNotBotException
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamExtractor
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.GZIPInputStream

/**
 * Single-file YouTube audio integration powered by TeamNewPipe NewPipeExtractor (v0.27.1, Java 17).
 * Kept in one file so updating extractor versions or workarounds stays simple.
 *
 * Simple end-to-end flow (streaming only, NO downloads):
 * 1. Check internet and the user's "Wi-Fi only" switch before any network call.
 * 2. Initialize NewPipeExtractor once with a lightweight HttpURLConnection Downloader.
 * 3. Search YouTube via SearchExtractor (and fetch live autocomplete via SuggestionExtractor).
 * 4. Just before playing a song, fetch a fresh audio-only stream URL via StreamExtractor
 *    so expired preloaded links are never reused.
 * 5. Compute the real expiry timestamp from the stream's "expire=" query parameter (with a safety
 *    buffer and short fallback TTL) and drop expired URLs immediately.
 * 6. Log the real exception and HTTP status code to Logcat on every network/extraction failure
 *    and return friendly error messages instead of crashing.
 */
object YouTubeAudioSource {

    private const val TAG = "YouTubeAudioSource"
    const val ID_PREFIX = "yt:"
    const val MAX_STREAM_RETRIES = 2
    const val MIN_SUGGESTION_CHARS = 2
    private const val MAX_SUGGESTIONS = 8

    // Conservative fallback TTL if a YouTube stream URL has no explicit "expire" parameter.
    private const val DEFAULT_STREAM_CACHE_TTL_MS = 10L * 60L * 1000L
    // Refresh/invalidate URLs slightly before YouTube's expiry timestamp to avoid 403 mid-start.
    private const val EXPIRY_SAFETY_BUFFER_MS = 60L * 1000L

    private data class CachedStream(
        val resolved: ResolvedAudioStream,
        val expiresAtMs: Long
    )

    data class ResolvedAudioStream(
        val track: Track,
        val streamUrl: String,
        val mimeType: String?,
        val expiresAtMs: Long = System.currentTimeMillis() + DEFAULT_STREAM_CACHE_TTL_MS
    )

    sealed class Outcome<out T> {
        data class Success<T>(val value: T) : Outcome<T>()
        data class Failure(
            val message: String,
            val httpStatusCode: Int? = null,
            val isRetryable: Boolean = true
        ) : Outcome<Nothing>()
    }

    sealed class NetworkCheck {
        data object Allowed : NetworkCheck()
        data class Blocked(val message: String) : NetworkCheck()
    }

    @Volatile
    private var initialized = false
    private val initLock = Any()
    private val streamCache = ConcurrentHashMap<String, CachedStream>()
    private val relatedCache = ConcurrentHashMap<String, List<Track>>()
    private val inFlightStreams = ConcurrentHashMap<String, Deferred<Outcome<ResolvedAudioStream>>>()

    /** Custom exception carrying the real HTTP status code when NewPipe requests fail with HTTP >= 400. */
    class HttpStatusException(val statusCode: Int, message: String) : IOException("HTTP $statusCode: $message")

    /** Returns true when a Track represents an online YouTube item rather than a local file. */
    fun isYouTubeTrack(trackId: String?): Boolean =
        trackId != null && trackId.startsWith(ID_PREFIX)

    /** Builds a canonical YouTube watch URL from our internal "yt:<videoId>" track ID. */
    fun watchUrlForId(trackId: String): String {
        val rawId = trackId.removePrefix(ID_PREFIX)
        return "https://www.youtube.com/watch?v=$rawId"
    }

    /**
     * Parses YouTube's `expire=<epochSeconds>` query parameter if present and caps the
     * usable lifetime conservatively so stale/expired stream URLs are never reused.
     */
    fun computeExpiryMs(streamUrl: String, nowMs: Long = System.currentTimeMillis()): Long {
        val fallbackExpiry = nowMs + DEFAULT_STREAM_CACHE_TTL_MS
        val expireSec = parseQueryParamLong(streamUrl, "expire") ?: return fallbackExpiry
        val rawExpiryMs = expireSec * 1000L
        val safeExpiryMs = rawExpiryMs - EXPIRY_SAFETY_BUFFER_MS
        return minOf(fallbackExpiry, safeExpiryMs)
    }

    /** Returns true if a stream URL has already expired or is within the safety buffer. */
    fun isStreamUrlExpired(streamUrl: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        val expireSec = parseQueryParamLong(streamUrl, "expire") ?: return false
        return nowMs >= (expireSec * 1000L - EXPIRY_SAFETY_BUFFER_MS)
    }

    /** Returns true if a resolved audio stream should be refreshed before playback. */
    fun isStreamExpired(resolved: ResolvedAudioStream, nowMs: Long = System.currentTimeMillis()): Boolean {
        return nowMs >= resolved.expiresAtMs || isStreamUrlExpired(resolved.streamUrl, nowMs)
    }

    private fun parseQueryParamLong(url: String, paramName: String): Long? {
        val queryStart = url.indexOf('?')
        if (queryStart < 0 || queryStart == url.lastIndex) return null
        val fragmentStart = url.indexOf('#', queryStart + 1)
        val query = if (fragmentStart >= 0) {
            url.substring(queryStart + 1, fragmentStart)
        } else {
            url.substring(queryStart + 1)
        }
        val prefix = "$paramName="
        for (part in query.split('&')) {
            if (part.startsWith(prefix)) {
                return part.substring(prefix.length).toLongOrNull()
            }
        }
        return null
    }

    /** Extracts an HTTP status code (e.g. 403, 404, 429) from a throwable cause chain when available. */
    fun extractHttpStatusCode(error: Throwable?): Int? {
        var current = error
        var depth = 0
        while (current != null && depth < 12) {
            if (current is HttpStatusException) return current.statusCode
            if (current is ReCaptchaException) return 429
            // Avoid tight dependency coupling while still reading Media3 HttpDataSource responseCode.
            try {
                val field = current.javaClass.getField("responseCode")
                val value = field.get(current)
                if (value is Int && value in 100..599) return value
            } catch (_: Exception) {
            }
            val msg = current.message.orEmpty()
            HTTP_CODE_REGEX.find(msg)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { code ->
                if (code in 400..599) return code
            }
            current = current.cause
            depth++
        }
        return null
    }

    /** Returns false for errors that retrying immediately cannot fix (e.g. YouTube anti-bot IP block). */
    fun isRetryableError(error: Throwable): Boolean = when (error) {
        is SignInConfirmNotBotException,
        is ReCaptchaException,
        is ContentNotAvailableException -> false
        else -> true
    }

    /**
     * Step 1: Checks whether the app is allowed to use the network right now.
     * Respects the user's "Wi-Fi only" toggle before searching or streaming audio.
     */
    fun checkNetwork(context: Context, wifiOnly: Boolean): NetworkCheck {
        val cm = context.getSystemService(ConnectivityManager::class.java)
            ?: return NetworkCheck.Blocked("Network status unavailable on this device.")

        val activeNetwork = cm.activeNetwork
            ?: return NetworkCheck.Blocked("No internet connection. Connect and try again.")
        val caps = cm.getNetworkCapabilities(activeNetwork)
            ?: return NetworkCheck.Blocked("No internet connection. Connect and try again.")

        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        if (!hasInternet) {
            return NetworkCheck.Blocked("No internet connection. Connect and try again.")
        }

        val onWifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        if (wifiOnly && !onWifi) {
            return NetworkCheck.Blocked("Wi-Fi only is on. Connect to Wi-Fi or turn the switch off.")
        }

        return NetworkCheck.Allowed
    }

    /**
     * Step 2: Initializes NewPipeExtractor once using our built-in HttpURLConnection Downloader.
     * Thread-safe and safe to call repeatedly.
     */
    private fun ensureInitialized() {
        if (initialized) return
        synchronized(initLock) {
            if (!initialized) {
                NewPipe.init(SimpleHttpDownloader())
                initialized = true
            }
        }
    }

    /**
     * Fetches YouTube autocomplete suggestions via NewPipeExtractor's SuggestionExtractor.
     * Returns empty immediately for queries shorter than [MIN_SUGGESTION_CHARS].
     */
    suspend fun getSearchSuggestions(
        context: Context,
        query: String,
        wifiOnly: Boolean
    ): Outcome<List<String>> = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.length < MIN_SUGGESTION_CHARS) {
            return@withContext Outcome.Success(emptyList())
        }

        when (val check = checkNetwork(context, wifiOnly)) {
            is NetworkCheck.Blocked -> return@withContext Outcome.Failure(check.message, isRetryable = false)
            NetworkCheck.Allowed -> Unit
        }

        try {
            ensureInitialized()
            val suggestionExtractor = ServiceList.YouTube.suggestionExtractor
            val raw = suggestionExtractor.suggestionList(cleanQuery)
            val cleaned = raw
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinctBy { it.lowercase() }
                .take(MAX_SUGGESTIONS)
            Outcome.Success(cleaned)
        } catch (e: Exception) {
            val httpCode = extractHttpStatusCode(e)
            Log.e(
                TAG,
                "YouTube suggestions failed for query='$cleanQuery' httpCode=${httpCode ?: "none"} exception=${e.javaClass.simpleName}: ${e.message}",
                e
            )
            Outcome.Failure(friendlyErrorMessage(e, httpCode), httpCode, isRetryableError(e))
        }
    }

    /**
     * Step 3: Searches YouTube videos matching [query] and maps playable results to Track.
     * Results keep their watch URL in contentUri until the user actually plays a track.
     */
    suspend fun searchSongs(
        context: Context,
        query: String,
        wifiOnly: Boolean
    ): Outcome<List<Track>> = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) {
            return@withContext Outcome.Success(emptyList())
        }

        when (val check = checkNetwork(context, wifiOnly)) {
            is NetworkCheck.Blocked -> return@withContext Outcome.Failure(check.message, isRetryable = false)
            NetworkCheck.Allowed -> Unit
        }

        try {
            ensureInitialized()

            // Ask NewPipeExtractor for YouTube video search results only.
            val extractor = ServiceList.YouTube.getSearchExtractor(
                cleanQuery,
                listOf(YoutubeSearchQueryHandlerFactory.VIDEOS),
                ""
            )
            extractor.fetchPage()

            val tracks = extractor.initialPage.items
                .filterIsInstance<StreamInfoItem>()
                .filter { item ->
                    item.url.isNotBlank() &&
                        item.streamType != StreamType.LIVE_STREAM &&
                        item.streamType != StreamType.AUDIO_LIVE_STREAM &&
                        item.duration > 0L
                }
                .map { item -> item.toOnlineTrack() }

            Outcome.Success(tracks)
        } catch (e: Exception) {
            val httpCode = extractHttpStatusCode(e)
            Log.e(
                TAG,
                "YouTube search failed for query='$cleanQuery' httpCode=${httpCode ?: "none"} exception=${e.javaClass.simpleName}: ${e.message}",
                e
            )
            Outcome.Failure(friendlyErrorMessage(e, httpCode), httpCode, isRetryableError(e))
        }
    }

    /**
     * Returns a non-expired cached stream without performing any network call,
     * removing expired entries so stale preloaded URLs are never reused.
     */
    fun getCachedStream(trackId: String): ResolvedAudioStream? {
        val cached = streamCache[trackId] ?: return null
        val now = System.currentTimeMillis()
        if (now >= cached.expiresAtMs || isStreamExpired(cached.resolved, now)) {
            streamCache.remove(trackId, cached)
            return null
        }
        return cached.resolved
    }

    /**
     * Step 4: Extracts a direct audio-only HTTPS stream URL for a YouTube track.
     * Never writes audio data to disk — only returns the URL for ExoPlayer streaming.
     * When [forceRefresh] is true, bypasses the in-memory cache and always fetches a fresh URL.
     */
    suspend fun resolveAudioStream(
        context: Context,
        track: Track,
        wifiOnly: Boolean,
        forceRefresh: Boolean = false
    ): Outcome<ResolvedAudioStream> = withContext(Dispatchers.IO) {
        when (val check = checkNetwork(context, wifiOnly)) {
            is NetworkCheck.Blocked -> return@withContext Outcome.Failure(check.message, isRetryable = false)
            NetworkCheck.Allowed -> Unit
        }

        val now = System.currentTimeMillis()
        if (!forceRefresh) {
            val cached = streamCache[track.id]
            if (cached != null && now < cached.expiresAtMs && !isStreamExpired(cached.resolved, now)) {
                return@withContext Outcome.Success(cached.resolved)
            } else if (cached != null) {
                streamCache.remove(track.id, cached)
            }
            inFlightStreams[track.id]?.let { existing ->
                val result = existing.await()
                if (result is Outcome.Success && !isStreamExpired(result.value)) {
                    return@withContext result
                }
            }
        } else {
            streamCache.remove(track.id)
        }

        val deferred = CompletableDeferred<Outcome<ResolvedAudioStream>>()
        val previous = if (!forceRefresh) inFlightStreams.putIfAbsent(track.id, deferred) else null
        if (previous != null) {
            return@withContext previous.await()
        }

        try {
            val outcome = extractAudioStreamInternal(track)
            deferred.complete(outcome)
            outcome
        } catch (t: Throwable) {
            val httpCode = extractHttpStatusCode(t)
            Log.e(
                TAG,
                "Audio stream extraction crashed for track=${track.id} httpCode=${httpCode ?: "none"} exception=${t.javaClass.simpleName}: ${t.message}",
                t
            )
            val failure = if (t is Exception) {
                Outcome.Failure(friendlyErrorMessage(t, httpCode), httpCode, isRetryableError(t))
            } else {
                Outcome.Failure("Could not load song from YouTube.", httpCode, isRetryable = true)
            }
            deferred.complete(failure)
            failure
        } finally {
            inFlightStreams.remove(track.id, deferred)
        }
    }

    /**
     * Silently warms the in-memory stream URL cache for the next upcoming online track.
     * Preloaded URLs still get validated for expiry and refreshed on play/failure.
     */
    suspend fun prefetchAudioStream(
        context: Context,
        track: Track,
        wifiOnly: Boolean
    ): Outcome<ResolvedAudioStream> = resolveAudioStream(
        context = context,
        track = track,
        wifiOnly = wifiOnly,
        forceRefresh = false
    )

    private fun extractAudioStreamInternal(track: Track): Outcome<ResolvedAudioStream> {
        val watchUrl = resolveWatchUrl(track)
            ?: return Outcome.Failure("Invalid YouTube track link.")

        return try {
            ensureInitialized()

            val extractor = ServiceList.YouTube.getStreamExtractor(watchUrl)
            extractor.fetchPage()

            // Pick the best audio-only stream (no video track downloaded or streamed).
            val bestAudio = pickBestAudioStream(extractor.audioStreams)
                ?: return Outcome.Failure("No playable audio-only stream found for this song.")

            // Also capture related items from the same page load so Autoplay / Play similar stay snappy.
            val related = extractRelatedTracks(extractor, excludeId = track.id)
            if (related.isNotEmpty()) {
                relatedCache[track.id] = related
            }

            val streamUrl = bestAudio.content
            val nowMs = System.currentTimeMillis()
            val expiresAtMs = computeExpiryMs(streamUrl, nowMs)
            if (expiresAtMs <= nowMs) {
                Log.w(TAG, "Extracted stream URL for ${track.id} is already expired (expiresAtMs=$expiresAtMs, nowMs=$nowMs)")
                return Outcome.Failure("YouTube returned an expired audio link. Please try again.")
            }

            val durationSec = extractor.length.toInt().coerceAtLeast(track.durationSeconds)
            val updatedTrack = track.copy(
                title = extractor.name.orEmpty().ifBlank { track.title },
                artist = extractor.uploaderName.orEmpty().ifBlank { track.artist },
                durationSeconds = durationSec,
                albumArtUri = track.albumArtUri ?: pickBestThumbnail(extractor.thumbnails),
                formatMinimal = bestAudio.format?.suffix?.uppercase() ?: "STREAM",
                formatRetro = bestAudio.format?.suffix?.uppercase() ?: "STREAM",
                mimeType = bestAudio.format?.mimeType.orEmpty()
            )

            val resolved = ResolvedAudioStream(
                track = updatedTrack,
                streamUrl = streamUrl,
                mimeType = bestAudio.format?.mimeType?.takeIf { it.startsWith("audio/") },
                expiresAtMs = expiresAtMs
            )

            streamCache[track.id] = CachedStream(
                resolved = resolved,
                expiresAtMs = expiresAtMs
            )
            Log.d(
                TAG,
                "Resolved audio stream for ${track.id}: format=${bestAudio.format?.suffix} bitrate=${bestAudio.averageBitrate} delivery=${bestAudio.deliveryMethod} ttlSec=${(expiresAtMs - nowMs) / 1000}"
            )
            Outcome.Success(resolved)
        } catch (e: SignInConfirmNotBotException) {
            Log.w(
                TAG,
                "YouTube blocked anonymous playback (SignInConfirmNotBotException) for track=${track.id} url=$watchUrl"
            )
            Outcome.Failure(friendlyErrorMessage(e, null), httpStatusCode = null, isRetryable = false)
        } catch (e: Exception) {
            val httpCode = extractHttpStatusCode(e)
            Log.e(
                TAG,
                "Audio stream extraction failed for track=${track.id} url=$watchUrl httpCode=${httpCode ?: "none"} exception=${e.javaClass.simpleName}: ${e.message}",
                e
            )
            Outcome.Failure(friendlyErrorMessage(e, httpCode), httpCode, isRetryableError(e))
        }
    }

    /**
     * Fetches related YouTube songs for Autoplay and "Play similar" using NewPipeExtractor's
     * StreamExtractor related items, avoiding the seed song and invalid/live entries.
     */
    suspend fun getRelatedSongs(
        context: Context,
        track: Track,
        wifiOnly: Boolean
    ): Outcome<List<Track>> = withContext(Dispatchers.IO) {
        when (val check = checkNetwork(context, wifiOnly)) {
            is NetworkCheck.Blocked -> return@withContext Outcome.Failure(check.message, isRetryable = false)
            NetworkCheck.Allowed -> Unit
        }

        val cached = relatedCache[track.id]
        if (!cached.isNullOrEmpty()) {
            return@withContext Outcome.Success(cached)
        }

        val watchUrl = resolveWatchUrl(track)
            ?: return@withContext Outcome.Failure("Invalid YouTube track link.", isRetryable = false)

        try {
            ensureInitialized()
            val extractor = ServiceList.YouTube.getStreamExtractor(watchUrl)
            extractor.fetchPage()

            val related = extractRelatedTracks(extractor, excludeId = track.id)
            if (related.isEmpty()) {
                return@withContext Outcome.Failure("No similar songs found for \"${track.title}\".", isRetryable = false)
            }
            relatedCache[track.id] = related
            Outcome.Success(related)
        } catch (e: SignInConfirmNotBotException) {
            Log.w(
                TAG,
                "Related tracks blocked by YouTube bot check for track=${track.id}"
            )
            Outcome.Failure(friendlyErrorMessage(e, null), httpStatusCode = null, isRetryable = false)
        } catch (e: Exception) {
            val httpCode = extractHttpStatusCode(e)
            Log.e(
                TAG,
                "Related tracks lookup failed for track=${track.id} httpCode=${httpCode ?: "none"} exception=${e.javaClass.simpleName}: ${e.message}",
                e
            )
            Outcome.Failure(friendlyErrorMessage(e, httpCode), httpCode, isRetryableError(e))
        }
    }

    private fun resolveWatchUrl(track: Track): String? {
        if (track.contentUri.contains("youtube.com/watch") || track.contentUri.contains("youtu.be/")) {
            return track.contentUri
        }
        return if (isYouTubeTrack(track.id)) watchUrlForId(track.id) else null
    }

    private fun extractRelatedTracks(extractor: StreamExtractor, excludeId: String): List<Track> {
        val rawItems = try {
            extractor.relatedItems?.items.orEmpty()
        } catch (e: Exception) {
            Log.w(TAG, "Failed reading related items: ${e.javaClass.simpleName}: ${e.message}")
            emptyList()
        }
        val seen = HashSet<String>()
        seen.add(excludeId)
        return rawItems
            .filterIsInstance<StreamInfoItem>()
            .filter { item ->
                item.url.isNotBlank() &&
                    item.streamType != StreamType.LIVE_STREAM &&
                    item.streamType != StreamType.AUDIO_LIVE_STREAM &&
                    item.duration > 0L
            }
            .map { it.toOnlineTrack() }
            .filter { seen.add(it.id) }
    }

    /** Clears cached stream URLs if a stream expired or the user wants a fresh fetch. */
    fun invalidateStreamCache(trackId: String? = null) {
        if (trackId == null) {
            streamCache.clear()
        } else {
            streamCache.remove(trackId)
        }
    }

    /**
     * Picks a reliable audio-only stream for ExoPlayer:
     * prefers progressive M4A/MP4 HTTPS URLs (universally supported hardware decoder),
     * falling back to Opus/WebM or any valid non-expired HTTPS audio stream.
     */
    private fun pickBestAudioStream(streams: List<AudioStream>): AudioStream? {
        val nowMs = System.currentTimeMillis()
        val usable = streams.filter {
            it.isUrl &&
                it.content.startsWith("https://") &&
                !isStreamUrlExpired(it.content, nowMs)
        }
        if (usable.isEmpty()) return null

        val progressive = usable.filter { it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP }
        val deliveryPool = if (progressive.isNotEmpty()) progressive else usable

        val m4aPreferred = deliveryPool.filter {
            val mime = it.format?.mimeType.orEmpty().lowercase()
            val suffix = it.format?.suffix.orEmpty().lowercase()
            "mp4" in mime || suffix == "m4a"
        }
        val pool = if (m4aPreferred.isNotEmpty()) m4aPreferred else deliveryPool
        return pool.maxByOrNull { it.averageBitrate }
    }

    private fun StreamInfoItem.toOnlineTrack(): Track {
        val videoId = extractVideoId(url) ?: url.hashCode().toString()
        val cleanArtist = uploaderName.orEmpty().ifBlank { "YouTube" }
        val cleanTitle = name.orEmpty().ifBlank { "Untitled track" }
        return Track(
            id = "$ID_PREFIX$videoId",
            title = cleanTitle,
            artist = cleanArtist,
            album = "YouTube",
            year = 0,
            formatMinimal = "STREAM",
            formatRetro = "STREAM",
            durationSeconds = duration.toInt().coerceAtLeast(1),
            folder = "YouTube",
            artworkKey = "",
            contentUri = url,
            albumArtUri = pickBestThumbnail(thumbnails),
            mimeType = "audio/mp4",
            sizeBytes = 0L,
            isCalm = false
        )
    }

    private fun pickBestThumbnail(images: List<org.schabi.newpipe.extractor.Image>?): String? {
        if (images.isNullOrEmpty()) return null
        return images
            .filter { it.url.startsWith("http") }
            .maxByOrNull { it.width * it.height }
            ?.url
    }

    private fun extractVideoId(url: String): String? {
        return try {
            val uri = Uri.parse(url)
            uri.getQueryParameter("v")
                ?: uri.lastPathSegment?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Step 6: Converts technical exceptions into short, plain-language error messages.
     */
    fun friendlyErrorMessage(error: Throwable, httpCode: Int? = null): String {
        val codeSuffix = if (httpCode != null) " (HTTP $httpCode)" else ""
        return when (error) {
            is SignInConfirmNotBotException ->
                "YouTube blocked anonymous playback from this network. Switch Wi-Fi/mobile data, turn off VPN, or try again later."
            is ReCaptchaException -> "YouTube temporarily rate-limited requests$codeSuffix. Try again shortly."
            is UnknownHostException -> "No internet connection. Check Wi-Fi or mobile data."
            is SocketTimeoutException -> "YouTube took too long to respond. Try again."
            is ContentNotAvailableException -> "This song is unavailable, private, or region-locked."
            is ExtractionException -> "Could not read YouTube data right now$codeSuffix."
            is IOException -> "Network error while contacting YouTube$codeSuffix. Please try again."
            else -> error.localizedMessage?.takeIf { it.isNotBlank() }
                ?: "Could not load song from YouTube$codeSuffix."
        }
    }

    private fun safeEndpointForLog(url: String): String {
        return try {
            val parsed = URL(url)
            "${parsed.protocol}://${parsed.host}${parsed.path}"
        } catch (_: Exception) {
            url.substringBefore('?')
        }
    }

    private val HTTP_CODE_REGEX = Regex("\\b(?:HTTP|Response code|status)\\s*[:=]?\\s*([45]\\d\\d)\\b", RegexOption.IGNORE_CASE)

    /**
     * Minimal Downloader required by NewPipeExtractor, built with Android's standard
     * HttpURLConnection so no extra HTTP client dependency is needed.
     */
    private class SimpleHttpDownloader : Downloader() {
        private val userAgent =
            "Mozilla/5.0 (Windows NT 10.0; rv:128.0) Gecko/20100101 Firefox/128.0"
        private val maxRedirects = 5
        private val maxCookies = 64
        private val sessionCookies = ConcurrentHashMap<String, String>()

        private fun buildCookieHeader(explicitCookie: String?): String? {
            if (sessionCookies.isEmpty()) return explicitCookie
            val merged = LinkedHashMap<String, String>()
            for ((name, value) in sessionCookies) {
                merged[name] = value
            }
            if (!explicitCookie.isNullOrBlank()) {
                for (pair in explicitCookie.split(';')) {
                    val idx = pair.indexOf('=')
                    if (idx > 0) {
                        merged[pair.substring(0, idx).trim()] = pair.substring(idx + 1).trim()
                    }
                }
            }
            return merged.entries.joinToString("; ") { "${it.key}=${it.value}" }.ifBlank { null }
        }

        private fun storeSetCookies(host: String?, headers: Map<String, List<String>>) {
            if (host == null || !host.endsWith("youtube.com", ignoreCase = true)) return
            val setCookies = headers.entries
                .firstOrNull { it.key.equals("Set-Cookie", ignoreCase = true) }
                ?.value ?: return
            for (header in setCookies) {
                val firstPart = header.substringBefore(';').trim()
                val idx = firstPart.indexOf('=')
                if (idx <= 0) continue
                val name = firstPart.substring(0, idx).trim()
                val value = firstPart.substring(idx + 1).trim()
                if (name.isEmpty()) continue
                if (value.isEmpty() || header.contains("Max-Age=0", ignoreCase = true)) {
                    sessionCookies.remove(name)
                } else if (sessionCookies.size < maxCookies || sessionCookies.containsKey(name)) {
                    sessionCookies[name] = value
                }
            }
        }

        override fun execute(request: Request): Response {
            var currentUrl = request.url()
            var method = request.httpMethod()
            val bodyBytes = request.dataToSend()
            var redirects = 0

            while (true) {
                val parsedUrl = URL(currentUrl)
                val isYouTubeHost = parsedUrl.host.endsWith("youtube.com", ignoreCase = true)
                val connection = (parsedUrl.openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    requestMethod = method
                    connectTimeout = 15_000
                    readTimeout = 20_000
                    setRequestProperty("User-Agent", userAgent)
                    setRequestProperty("Accept-Encoding", "gzip")

                    var explicitCookie: String? = null
                    for ((name, values) in request.headers()) {
                        if (values.isNotEmpty()) {
                            if (name.equals("Cookie", ignoreCase = true)) {
                                explicitCookie = values.joinToString("; ")
                            } else {
                                setRequestProperty(name, values.joinToString(", "))
                            }
                        }
                    }

                    val finalCookie = if (isYouTubeHost) {
                        buildCookieHeader(explicitCookie)
                    } else {
                        explicitCookie
                    }
                    if (!finalCookie.isNullOrBlank()) {
                        setRequestProperty("Cookie", finalCookie)
                    }

                    if (bodyBytes != null && bodyBytes.isNotEmpty()) {
                        doOutput = true
                        setFixedLengthStreamingMode(bodyBytes.size)
                        outputStream.use { out -> out.write(bodyBytes) }
                    }
                }

                try {
                    val code = connection.responseCode
                    val responseHeaders = connection.headerFields
                        .filterKeys { it != null }
                        .mapKeys { it.key!! }
                    storeSetCookies(parsedUrl.host, responseHeaders)

                    // Follow redirects manually so we know the final URL for Response.latestUrl.
                    if (code in setOf(301, 302, 303, 307, 308) && redirects < maxRedirects) {
                        val location = connection.getHeaderField("Location")
                        if (!location.isNullOrBlank()) {
                            currentUrl = URL(parsedUrl, location).toString()
                            if (code == 303 && method == "POST") {
                                method = "GET"
                            }
                            redirects++
                            continue
                        }
                    }

                    if (code >= 400) {
                        Log.w(
                            TAG,
                            "HTTP error $code (${connection.responseMessage.orEmpty()}) for $method ${safeEndpointForLog(currentUrl)}"
                        )
                    }

                    if (code == 429) {
                        throw ReCaptchaException("reCaptcha Challenge requested (HTTP 429)", currentUrl)
                    }

                    val message = connection.responseMessage.orEmpty()
                    val rawStream = if (code >= 400) connection.errorStream else connection.inputStream
                    val responseBody = if (rawStream != null) {
                        val isGzip = connection.contentEncoding.equals("gzip", ignoreCase = true)
                        val decoded = if (isGzip) GZIPInputStream(rawStream) else rawStream
                        decoded.use { stream ->
                            val out = ByteArrayOutputStream()
                            val buffer = ByteArray(8 * 1024)
                            while (true) {
                                val read = stream.read(buffer)
                                if (read <= 0) break
                                out.write(buffer, 0, read)
                            }
                            out.toString(Charsets.UTF_8.name())
                        }
                    } else {
                        ""
                    }

                    return Response(code, message, responseHeaders, responseBody, currentUrl)
                } finally {
                    connection.disconnect()
                }
            }
        }
    }
}
