package com.example.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.example.core.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Queries real audio files stored on the device using Android MediaStore.
 * Requires zero internet connectivity.
 */
class MediaStoreAudioRepository(private val context: Context) {

    suspend fun queryLocalTracks(): List<Track> = withContext(Dispatchers.IO) {
        val collection: Uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.MIME_TYPE)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.YEAR)
            add(MediaStore.Audio.Media.DATE_ADDED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            } else {
                @Suppress("DEPRECATION")
                add(MediaStore.Audio.Media.DATA)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} > 0"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        val albumArtBase = Uri.parse("content://media/external/audio/albumart")
        val results = mutableListOf<Track>()

        try {
            context.contentResolver.query(
                collection,
                projection,
                selection,
                null,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val mimeCol = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
                val sizeCol = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
                val albumIdCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
                val yearCol = cursor.getColumnIndex(MediaStore.Audio.Media.YEAR)
                val dateAddedCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
                val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else {
                    -1
                }
                @Suppress("DEPRECATION")
                val dataCol = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                } else {
                    -1
                }

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val title = cursor.getString(titleCol).orEmpty().ifBlank { "Untitled track" }
                    val rawArtist = cursor.getString(artistCol).orEmpty()
                    val artist = if (rawArtist.isBlank() || rawArtist == "<unknown>") {
                        "Unknown artist"
                    } else {
                        rawArtist
                    }
                    val rawAlbum = cursor.getString(albumCol).orEmpty()
                    val album = if (rawAlbum.isBlank() || rawAlbum == "<unknown>") {
                        "Unknown album"
                    } else {
                        rawAlbum
                    }
                    val durationMs = cursor.getLong(durationCol).coerceAtLeast(0L)
                    val durationSeconds = ((durationMs + 500L) / 1000L).toInt().coerceAtLeast(1)
                    val mimeType = if (mimeCol >= 0) cursor.getString(mimeCol).orEmpty() else ""
                    val sizeBytes = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                    val albumId = if (albumIdCol >= 0) cursor.getLong(albumIdCol) else -1L
                    val year = if (yearCol >= 0) cursor.getInt(yearCol).coerceAtLeast(0) else 0
                    val dateAddedSeconds = if (dateAddedCol >= 0) cursor.getLong(dateAddedCol).coerceAtLeast(0L) else 0L

                    val folder = when {
                        relPathCol >= 0 -> {
                            cursor.getString(relPathCol)
                                .orEmpty()
                                .trimEnd('/')
                                .substringAfterLast('/')
                                .ifBlank { "Music" }
                        }
                        dataCol >= 0 -> {
                            val path = cursor.getString(dataCol).orEmpty()
                            File(path).parentFile?.name?.ifBlank { "Music" } ?: "Music"
                        }
                        else -> "Music"
                    }

                    val contentUri = ContentUris.withAppendedId(
                        collection,
                        id
                    ).toString()

                    val albumArtUri = if (albumId > 0L) {
                        ContentUris.withAppendedId(albumArtBase, albumId).toString()
                    } else {
                        null
                    }

                    val formatLabel = formatFromMime(mimeType)

                    results.add(
                        Track(
                            id = id.toString(),
                            title = title,
                            artist = artist,
                            album = album,
                            year = year,
                            formatMinimal = formatLabel,
                            formatRetro = formatLabel,
                            durationSeconds = durationSeconds,
                            folder = folder,
                            artworkKey = "",
                            contentUri = contentUri,
                            albumArtUri = albumArtUri,
                            mimeType = mimeType,
                            sizeBytes = sizeBytes,
                            dateAddedSeconds = dateAddedSeconds
                        )
                    )
                }
            }
        } catch (_: SecurityException) {
            return@withContext emptyList()
        } catch (_: Exception) {
            return@withContext emptyList()
        }

        results
    }

    private fun formatFromMime(mimeType: String): String {
        val lower = mimeType.lowercase()
        return when {
            "flac" in lower -> "FLAC"
            "mpeg" in lower || "mp3" in lower -> "MP3"
            "mp4" in lower || "m4a" in lower || "aac" in lower -> "M4A"
            "alac" in lower -> "ALAC"
            "wav" in lower || "wave" in lower -> "WAV"
            "ogg" in lower || "vorbis" in lower -> "OGG"
            "opus" in lower -> "OPUS"
            "aiff" in lower -> "AIFF"
            else -> "AUDIO"
        }
    }
}
