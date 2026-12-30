package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.core.model.Track
import com.example.core.state.CachedLyrics
import com.example.core.state.FAVORITES_PLAYLIST_ID
import com.example.core.state.FAVORITES_PLAYLIST_NAME
import com.example.core.state.FingerprintHash
import com.example.core.state.FocusSessionRecord
import com.example.core.state.ListeningEvent
import com.example.core.state.ListeningEventType
import com.example.core.state.NoiseLevel
import com.example.core.state.RecognitionTrial
import com.example.core.state.TrackAudioFeatures
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

const val CURRENT_FINGERPRINT_VERSION = 1

/**
 * Room table that caches each song's analysed tempo, energy, and fingerprint version on the phone.
 * We also store file URI, size, and duration so we only re-analyse when a file changes or upgrades.
 */
@Entity(tableName = "track_audio_features")
data class AudioFeatureEntity(
    @PrimaryKey val trackId: String,
    val contentUri: String,
    val sizeBytes: Long,
    val durationSeconds: Int,
    val bpm: Int,
    val energy: Float,
    val analyzedAtMs: Long,
    val fingerprintVersion: Int = 0
) {
    fun toDomain(): TrackAudioFeatures = TrackAudioFeatures(
        trackId = trackId,
        bpm = bpm,
        energy = energy,
        analyzedAtMs = analyzedAtMs
    )

    fun matchesTrack(track: Track): Boolean =
        contentUri == track.contentUri &&
            sizeBytes == track.sizeBytes &&
            durationSeconds == track.durationSeconds

    fun isUpToDate(track: Track): Boolean =
        matchesTrack(track) && fingerprintVersion >= CURRENT_FINGERPRINT_VERSION
}

/**
 * Room table holding every song's offline audio fingerprint hashes.
 * Indexing [hash] lets us look up matching peak pairs from a mic clip in milliseconds.
 * Indexing [trackId] keeps deleting or replacing a song's fingerprints fast.
 */
@Entity(
    tableName = "audio_fingerprints",
    indices = [
        Index(value = ["hash"]),
        Index(value = ["trackId"])
    ]
)
data class AudioFingerprintEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val trackId: String,
    val hash: Long,
    val timeFrame: Int
)

/**
 * Room table storing every offline song recognition test trial locally on the phone.
 */
@Entity(tableName = "recognition_trials")
data class RecognitionTrialEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestampMs: Long,
    val correctTrackId: String,
    val correctSongTitle: String,
    val predictedTrackId: String?,
    val predictedSongTitle: String,
    val noiseLevel: String,
    val clipLengthSeconds: Int,
    val matchTimeMs: Long,
    val alignedHits: Int,
    val confidence: Float
) {
    fun toDomain(): RecognitionTrial = RecognitionTrial(
        id = id,
        timestampMs = timestampMs,
        correctTrackId = correctTrackId,
        correctSongTitle = correctSongTitle,
        predictedTrackId = predictedTrackId,
        predictedSongTitle = predictedSongTitle,
        noiseLevel = NoiseLevel.fromStored(noiseLevel),
        clipLengthSeconds = clipLengthSeconds,
        matchTimeMs = matchTimeMs,
        alignedHits = alignedHits,
        confidence = confidence
    )
}

/**
 * Room table recording every offline play, skip, and listening chunk locally.
 */
@Entity(
    tableName = "listening_events",
    indices = [
        Index(value = ["dateKey"]),
        Index(value = ["trackId"])
    ]
)
data class ListeningEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestampMs: Long,
    val dateKey: String,
    val hourOfDay: Int,
    val trackId: String,
    val trackTitle: String,
    val artist: String,
    val eventType: String,
    val listenedSeconds: Int,
    val duringFocusSession: Boolean
) {
    fun toDomain(): ListeningEvent = ListeningEvent(
        id = id,
        timestampMs = timestampMs,
        dateKey = dateKey,
        hourOfDay = hourOfDay,
        trackId = trackId,
        trackTitle = trackTitle,
        artist = artist,
        eventType = ListeningEventType.entries.firstOrNull { it.name == eventType }
            ?: ListeningEventType.PLAY,
        listenedSeconds = listenedSeconds,
        duringFocusSession = duringFocusSession
    )
}

