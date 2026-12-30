package com.example.core.state

import com.example.core.model.Track

const val FAVORITES_PLAYLIST_ID = "shur_favorites"
const val FAVORITES_PLAYLIST_NAME = "Favorites"

/**
 * Pure Kotlin playlist domain model supporting both local MediaStore and YouTube tracks.
 */
data class UserPlaylist(
    val id: String,
    val name: String,
    val isSystem: Boolean = false,
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L,
    val tracks: List<Track> = emptyList()
) {
    val trackCount: Int get() = tracks.size
    val totalDurationSeconds: Int get() = tracks.sumOf { it.durationSeconds }
    val hasOnlineTracks: Boolean get() = tracks.any { it.id.startsWith("yt:") }
    val onlineCount: Int get() = tracks.count { it.id.startsWith("yt:") }
    val localCount: Int get() = tracks.size - onlineCount
    fun containsTrack(trackId: String): Boolean = tracks.any { it.id == trackId }
}

/**
 * Pure Kotlin helpers for playlist name validation and safe list reordering.
 */
object PlaylistEngine {

    const val MAX_NAME_LENGTH = 60

    fun normalizeName(raw: String): String = raw.trim().replace(Regex("\\s+"), " ").take(MAX_NAME_LENGTH)

    fun isValidName(raw: String): Boolean {
        val collapsed = raw.trim().replace(Regex("\\s+"), " ")
        return collapsed.isNotEmpty() && collapsed.length <= MAX_NAME_LENGTH
    }

    fun <T> moveItem(items: List<T>, fromIndex: Int, toIndex: Int): List<T> {
        if (fromIndex !in items.indices || toIndex !in items.indices || fromIndex == toIndex) {
            return items
        }
        val mutable = items.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        return mutable
    }

    fun buildQueue(tracks: List<Track>, startIndex: Int, shuffle: Boolean, seed: Int? = null): List<Track> {
        if (tracks.isEmpty()) return emptyList()
        val clampedStart = startIndex.coerceIn(tracks.indices)
        return if (shuffle) {
            val rng = if (seed != null) kotlin.random.Random(seed) else kotlin.random.Random.Default
            tracks.shuffled(rng)
        } else {
            val tail = tracks.subList(clampedStart, tracks.size)
            val head = tracks.subList(0, clampedStart)
            tail + head
        }
    }
}
