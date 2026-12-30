package com.example.core.state

/**
 * A single timestamped line parsed from an LRC synced-lyrics string.
 */
data class LyricLine(
    val timestampMs: Long,
    val text: String
)

/**
 * A lyrics match returned by LRCLIB (or restored from the offline Room cache).
 */
data class LyricsCandidate(
    val lrclibId: Long?,
    val trackName: String,
    val artistName: String,
    val albumName: String,
    val durationSeconds: Int,
    val isInstrumental: Boolean,
    val syncedLyrics: String?,
    val plainLyrics: String?
) {
    val hasSynced: Boolean get() = !syncedLyrics.isNullOrBlank()
    val hasPlain: Boolean get() = !plainLyrics.isNullOrBlank()
}

/**
 * Offline cached lyrics record stored locally per track ID, including timing offset.
 */
data class CachedLyrics(
    val trackId: String,
    val lrclibId: Long?,
    val matchedTitle: String,
    val matchedArtist: String,
    val albumName: String,
    val syncedLyrics: String?,
    val plainLyrics: String?,
    val isInstrumental: Boolean,
    val offsetMs: Long,
    val updatedAtMs: Long
)

/**
 * Result of cleaning a raw YouTube or local track title/artist for LRCLIB searching.
 */
data class CleanedTrackQuery(
    val title: String,
    val artist: String,
    val searchQuery: String
)

enum class LyricsLoadStatus {
    IDLE,
    LOADING,
    LOADED,
    NOT_FOUND,
    ERROR
}

data class LyricsUiState(
    val trackId: String? = null,
    val status: LyricsLoadStatus = LyricsLoadStatus.IDLE,
    val matchedTitle: String = "",
    val matchedArtist: String = "",
    val albumName: String = "",
    val syncedLines: List<LyricLine> = emptyList(),
    val plainLyrics: String? = null,
    val isInstrumental: Boolean = false,
    val isFromCache: Boolean = false,
    val offsetMs: Long = 0L,
    val errorMessage: String? = null,
    val cleanedQuery: String = "",
    val manualQuery: String = "",
    val isSearchingManual: Boolean = false,
    val searchResults: List<LyricsCandidate> = emptyList(),
    val manualSearchError: String? = null,
    val hasSearchedManually: Boolean = false
) {
    val hasSynced: Boolean get() = syncedLines.isNotEmpty()
    val hasPlain: Boolean get() = !plainLyrics.isNullOrBlank()
    val containsBangla: Boolean
        get() = LyricsEngine.containsBangla(matchedTitle) ||
            syncedLines.any { LyricsEngine.containsBangla(it.text) } ||
            plainLyrics?.let { LyricsEngine.containsBangla(it) } == true
}

/**
 * Pure Kotlin helpers for cleaning YouTube titles, parsing LRC lyrics,
 * resolving active lines with timing offset, and detecting Bangla script.
 */
object LyricsEngine {

    const val OFFSET_STEP_MS = 500L
    const val MIN_OFFSET_MS = -15_000L
    const val MAX_OFFSET_MS = 15_000L

    private val BRACKETED_NOISE_PATTERN = Regex(
        """[\(\[\{]\s*([^)\]}]*(?:official|music\s*video|lyric|lyrics|lofi|lo-fi|remix|slowed|reverb|8d|audio|video|hd|4k|full\s*song|full\s*audio|cover|mashup|karaoke|visualizer|prod\.?|ft\.?|feat\.?|sped\s*up|nightcore|bass\s*boosted|remaster(?:ed)?|live|version|edit|flip|bootleg|topic|m/v|mv|ost)[^)\]}]*)\s*[\)\]\}]""",
        RegexOption.IGNORE_CASE
    )

    private val NOISE_WORD_PATTERN = Regex(
        """(?<![\p{L}\p{N}])(?:official\s+music\s+video|official\s+lyric\s+video|official\s+video|official\s+audio|music\s+video|lyric\s+video|full\s+song|full\s+audio|slowed\s*(?:\+|&|and)?\s*reverb|bass\s+boosted|sped\s+up|lo-?fi|remix|slowed|reverb|8d\s*audio|lyrics?|official|visualizer|nightcore|karaoke|bootleg|remastered|original\s+mix|hd|4k|m/v|mv|full\s+hd)(?![\p{L}\p{N}])""",
        RegexOption.IGNORE_CASE
    )

    private val FEAT_TAIL_PATTERN = Regex(
        """(?<![\p{L}\p{N}])(?:ft\.?|feat\.?|featuring)\s+.*$""",
        RegexOption.IGNORE_CASE
    )