/**
 * Room table recording completed and partial focus sessions locally on the phone.
 */
@Entity(
    tableName = "focus_sessions",
    indices = [Index(value = ["dateKey"])]
)
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val startedAtMs: Long,
    val endedAtMs: Long,
    val dateKey: String,
    val presetName: String,
    val plannedMinutes: Int,
    val actualSeconds: Int,
    val completed: Boolean
) {
    fun toDomain(): FocusSessionRecord = FocusSessionRecord(
        id = id,
        startedAtMs = startedAtMs,
        endedAtMs = endedAtMs,
        dateKey = dateKey,
        presetName = presetName,
        plannedMinutes = plannedMinutes,
        actualSeconds = actualSeconds,
        completed = completed
    )
}

/**
 * Room table storing metadata snapshots of tracks added to Favorites or Playlists.
 * Keeps both local and YouTube songs (using canonical watch URLs) durable across app updates.
 */
@Entity(tableName = "saved_tracks")
data class SavedTrackEntity(
    @PrimaryKey val trackId: String,
    val title: String,
    val artist: String,
    val album: String,
    val year: Int,
    val formatMinimal: String,
    val formatRetro: String,
    val durationSeconds: Int,
    val folder: String,
    val contentUri: String,
    val albumArtUri: String?,
    val mimeType: String,
    val sizeBytes: Long,
    val dateAddedSeconds: Long,
    val isOnline: Boolean,
    val savedAtMs: Long
) {
    fun toDomain(): Track = Track(
        id = trackId,
        title = title,
        artist = artist,
        album = album,
        year = year,
        formatMinimal = formatMinimal,
        formatRetro = formatRetro,
        durationSeconds = durationSeconds,
        folder = folder,
        artworkKey = "",
        contentUri = contentUri,
        albumArtUri = albumArtUri,
        mimeType = mimeType,
        sizeBytes = sizeBytes,
        isCalm = false,
        dateAddedSeconds = dateAddedSeconds
    )
}

/**
 * Room table holding user-created playlists plus the pinned system Favorites playlist.
 */
@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey val id: String,
    val name: String,
    val isSystem: Boolean,
    val createdAtMs: Long,
    val updatedAtMs: Long
)

/**
 * Ordered join table linking playlists to saved track snapshots.
 */
@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "trackId"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["playlistId", "position"]),
        Index(value = ["trackId"])
    ]
)
data class PlaylistTrackEntity(
    val playlistId: String,
    val trackId: String,
    val position: Int,
    val addedAtMs: Long
)

/**
 * Room table caching fetched or manually picked LRCLIB lyrics offline per track,
 * along with the user's saved timing offset in milliseconds.
 */
@Entity(tableName = "lyrics_cache")
data class LyricsCacheEntity(
    @PrimaryKey val trackId: String,
    val lrclibId: Long?,
    val matchedTitle: String,
    val matchedArtist: String,
    val albumName: String,
    val syncedLyrics: String?,
    val plainLyrics: String?,
    val isInstrumental: Boolean,
    val offsetMs: Long,
    val updatedAtMs: Long
) {
    fun toDomain(): CachedLyrics = CachedLyrics(
        trackId = trackId,
        lrclibId = lrclibId,
        matchedTitle = matchedTitle,
        matchedArtist = matchedArtist,
        albumName = albumName,
        syncedLyrics = syncedLyrics,
        plainLyrics = plainLyrics,
        isInstrumental = isInstrumental,
        offsetMs = offsetMs,
        updatedAtMs = updatedAtMs
    )
}

