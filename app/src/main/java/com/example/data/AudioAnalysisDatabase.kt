package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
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

@Database(
    entities = [
        AudioFeatureEntity::class,
        AudioFingerprintEntity::class,
        RecognitionTrialEntity::class,
        ListeningEventEntity::class,
        FocusSessionEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class ShurAnalysisDatabase : RoomDatabase() {
    abstract fun audioAnalysisDao(): AudioAnalysisDao
    abstract fun audioFingerprintDao(): AudioFingerprintDao
    abstract fun recognitionTrialDao(): RecognitionTrialDao
    abstract fun listeningEventDao(): ListeningEventDao
    abstract fun focusSessionDao(): FocusSessionDao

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

        fun getInstance(context: Context): ShurAnalysisDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ShurAnalysisDatabase::class.java,
                    "shur_audio_analysis.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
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
}
