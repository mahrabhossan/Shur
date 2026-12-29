package com.example.core.state

import kotlin.math.roundToInt

/**
 * Room background noise condition selected by the tester before recording a trial.
 */
enum class NoiseLevel(val label: String) {
    QUIET("Quiet"),
    MODERATE("Moderate"),
    LOUD("Loud");

    companion object {
        fun fromStored(value: String): NoiseLevel =
            entries.firstOrNull { it.name == value } ?: QUIET
    }
}

/**
 * One completed offline song recognition benchmark trial.
 */
data class RecognitionTrial(
    val id: Long = 0L,
    val timestampMs: Long,
    val correctTrackId: String,
    val correctSongTitle: String,
    val predictedTrackId: String?,
    val predictedSongTitle: String,
    val noiseLevel: NoiseLevel,
    val clipLengthSeconds: Int,
    val matchTimeMs: Long,
    val alignedHits: Int = 0,
    val confidence: Float = 0f
) {
    val isNotFound: Boolean
        get() = predictedTrackId == null

    val isCorrect: Boolean
        get() = predictedTrackId != null && predictedTrackId == correctTrackId
}

/**
 * Live UI state for running a new trial on the Recognition Test screen.
 */
data class RecognitionTestRunState(
    val isRecording: Boolean = false,
    val isMatching: Boolean = false,
    val audioLevel: Float = 0f,
    val selectedCorrectTrackId: String? = null,
    val selectedNoiseLevel: NoiseLevel = NoiseLevel.QUIET,
    val selectedClipLengthSeconds: Int = 5,
    val lastTrialResult: RecognitionTrial? = null,
    val micPermissionDenied: Boolean = false,
    val errorMessageRes: Int? = null
)

/**
 * Aggregated accuracy & speed metrics computed across all recorded trials.
 */
data class RecognitionTestSummary(
    val totalTrials: Int = 0,
    val correctTrials: Int = 0,
    val wrongTrials: Int = 0,
    val notFoundTrials: Int = 0,
    val accuracyPercent: Float = 0f,
    val avgMatchTimeMs: Long = 0L,
    val accuracyByNoise: Map<NoiseLevel, Pair<Int, Int>> = emptyMap()
)

/**
 * Pure Kotlin helper for calculating trial accuracy stats and exporting RFC-4180 CSV reports.
 */
object RecognitionTestEngine {

    val CLIP_LENGTH_OPTIONS_SECONDS = listOf(3, 5, 8)

    fun computeSummary(trials: List<RecognitionTrial>): RecognitionTestSummary {
        if (trials.isEmpty()) return RecognitionTestSummary()

        var correct = 0
        var wrong = 0
        var notFound = 0
        var totalMatchMs = 0L
        val noiseCounts = NoiseLevel.entries.associateWith { 0 to 0 }.toMutableMap()

        for (trial in trials) {
            totalMatchMs += trial.matchTimeMs.coerceAtLeast(0L)
            val prevNoise = noiseCounts[trial.noiseLevel] ?: (0 to 0)
            if (trial.isCorrect) {
                correct++
                noiseCounts[trial.noiseLevel] = (prevNoise.first + 1) to (prevNoise.second + 1)
            } else {
                if (trial.isNotFound) notFound++ else wrong++
                noiseCounts[trial.noiseLevel] = prevNoise.first to (prevNoise.second + 1)
            }
        }

        val total = trials.size
        val accuracy = (correct.toFloat() / total.toFloat()) * 100f
        val avgMs = totalMatchMs / total

        return RecognitionTestSummary(
            totalTrials = total,
            correctTrials = correct,
            wrongTrials = wrong,
            notFoundTrials = notFound,
            accuracyPercent = accuracy,
            avgMatchTimeMs = avgMs,
            accuracyByNoise = noiseCounts
        )
    }

    /**
     * Formats trials into a spreadsheet-friendly CSV string.
     * Escapes quotes, commas, and newlines according to RFC 4180.
     */
    fun exportToCsv(trials: List<RecognitionTrial>): String {
        val sb = StringBuilder()
        sb.appendLine(
            "trial_id,timestamp_ms,correct_song,predicted_song,result,noise_level,clip_length_s,match_time_ms,aligned_hits,confidence_pct"
        )
        for (trial in trials) {
            val resultLabel = when {
                trial.isCorrect -> "CORRECT"
                trial.isNotFound -> "NOT_FOUND"
                else -> "WRONG"
            }
            val confidencePct = (trial.confidence * 100f).roundToInt().coerceIn(0, 100)
            sb.append(trial.id)
            sb.append(',')
            sb.append(trial.timestampMs)
            sb.append(',')
            sb.append(escapeCsvField(trial.correctSongTitle))
            sb.append(',')
            sb.append(escapeCsvField(trial.predictedSongTitle))
            sb.append(',')
            sb.append(resultLabel)
            sb.append(',')
            sb.append(trial.noiseLevel.label)
            sb.append(',')
            sb.append(trial.clipLengthSeconds)
            sb.append(',')
            sb.append(trial.matchTimeMs)
            sb.append(',')
            sb.append(trial.alignedHits)
            sb.append(',')
            sb.append(confidencePct)
            sb.appendLine()
        }
        return sb.toString()
    }

    fun escapeCsvField(raw: String): String {
        val needsQuotes = raw.contains(',') || raw.contains('"') || raw.contains('\n') || raw.contains('\r')
        if (!needsQuotes) return raw
        return "\"" + raw.replace("\"", "\"\"") + "\""
    }
}