    private val CHANNEL_KEYWORD_PATTERN = Regex(
        """(?<![\p{L}\p{N}])(?:vevo|t-series|coke\s+studio|records|entertainment|productions?|studios?|films|topic|music\s+channel|official\s+channel)(?![\p{L}\p{N}])""",
        RegexOption.IGNORE_CASE
    )

    private val ARTIST_SUFFIX_PATTERN = Regex(
        """\s*(?:-\s*topic|vevo|official)\s*$""",
        RegexOption.IGNORE_CASE
    )

    private val PIPE_SPLIT_PATTERN = Regex("""\s*(?:\||｜|•|//)\s*""")
    private val DASH_SPLIT_PATTERN = Regex("""\s+(?:-|–|—)\s+""")
    private val MULTI_SPACE_PATTERN = Regex("""\s+""")
    private val EDGE_PUNCT_PATTERN = Regex("""^[\s\-–—|:;,./\\]+|[\s\-–—|:;,./\\]+$""")

    private val LRC_TAG_PATTERN = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?\]""")
    private val LRC_OFFSET_PATTERN = Regex("""\[offset:\s*([+-]?\d+)\s*\]""", RegexOption.IGNORE_CASE)
    private val LRC_META_PATTERN = Regex("""^\[[a-zA-Z]{2,}:.*\]$""")

    fun containsBangla(text: String): Boolean =
        text.any { it in '\u0980'..'\u09FF' }

    fun cleanYouTubeTitle(rawTitle: String, rawArtist: String): CleanedTrackQuery {
        val cleanedArtistBase = rawArtist
            .replace(ARTIST_SUFFIX_PATTERN, "")
            .replace(NOISE_WORD_PATTERN, " ")
            .replace(MULTI_SPACE_PATTERN, " ")
            .trim()
            .let { EDGE_PUNCT_PATTERN.replace(it, "") }

        val artistNorm = cleanedArtistBase.lowercase()

        // Step 1: Drop bracketed noise tags like "(Official Video)" or "[Lofi Remix]".
        var working = BRACKETED_NOISE_PATTERN.replace(rawTitle, " ")

        // Step 2: Split on pipe-style separators ("Song | Artist | Channel | Lofi Remix").
        val pipeSegments = working.split(PIPE_SPLIT_PATTERN)
            .map { seg ->
                val stripped = NOISE_WORD_PATTERN.replace(seg, " ")
                    .replace(MULTI_SPACE_PATTERN, " ")
                    .trim()
                EDGE_PUNCT_PATTERN.replace(stripped, "")
            }
            .filter { it.isNotBlank() }

        val candidateSegments = pipeSegments.filterNot { seg ->
            val lower = seg.lowercase()
            val matchesChannel = artistNorm.length >= 3 && (
                lower == artistNorm ||
                    lower.contains(artistNorm) && lower.length <= artistNorm.length + 10
                )
            val isChannelTag = CHANNEL_KEYWORD_PATTERN.containsMatchIn(seg) &&
                seg.split(MULTI_SPACE_PATTERN).size <= 4
            matchesChannel || isChannelTag
        }.ifEmpty { pipeSegments }

        var chosenTitle = candidateSegments.firstOrNull().orEmpty()
        var chosenArtist = cleanedArtistBase

        // Step 3: Handle "Artist - Title" or "Title - Artist" patterns in the chosen segment.
        val dashParts = chosenTitle.split(DASH_SPLIT_PATTERN)
            .map { EDGE_PUNCT_PATTERN.replace(it.trim(), "") }
            .filter { it.isNotBlank() }

        if (dashParts.size >= 2) {
            val filteredDash = dashParts.filterNot { part ->
                val lower = part.lowercase()
                val isChannelMatch = artistNorm.length >= 3 && lower == artistNorm
                val isLabel = CHANNEL_KEYWORD_PATTERN.containsMatchIn(part) &&
                    part.split(MULTI_SPACE_PATTERN).size <= 3
                isChannelMatch || isLabel
            }
            when {
                filteredDash.size == 1 -> {
                    chosenTitle = filteredDash.first()
                }
                filteredDash.size >= 2 -> {
                    // Check if one side looks like a known artist fragment; otherwise assume "Artist - Title".
                    val first = filteredDash[0]
                    val second = filteredDash[1]
                    if (artistNorm.isNotEmpty() && second.lowercase().contains(artistNorm)) {
                        chosenTitle = first
                    } else {
                        chosenArtist = first
                        chosenTitle = second
                    }
                }
            }
        }

        // Step 4: Strip trailing "feat. X" and leftover noise tokens.
        chosenTitle = FEAT_TAIL_PATTERN.replace(chosenTitle, " ")
        chosenTitle = NOISE_WORD_PATTERN.replace(chosenTitle, " ")
        chosenTitle = chosenTitle
            .replace(Regex("""[\(\[\{]\s*[\)\]\}]"""), " ")
            .replace(MULTI_SPACE_PATTERN, " ")
            .trim()
        chosenTitle = EDGE_PUNCT_PATTERN.replace(chosenTitle, "")

        if (chosenTitle.isBlank()) {
            chosenTitle = rawTitle.replace(PIPE_SPLIT_PATTERN, " ")
                .replace(MULTI_SPACE_PATTERN, " ")
                .trim()
        }

        // Drop generic YouTube/channel artist names from the search query to improve hit rate.
        val usableArtist = chosenArtist.takeIf { artist ->
            artist.isNotBlank() &&
                !CHANNEL_KEYWORD_PATTERN.containsMatchIn(artist) &&
                !artist.equals("Unknown Artist", ignoreCase = true) &&
                !artist.equals("YouTube", ignoreCase = true) &&
                !chosenTitle.lowercase().contains(artist.lowercase())
        }.orEmpty()

        val searchQuery = if (usableArtist.isNotBlank()) {
            "$chosenTitle $usableArtist"
        } else {
            chosenTitle
        }.trim()

        return CleanedTrackQuery(
            title = chosenTitle,
            artist = usableArtist,
            searchQuery = searchQuery
        )
    }

    fun parseLrcOffsetMs(syncedLyrics: String): Long {
        val match = LRC_OFFSET_PATTERN.find(syncedLyrics) ?: return 0L
        return match.groupValues.getOrNull(1)?.toLongOrNull()?.let(::clampOffsetMs) ?: 0L
    }

    fun parseLrc(syncedLyrics: String): List<LyricLine> {
        if (syncedLyrics.isBlank()) return emptyList()
        val parsed = ArrayList<LyricLine>()
        for (rawLine in syncedLyrics.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            val matches = LRC_TAG_PATTERN.findAll(line).toList()
            if (matches.isEmpty()) {
                if (LRC_META_PATTERN.matches(line)) continue
                continue
            }
            val lastEnd = matches.last().range.last + 1
            val lyricText = if (lastEnd <= line.length) line.substring(lastEnd).trim() else ""
            if (lyricText.isEmpty()) continue

            for (match in matches) {
                val minutes = match.groupValues[1].toLongOrNull() ?: continue
                val seconds = match.groupValues[2].toLongOrNull() ?: continue
                val fracRaw = match.groupValues.getOrNull(3).orEmpty()
                val millis = when (fracRaw.length) {
                    0 -> 0L
                    1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                    else -> fracRaw.take(3).toLongOrNull() ?: 0L
                }
                val totalMs = minutes * 60_000L + seconds * 1_000L + millis
                parsed.add(LyricLine(timestampMs = totalMs, text = lyricText))
            }
        }
        return parsed.sortedBy { it.timestampMs }
    }

    fun findActiveLineIndex(
        lines: List<LyricLine>,
        positionMs: Long,
        offsetMs: Long
    ): Int {
        if (lines.isEmpty()) return -1
        val effectivePos = positionMs + offsetMs
        if (effectivePos < lines.first().timestampMs) return -1
        var low = 0
        var high = lines.lastIndex
        var result = 0
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].timestampMs <= effectivePos) {
                result = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return result
    }

    fun clampOffsetMs(offsetMs: Long): Long = offsetMs.coerceIn(MIN_OFFSET_MS, MAX_OFFSET_MS)

    fun formatOffset(offsetMs: Long): String {
        val seconds = offsetMs / 1000.0
        val sign = if (offsetMs > 0L) "+" else ""
        return String.format(java.util.Locale.US, "%s%.1fs", sign, seconds)
    }

    fun pickBestCandidate(
        candidates: List<LyricsCandidate>,
        durationSeconds: Int
    ): LyricsCandidate? {
        if (candidates.isEmpty()) return null
        val usable = candidates.filter { it.hasSynced || it.hasPlain || it.isInstrumental }
        if (usable.isEmpty()) return null
        return usable.maxByOrNull { candidate ->
            var score = 0
            if (candidate.hasSynced) score += 100
            else if (candidate.hasPlain) score += 40
            if (durationSeconds > 0 && candidate.durationSeconds > 0) {
                val diff = kotlin.math.abs(candidate.durationSeconds - durationSeconds)
                when {
                    diff <= 2 -> score += 30
                    diff <= 5 -> score += 20
                    diff <= 10 -> score += 10
                    diff >= 30 -> score -= 15
                }
            }
            score
        }
    }
}
