package com.example.core.model

/**
 * Pure Kotlin audio track model (no Android dependencies) for reuse across platforms.
 */
data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val year: Int = 0,
    val formatMinimal: String,
    val formatRetro: String,
    val durationSeconds: Int,
    val folder: String,
    val artworkKey: String = "",
    val contentUri: String = "",
    val albumArtUri: String? = null,
    val mimeType: String = "",
    val sizeBytes: Long = 0L,
    val isCalm: Boolean = true,
    val dateAddedSeconds: Long = 0L
) {
    fun subtitle(isRetro: Boolean, showAlbum: Boolean = false): String {
        val meta = if (isRetro) formatRetro else formatMinimal
        return if (showAlbum) "$artist · $album" else "$artist · $meta"
    }

    fun albumWithYear(): String = if (year > 0) "$artist · $album ($year)" else "$artist · $album"
}

data class AlbumGroup(
    val name: String,
    val artist: String,
    val year: Int,
    val artworkKey: String,
    val albumArtUri: String?,
    val tracks: List<Track>
) {
    val totalDurationSeconds: Int
        get() = tracks.sumOf { it.durationSeconds }
}

data class FolderGroup(
    val name: String,
    val path: String,
    val tracks: List<Track>
) {
    val totalDurationSeconds: Int
        get() = tracks.sumOf { it.durationSeconds }
}
