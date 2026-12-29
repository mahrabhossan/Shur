package com.example.core.state

import com.example.core.model.AlbumGroup
import com.example.core.model.FolderGroup
import com.example.core.model.Track

enum class LibraryTab {
    SONGS,
    ALBUMS,
    FOLDERS
}

/**
 * Pure Kotlin filtering and grouping logic for the Library screen.
 */
object LibraryFilter {

    fun filterTracks(tracks: List<Track>, query: String): List<Track> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return tracks
        return tracks.filter { track ->
            track.title.lowercase().contains(q) ||
                track.artist.lowercase().contains(q) ||
                track.album.lowercase().contains(q) ||
                track.folder.lowercase().contains(q)
        }
    }

    fun groupAlbums(tracks: List<Track>, query: String): List<AlbumGroup> {
        return filterTracks(tracks, query)
            .groupBy { it.album }
            .map { (albumName, albumTracks) ->
                val lead = albumTracks.first()
                AlbumGroup(
                    name = albumName,
                    artist = lead.artist,
                    year = lead.year,
                    artworkKey = lead.artworkKey,
                    albumArtUri = albumTracks.firstOrNull { !it.albumArtUri.isNullOrBlank() }?.albumArtUri,
                    tracks = albumTracks
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    fun groupFolders(tracks: List<Track>, query: String): List<FolderGroup> {
        return filterTracks(tracks, query)
            .groupBy { it.folder }
            .map { (folderName, folderTracks) ->
                FolderGroup(
                    name = folderName,
                    path = folderName,
                    tracks = folderTracks
                )
            }
            .sortedBy { it.name.lowercase() }
    }
}
