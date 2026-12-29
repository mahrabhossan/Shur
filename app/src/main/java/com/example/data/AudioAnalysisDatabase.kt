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
import com.example.core.state.NoiseLevel
import com.example.core.state.RecognitionTrial
import com.example.core.state.TrackAudioFeatures
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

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

@Database(
    entities = [
        AudioFeatureEntity::class,
        AudioFingerprintEntity::class,
        RecognitionTrialEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class ShurAnalysisDatabase : RoomDatabase() {
    abstract fun audioAnalysisDao(): AudioAnalysisDao
    abstract fun audioFingerprintDao(): AudioFingerprintDao
    abstract fun recognitionTrialDao(): RecognitionTrialDao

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

        fun getInstance(context: Context): ShurAnalysisDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ShurAnalysisDatabase::class.java,
                    "shur_audio_analysis.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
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

    val featuresMap: Flow<Map<String, TrackAudioFeatures>> = dao.observeAll().map { rows ->
        rows.associate { it.trackId to it.toDomain() }
    }

    val indexedTrackCount: Flow<Int> = fingerprintDao.observeIndexedTrackCount()

    val recognitionTrials: Flow<List<RecognitionTrial>> = trialDao.observeAll().map { rows ->
        rows.map { it.toDomain() }
    }

    suspend fun getCachedEntitiesById(): Map<String, AudioFeatureEntity> =
        dao.getAll().associateBy { it.trackId }

    suspend fun saveAnalysisAndFingerprints(
        track: Track,
        features: TrackAudioFeatures,
        fingerprints: List<FingerprintHash>
    ) {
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
    ): List<Pair<String, FingerprintHash>> {
        if (queryHashes.isEmpty()) return emptyList()
        val uniqueHashes = queryHashes.map { it.hash }.distinct()
        val results = ArrayList<Pair<String, FingerprintHash>>()
        for (chunk in uniqueHashes.chunked(900)) {
            val rows = fingerprintDao.findByHashes(chunk)
            for (row in rows) {
                results.add(row.trackId to FingerprintHash(hash = row.hash, timeFrame = row.timeFrame))
            }
        }
        return results
    }

    suspend fun pruneDeletedTracks(validTrackIds: Set<String>) {
        val existing = dao.getAll()
        existing.forEach { entity ->
            if (entity.trackId !in validTrackIds) {
                dao.deleteById(entity.trackId)
                fingerprintDao.deleteByTrackId(entity.trackId)
            }
        }
    }

    suspend fun saveTrial(trial: RecognitionTrial): RecognitionTrial {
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
        return trial.copy(id = id)
    }

    suspend fun deleteTrial(id: Long) {
        trialDao.deleteById(id)
    }

    suspend fun clearTrials() {
        trialDao.deleteAll()
    }
}