@Dao
interface AudioAnalysisDao {
    @Query("SELECT * FROM track_audio_features")
    fun observeAll(): Flow<List<AudioFeatureEntity>>

    @Query("SELECT * FROM track_audio_features")
    suspend fun getAll(): List<AudioFeatureEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AudioFeatureEntity)

    @Query("DELETE FROM track_audio_features WHERE trackId = :trackId")
    suspend fun deleteById(trackId: String)
}

@Dao
interface AudioFingerprintDao {
    @Insert
    suspend fun insertAll(entities: List<AudioFingerprintEntity>)

    @Query("DELETE FROM audio_fingerprints WHERE trackId = :trackId")
    suspend fun deleteByTrackId(trackId: String)

    // Looks up only the rows whose hash matches our recorded mic clip.
    @Query("SELECT * FROM audio_fingerprints WHERE hash IN (:hashes)")
    suspend fun findByHashes(hashes: List<Long>): List<AudioFingerprintEntity>

    @Query("SELECT COUNT(DISTINCT trackId) FROM audio_fingerprints")
    fun observeIndexedTrackCount(): Flow<Int>

    @Transaction
    suspend fun replaceForTrack(trackId: String, entities: List<AudioFingerprintEntity>) {
        deleteByTrackId(trackId)
        if (entities.isNotEmpty()) {
            insertAll(entities)
        }
    }
}

@Dao
interface RecognitionTrialDao {
    @Query("SELECT * FROM recognition_trials ORDER BY timestampMs DESC, id DESC")
    fun observeAll(): Flow<List<RecognitionTrialEntity>>

    @Insert
    suspend fun insert(entity: RecognitionTrialEntity): Long

    @Query("DELETE FROM recognition_trials WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM recognition_trials")
    suspend fun deleteAll()
}

@Dao
interface ListeningEventDao {
    @Query("SELECT * FROM listening_events ORDER BY timestampMs DESC, id DESC")
    fun observeAll(): Flow<List<ListeningEventEntity>>

    @Insert
    suspend fun insert(entity: ListeningEventEntity): Long

    @Query("DELETE FROM listening_events")
    suspend fun deleteAll()
}

@Dao
interface FocusSessionDao {
    @Query("SELECT * FROM focus_sessions ORDER BY endedAtMs DESC, id DESC")
    fun observeAll(): Flow<List<FocusSessionEntity>>

    @Insert
    suspend fun insert(entity: FocusSessionEntity): Long

