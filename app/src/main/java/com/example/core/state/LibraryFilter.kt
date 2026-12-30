package com.example.core.state

import com.example.core.model.AlbumGroup
import com.example.core.model.FolderGroup
import com.example.core.model.Track

enum class LibraryTab {
    SONGS,
    ALBUMS,
    FOLDERS,
    PLAYLISTS
}

enum class LibrarySortOption(val label: String, val defaultAscending: Boolean) {
    TITLE("Title", true),
    ARTIST("Artist", true),
    ALBUM("Album", true),
    DATE_ADDED("Date added", false),
    DURATION("Duration", false),
    MOST_PLAYED("Most played", false);

    companion object {
        fun fromStorageKey(raw: String?): LibrarySortOption =
            entries.firstOrNull { it.name == raw } ?: TITLE
    }
}

data class LibrarySortConfig(
    val option: LibrarySortOption = LibrarySortOption.TITLE,
    val ascending: Boolean = true
)

data class FilteredLibraryCatalog(
    val tracks: List<Track> = emptyList(),
    val albums: List<AlbumGroup> = emptyList(),
    val folders: List<FolderGroup> = emptyList()
)

/**
 * Pure Kotlin filtering, sorting, and grouping logic for the Library screen.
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

    fun sortTracks(
        tracks: List<Track>,
        sortConfig: LibrarySortConfig,
        playCountsByTrackId: Map<String, Int> = emptyMap()
    ): List<Track> {
        if (tracks.size <= 1) return tracks
        val baseComparator: Comparator<Track> = when (sortConfig.option) {
            LibrarySortOption.TITLE -> compareBy<Track> { it.title.lowercase() }
                .thenBy { it.artist.lowercase() }
                .thenBy { it.id }

            LibrarySortOption.ARTIST -> compareBy<Track> { it.artist.lowercase() }
                .thenBy { it.album.lowercase() }
                .thenBy { it.title.lowercase() }

            LibrarySortOption.ALBUM -> compareBy<Track> { it.album.lowercase() }
                .thenBy { it.artist.lowercase() }
                .thenBy { it.title.lowercase() }

            LibrarySortOption.DATE_ADDED -> compareBy<Track> { it.dateAddedSeconds }
                .thenBy { it.title.lowercase() }

            LibrarySortOption.DURATION -> compareBy<Track> { it.durationSeconds }
                .thenBy { it.title.lowercase() }

            LibrarySortOption.MOST_PLAYED -> compareBy<Track> { playCountsByTrackId[it.id] ?: 0 }
                .thenBy { it.title.lowercase() }
        }
        val effective = if (sortConfig.ascending) baseComparator else baseComparator.reversed()
        return tracks.sortedWith(effective)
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

    fun buildCatalog(
        tracks: List<Track>,
        query: String,
        sortConfig: LibrarySortConfig = LibrarySortConfig(),
        playCountsByTrackId: Map<String, Int> = emptyMap()
    ): FilteredLibraryCatalog {
        val filtered = filterTracks(tracks, query)
        val sorted = sortTracks(filtered, sortConfig, playCountsByTrackId)
        return FilteredLibraryCatalog(
            tracks = sorted,
            albums = groupAlbumsFromFiltered(filtered),
            folders = groupFoldersFromFiltered(filtered)
        )
    }

    fun groupAlbums(tracks: List<Track>, query: String): List<AlbumGroup> =
        groupAlbumsFromFiltered(filterTracks(tracks, query))

    fun groupFolders(tracks: List<Track>, query: String): List<FolderGroup> =
        groupFoldersFromFiltered(filterTracks(tracks, query))
}
