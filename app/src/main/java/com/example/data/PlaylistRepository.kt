package com.example.data

import android.content.Context
import com.example.core.model.Track
import com.example.core.state.FAVORITES_PLAYLIST_ID
import com.example.core.state.FAVORITES_PLAYLIST_NAME
import com.example.core.state.PlaylistEngine
import com.example.core.state.UserPlaylist
import com.example.online.YouTubeAudioSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Local Room repository for Favorites and custom Playlists (both local & YouTube tracks).
 * Always stores canonical watch URLs for YouTube tracks so expiring stream links are never persisted.
 */
class PlaylistRepository(context: Context) {

    private val dao = ShurAnalysisDatabase.getInstance(context).playlistDao()

    val playlists: Flow<List<UserPlaylist>> = combine(
        dao.observePlaylists(),
        dao.observeAllPlaylistTracks(),
        dao.observeAllSavedTracks()
    ) { playlistRows, linkRows, trackRows ->
        val tracksById = trackRows.associate { it.trackId to it.toDomain() }
        val linksByPlaylist = linkRows.groupBy { it.playlistId }
        val mapped = playlistRows.map { row ->
            val orderedTracks = linksByPlaylist[row.id]
                .orEmpty()
                .sortedWith(compareBy<PlaylistTrackEntity> { it.position }.thenBy { it.addedAtMs })
                .mapNotNull { link -> tracksById[link.trackId] }
            UserPlaylist(
                id = row.id,
                name = row.name,
                isSystem = row.isSystem,
                createdAtMs = row.createdAtMs,
                updatedAtMs = row.updatedAtMs,
                tracks = orderedTracks
            )
        }
        // Always keep Favorites pinned first even on fresh installs before ensureFavoritesExists completes.
        if (mapped.any { it.id == FAVORITES_PLAYLIST_ID }) {
            mapped.sortedWith(compareByDescending<UserPlaylist> { it.isSystem }.thenByDescending { it.updatedAtMs })
        } else {
            listOf(
                UserPlaylist(
                    id = FAVORITES_PLAYLIST_ID,
                    name = FAVORITES_PLAYLIST_NAME,
                    isSystem = true
                )
            ) + mapped
        }
    }.flowOn(Dispatchers.Default)

    val savedTracks: Flow<List<Track>> = dao.observeAllSavedTracks()
        .combine(dao.observeAllPlaylistTracks()) { rows, _ ->
            rows.sortedByDescending { it.savedAtMs }.map { it.toDomain() }
        }
        .flowOn(Dispatchers.Default)

    suspend fun ensureFavoritesExists() = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        dao.insertPlaylistIgnore(
            PlaylistEntity(
                id = FAVORITES_PLAYLIST_ID,
                name = FAVORITES_PLAYLIST_NAME,
                isSystem = true,
                createdAtMs = now,
                updatedAtMs = now
            )
        )
    }

    suspend fun createPlaylist(rawName: String): String? = withContext(Dispatchers.IO) {
        val cleanName = PlaylistEngine.normalizeName(rawName)
        if (cleanName.isEmpty()) return@withContext null
        val id = "pl_${UUID.randomUUID()}"
        val now = System.currentTimeMillis()
        dao.upsertPlaylist(
            PlaylistEntity(
                id = id,
                name = cleanName,
                isSystem = false,
                createdAtMs = now,
                updatedAtMs = now
            )
        )
        id
    }

    suspend fun renamePlaylist(playlistId: String, rawName: String): Boolean = withContext(Dispatchers.IO) {
        if (playlistId == FAVORITES_PLAYLIST_ID) return@withContext false
        val cleanName = PlaylistEngine.normalizeName(rawName)
        if (cleanName.isEmpty()) return@withContext false
        dao.renamePlaylist(playlistId, cleanName, System.currentTimeMillis())
        true
    }

    suspend fun deletePlaylist(playlistId: String) = withContext(Dispatchers.IO) {
        if (playlistId == FAVORITES_PLAYLIST_ID) return@withContext
        dao.deleteUserPlaylist(playlistId)
    }

    suspend fun toggleFavorite(track: Track): Boolean = withContext(Dispatchers.IO) {
        ensureFavoritesExists()
        dao.toggleTrackInPlaylist(
            playlistId = FAVORITES_PLAYLIST_ID,
            savedTrack = track.toSavedEntity(),
            nowMs = System.currentTimeMillis()
        )
    }

    suspend fun addTrackToPlaylist(playlistId: String, track: Track): Boolean = withContext(Dispatchers.IO) {
        if (playlistId == FAVORITES_PLAYLIST_ID) {
            ensureFavoritesExists()
        }
        dao.addTrackToPlaylist(
            playlistId = playlistId,
            savedTrack = track.toSavedEntity(),
            nowMs = System.currentTimeMillis()
        )
    }

    suspend fun removeTrackFromPlaylist(playlistId: String, trackId: String) = withContext(Dispatchers.IO) {
        dao.removeAndCompact(playlistId, trackId, System.currentTimeMillis())
    }

    suspend fun moveTrackInPlaylist(playlistId: String, fromIndex: Int, toIndex: Int) = withContext(Dispatchers.IO) {
        val current = dao.getTracksForPlaylist(playlistId)
        val ids = current.map { it.trackId }
        val reordered = PlaylistEngine.moveItem(ids, fromIndex, toIndex)
        if (reordered != ids) {
            dao.reorderTracks(playlistId, reordered, System.currentTimeMillis())
        }
    }

    private fun Track.toSavedEntity(): SavedTrackEntity {
        val isOnline = YouTubeAudioSource.isYouTubeTrack(id)
        val durableUri = if (isOnline) {
            YouTubeAudioSource.watchUrlForId(id)
        } else {
            contentUri
        }
        return SavedTrackEntity(
            trackId = id,
            title = title,
            artist = artist,
            album = album,
            year = year,
            formatMinimal = formatMinimal,
            formatRetro = formatRetro,
            durationSeconds = durationSeconds,
            folder = folder,
            contentUri = durableUri,
            albumArtUri = albumArtUri,
            mimeType = mimeType,
            sizeBytes = sizeBytes,
            dateAddedSeconds = dateAddedSeconds,
            isOnline = isOnline,
            savedAtMs = System.currentTimeMillis()
        )
    }
}
