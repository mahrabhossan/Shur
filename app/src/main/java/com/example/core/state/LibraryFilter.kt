package com.example.core.state

import com.example.core.model.AlbumGroup
import com.example.core.model.FolderGroup
import com.example.core.model.Track

enum class LibraryTab {
    SONGS,
    ALBUMS,
    FOLDERS
}

data class FilteredLibraryCatalog(
    val tracks: List<Track> = emptyList(),
    val albums: List<AlbumGroup> = emptyList(),
    val folders: List<FolderGroup> = emptyList()
)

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

    fun groupAlbumsFromFiltered(filteredTracks: List<Track>): List<AlbumGroup> {
        return filteredTracks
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

    fun groupFoldersFromFiltered(filteredTracks: List<Track>): List<FolderGroup> {
        return filteredTracks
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

    fun buildCatalog(tracks: List<Track>, query: String): FilteredLibraryCatalog {
        val filtered = filterTracks(tracks, query)
        return FilteredLibraryCatalog(
            tracks = filtered,
            albums = groupAlbumsFromFiltered(filtered),
            folders = groupFoldersFromFiltered(filtered)
        )
    }

    fun groupAlbums(tracks: List<Track>, query: String): List<AlbumGroup> =
        groupAlbumsFromFiltered(filterTracks(tracks, query))

    fun groupFolders(tracks: List<Track>, query: String): List<FolderGroup> =
        groupFoldersFromFiltered(filterTracks(tracks, query))
}