    @Query("DELETE FROM focus_sessions")
    suspend fun deleteAll()
}

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY isSystem DESC, updatedAtMs DESC, name COLLATE NOCASE ASC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlist_tracks ORDER BY playlistId ASC, position ASC, addedAtMs ASC")
    fun observeAllPlaylistTracks(): Flow<List<PlaylistTrackEntity>>

    @Query("SELECT * FROM saved_tracks")
    fun observeAllSavedTracks(): Flow<List<SavedTrackEntity>>

    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY position ASC, addedAtMs ASC")
    suspend fun getTracksForPlaylist(playlistId: String): List<PlaylistTrackEntity>

    @Query("SELECT COALESCE(MAX(position), -1) FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun getMaxPosition(playlistId: String): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPlaylistIgnore(entity: PlaylistEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylist(entity: PlaylistEntity)

    @Query("UPDATE playlists SET name = :name, updatedAtMs = :updatedAtMs WHERE id = :playlistId AND isSystem = 0")
    suspend fun renamePlaylist(playlistId: String, name: String, updatedAtMs: Long)

    @Query("UPDATE playlists SET updatedAtMs = :updatedAtMs WHERE id = :playlistId")
    suspend fun touchPlaylist(playlistId: String, updatedAtMs: Long)

    @Query("DELETE FROM playlists WHERE id = :playlistId AND isSystem = 0")
    suspend fun deleteUserPlaylist(playlistId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSavedTrack(entity: SavedTrackEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPlaylistTrackIgnore(entity: PlaylistTrackEntity): Long

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun deletePlaylistTrack(playlistId: String, trackId: String)

    @Query("UPDATE playlist_tracks SET position = :position WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun updateTrackPosition(playlistId: String, trackId: String, position: Int)

    @Query("SELECT COUNT(*) FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun countTrackInPlaylist(playlistId: String, trackId: String): Int

    @Transaction
    suspend fun addTrackToPlaylist(playlistId: String, savedTrack: SavedTrackEntity, nowMs: Long): Boolean {
        upsertSavedTrack(savedTrack)
        val exists = countTrackInPlaylist(playlistId, savedTrack.trackId) > 0
        if (exists) return false
        val nextPos = getMaxPosition(playlistId) + 1
        val inserted = insertPlaylistTrackIgnore(
            PlaylistTrackEntity(
                playlistId = playlistId,
                trackId = savedTrack.trackId,
                position = nextPos,
                addedAtMs = nowMs
            )
        )
        touchPlaylist(playlistId, nowMs)
        return inserted != -1L
    }

    @Transaction
    suspend fun toggleTrackInPlaylist(playlistId: String, savedTrack: SavedTrackEntity, nowMs: Long): Boolean {
        val exists = countTrackInPlaylist(playlistId, savedTrack.trackId) > 0
        return if (exists) {
            removeAndCompact(playlistId, savedTrack.trackId, nowMs)
            false
        } else {
            addTrackToPlaylist(playlistId, savedTrack, nowMs)
            true
        }
    }

    @Transaction
    suspend fun removeAndCompact(playlistId: String, trackId: String, nowMs: Long) {
        deletePlaylistTrack(playlistId, trackId)
        val remaining = getTracksForPlaylist(playlistId)
        remaining.forEachIndexed { idx, row ->
            if (row.position != idx) {
                updateTrackPosition(playlistId, row.trackId, idx)
            }
        }
        touchPlaylist(playlistId, nowMs)
    }

    @Transaction
    suspend fun reorderTracks(playlistId: String, orderedTrackIds: List<String>, nowMs: Long) {
        orderedTrackIds.forEachIndexed { idx, trackId ->
            updateTrackPosition(playlistId, trackId, idx)
        }
        touchPlaylist(playlistId, nowMs)
    }
}

@Dao
interface LyricsCacheDao {
    @Query("SELECT * FROM lyrics_cache WHERE trackId = :trackId LIMIT 1")
    suspend fun getByTrackId(trackId: String): LyricsCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LyricsCacheEntity)

    @Query("UPDATE lyrics_cache SET offsetMs = :offsetMs, updatedAtMs = :updatedAtMs WHERE trackId = :trackId")
    suspend fun updateOffset(trackId: String, offsetMs: Long, updatedAtMs: Long)

    @Query("DELETE FROM lyrics_cache WHERE trackId = :trackId")
    suspend fun deleteByTrackId(trackId: String)
}

@Database(
    entities = [
        AudioFeatureEntity::class,
        AudioFingerprintEntity::class,
        RecognitionTrialEntity::class,
        ListeningEventEntity::class,
        FocusSessionEntity::class,
        SavedTrackEntity::class,
        PlaylistEntity::class,
        PlaylistTrackEntity::class,
        LyricsCacheEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class ShurAnalysisDatabase : RoomDatabase() {
    abstract fun audioAnalysisDao(): AudioAnalysisDao
    abstract fun audioFingerprintDao(): AudioFingerprintDao
    abstract fun recognitionTrialDao(): RecognitionTrialDao
    abstract fun listeningEventDao(): ListeningEventDao
    abstract fun focusSessionDao(): FocusSessionDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun lyricsCacheDao(): LyricsCacheDao

    companion object {
        @Volatile
        private var instance: ShurAnalysisDatabase? = null

        // Preserves existing tempo/energy cache when adding the offline fingerprint table.
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE track_audio_features ADD COLUMN fingerprintVersion INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `audio_fingerprints` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `trackId` TEXT NOT NULL,
                        `hash` INTEGER NOT NULL,
                        `timeFrame` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_audio_fingerprints_hash` ON `audio_fingerprints` (`hash`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_audio_fingerprints_trackId` ON `audio_fingerprints` (`trackId`)"
                )
            }
        }

        // Adds the local recognition benchmark trials table while keeping all cached audio analysis.
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `recognition_trials` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `timestampMs` INTEGER NOT NULL,
                        `correctTrackId` TEXT NOT NULL,
                        `correctSongTitle` TEXT NOT NULL,
                        `predictedTrackId` TEXT,
                        `predictedSongTitle` TEXT NOT NULL,
                        `noiseLevel` TEXT NOT NULL,
                        `clipLengthSeconds` INTEGER NOT NULL,
                        `matchTimeMs` INTEGER NOT NULL,
                        `alignedHits` INTEGER NOT NULL,
                        `confidence` REAL NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        // Adds offline listening events and focus sessions tables for My Stats.
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `listening_events` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `timestampMs` INTEGER NOT NULL,
                        `dateKey` TEXT NOT NULL,
                        `hourOfDay` INTEGER NOT NULL,
                        `trackId` TEXT NOT NULL,
                        `trackTitle` TEXT NOT NULL,
                        `artist` TEXT NOT NULL,
                        `eventType` TEXT NOT NULL,
                        `listenedSeconds` INTEGER NOT NULL,
                        `duringFocusSession` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_listening_events_dateKey` ON `listening_events` (`dateKey`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_listening_events_trackId` ON `listening_events` (`trackId`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `focus_sessions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `startedAtMs` INTEGER NOT NULL,
                        `endedAtMs` INTEGER NOT NULL,
                        `dateKey` TEXT NOT NULL,
                        `presetName` TEXT NOT NULL,
                        `plannedMinutes` INTEGER NOT NULL,
                        `actualSeconds` INTEGER NOT NULL,
                        `completed` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_focus_sessions_dateKey` ON `focus_sessions` (`dateKey`)"
                )
            }
        }

        // Adds persistent Favorites and user Playlists with local + YouTube track snapshots.
        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `saved_tracks` (
                        `trackId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `artist` TEXT NOT NULL,
                        `album` TEXT NOT NULL,
                        `year` INTEGER NOT NULL,
                        `formatMinimal` TEXT NOT NULL,
                        `formatRetro` TEXT NOT NULL,
                        `durationSeconds` INTEGER NOT NULL,
                        `folder` TEXT NOT NULL,
                        `contentUri` TEXT NOT NULL,
                        `albumArtUri` TEXT,
                        `mimeType` TEXT NOT NULL,
                        `sizeBytes` INTEGER NOT NULL,
                        `dateAddedSeconds` INTEGER NOT NULL,
                        `isOnline` INTEGER NOT NULL,
                        `savedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`trackId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `playlists` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `isSystem` INTEGER NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `playlist_tracks` (
                        `playlistId` TEXT NOT NULL,
                        `trackId` TEXT NOT NULL,
                        `position` INTEGER NOT NULL,
                        `addedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`playlistId`, `trackId`),
                        FOREIGN KEY(`playlistId`) REFERENCES `playlists`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_playlist_tracks_playlistId_position` ON `playlist_tracks` (`playlistId`, `position`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_playlist_tracks_trackId` ON `playlist_tracks` (`trackId`)"
                )
                val nowMs = System.currentTimeMillis()
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `playlists` (`id`, `name`, `isSystem`, `createdAtMs`, `updatedAtMs`)
                    VALUES ('$FAVORITES_PLAYLIST_ID', '$FAVORITES_PLAYLIST_NAME', 1, $nowMs, $nowMs)
                    """.trimIndent()
                )
            }
        }

        // Adds offline lyrics cache table (synced/plain LRCLIB text + per-track offset) without erasing existing data.
        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `lyrics_cache` (
                        `trackId` TEXT NOT NULL,
                        `lrclibId` INTEGER,
                        `matchedTitle` TEXT NOT NULL,
                        `matchedArtist` TEXT NOT NULL,
                        `albumName` TEXT NOT NULL,
                        `syncedLyrics` TEXT,
                        `plainLyrics` TEXT,
                        `isInstrumental` INTEGER NOT NULL,
                        `offsetMs` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`trackId`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): ShurAnalysisDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ShurAnalysisDatabase::class.java,
                    "shur_audio_analysis.db"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6
                    )
                    .build()
                    .also { instance = it }
            }
    }
}

/**
 * Repository hiding Room access from the ViewModel and UI layers.
 */
class AudioAnalysisRepository(context: Context) {

    private val db = ShurAnalysisDatabase.getInstance(context)
    private val dao = db.audioAnalysisDao()
    private val fingerprintDao = db.audioFingerprintDao()
    private val trialDao = db.recognitionTrialDao()
    private val listeningEventDao = db.listeningEventDao()
    private val focusSessionDao = db.focusSessionDao()
    private val lyricsCacheDao = db.lyricsCacheDao()

    val featuresMap: Flow<Map<String, TrackAudioFeatures>> = dao.observeAll()
        .map { rows -> rows.associate { it.trackId to it.toDomain() } }
        .flowOn(Dispatchers.Default)

    val indexedTrackCount: Flow<Int> = fingerprintDao.observeIndexedTrackCount()

    val recognitionTrials: Flow<List<RecognitionTrial>> = trialDao.observeAll()
        .map { rows -> rows.map { it.toDomain() } }
        .flowOn(Dispatchers.Default)

    val listeningEvents: Flow<List<ListeningEvent>> = listeningEventDao.observeAll()
        .map { rows -> rows.map { it.toDomain() } }
        .flowOn(Dispatchers.Default)

    val focusSessions: Flow<List<FocusSessionRecord>> = focusSessionDao.observeAll()
        .map { rows -> rows.map { it.toDomain() } }
        .flowOn(Dispatchers.Default)

    suspend fun getCachedEntitiesById(): Map<String, AudioFeatureEntity> = withContext(Dispatchers.IO) {
        dao.getAll().associateBy { it.trackId }
    }

    suspend fun saveAnalysisAndFingerprints(
        track: Track,
        features: TrackAudioFeatures,
        fingerprints: List<FingerprintHash>
    ) = withContext(Dispatchers.IO) {
        val entities = fingerprints.map { fp ->
            AudioFingerprintEntity(
                trackId = track.id,
                hash = fp.hash,
                timeFrame = fp.timeFrame
            )
        }
        fingerprintDao.replaceForTrack(track.id, entities)
        dao.upsert(
            AudioFeatureEntity(
                trackId = track.id,
                contentUri = track.contentUri,
                sizeBytes = track.sizeBytes,
                durationSeconds = track.durationSeconds,
                bpm = features.bpm,
                energy = features.energy,
                analyzedAtMs = features.analyzedAtMs,
                fingerprintVersion = CURRENT_FINGERPRINT_VERSION
            )
        )
    }

    /**
     * Finds every stored (trackId, hash, timeFrame) row matching our query clip's hashes.
     * SQLite limits IN(...) queries to 999 parameters, so we query in chunks of 900.
     */
    suspend fun findFingerprintMatches(
        queryHashes: List<FingerprintHash>
    ): List<Pair<String, FingerprintHash>> = withContext(Dispatchers.IO) {
        if (queryHashes.isEmpty()) return@withContext emptyList()
        val uniqueHashes = queryHashes.map { it.hash }.distinct()
        val results = ArrayList<Pair<String, FingerprintHash>>()
        for (chunk in uniqueHashes.chunked(900)) {
            val rows = fingerprintDao.findByHashes(chunk)
            for (row in rows) {
                results.add(row.trackId to FingerprintHash(hash = row.hash, timeFrame = row.timeFrame))
            }
        }
        results
    }

    suspend fun pruneDeletedTracks(validTrackIds: Set<String>) = withContext(Dispatchers.IO) {
        val existing = dao.getAll()
        existing.forEach { entity ->
            if (entity.trackId !in validTrackIds) {
                dao.deleteById(entity.trackId)
                fingerprintDao.deleteByTrackId(entity.trackId)
            }
        }
    }

    suspend fun saveTrial(trial: RecognitionTrial): RecognitionTrial = withContext(Dispatchers.IO) {
        val id = trialDao.insert(
            RecognitionTrialEntity(
                timestampMs = trial.timestampMs,
                correctTrackId = trial.correctTrackId,
                correctSongTitle = trial.correctSongTitle,
                predictedTrackId = trial.predictedTrackId,
                predictedSongTitle = trial.predictedSongTitle,
                noiseLevel = trial.noiseLevel.name,
                clipLengthSeconds = trial.clipLengthSeconds,
                matchTimeMs = trial.matchTimeMs,
                alignedHits = trial.alignedHits,
                confidence = trial.confidence
            )
        )
        trial.copy(id = id)
    }

    suspend fun deleteTrial(id: Long) = withContext(Dispatchers.IO) {
        trialDao.deleteById(id)
    }

    suspend fun clearTrials() = withContext(Dispatchers.IO) {
        trialDao.deleteAll()
    }

    suspend fun recordListeningEvent(event: ListeningEvent) = withContext(Dispatchers.IO) {
        listeningEventDao.insert(
            ListeningEventEntity(
                timestampMs = event.timestampMs,
                dateKey = event.dateKey,
                hourOfDay = event.hourOfDay,
                trackId = event.trackId,
                trackTitle = event.trackTitle,
                artist = event.artist,
                eventType = event.eventType.name,
                listenedSeconds = event.listenedSeconds,
                duringFocusSession = event.duringFocusSession
            )
        )
    }

    suspend fun recordFocusSession(session: FocusSessionRecord) = withContext(Dispatchers.IO) {
        focusSessionDao.insert(
            FocusSessionEntity(
                startedAtMs = session.startedAtMs,
                endedAtMs = session.endedAtMs,
                dateKey = session.dateKey,
                presetName = session.presetName,
                plannedMinutes = session.plannedMinutes,
                actualSeconds = session.actualSeconds,
                completed = session.completed
            )
        )
    }

    suspend fun clearListeningStats() = withContext(Dispatchers.IO) {
        listeningEventDao.deleteAll()
        focusSessionDao.deleteAll()
    }

    suspend fun getCachedLyrics(trackId: String): CachedLyrics? = withContext(Dispatchers.IO) {
        lyricsCacheDao.getByTrackId(trackId)?.toDomain()
    }

    suspend fun saveCachedLyrics(lyrics: CachedLyrics) = withContext(Dispatchers.IO) {
        lyricsCacheDao.upsert(
            LyricsCacheEntity(
                trackId = lyrics.trackId,
                lrclibId = lyrics.lrclibId,
                matchedTitle = lyrics.matchedTitle,
                matchedArtist = lyrics.matchedArtist,
                albumName = lyrics.albumName,
                syncedLyrics = lyrics.syncedLyrics,
                plainLyrics = lyrics.plainLyrics,
                isInstrumental = lyrics.isInstrumental,
                offsetMs = lyrics.offsetMs,
                updatedAtMs = lyrics.updatedAtMs
            )
        )
    }

    suspend fun updateLyricsOffset(trackId: String, offsetMs: Long) = withContext(Dispatchers.IO) {
        lyricsCacheDao.updateOffset(trackId, offsetMs, System.currentTimeMillis())
    }
}
