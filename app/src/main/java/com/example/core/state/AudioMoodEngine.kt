package com.example.core.state

import com.example.core.model.Track
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Cached tempo (beats per minute) and energy (0.0 calm .. 1.0 intense) for one local song.
 */
data class TrackAudioFeatures(
    val trackId: String,
    val bpm: Int,
    val energy: Float,
    val analyzedAtMs: Long = 0L
) {
    /**
     * Turns the numeric energy score into a friendly one-word label for the UI.
     */
    fun moodLabel(): String = when {
        energy < 0.38f -> "Calm"
        energy < 0.66f -> "Balanced"
        else -> "Upbeat"
    }

    /**
     * Short metadata line like "92 BPM · Calm".
     */
    fun summary(): String = "$bpm BPM · ${moodLabel()}"
}

/**
 * Live progress while songs are being analysed in the background.
 */
data class LibraryAnalysisProgress(
    val analyzedCount: Int = 0,
    val totalCount: Int = 0,
    val isRunning: Boolean = false
) {
    val isComplete: Boolean
        get() = totalCount > 0 && analyzedCount >= totalCount && !isRunning
}

/**
 * Pure Kotlin audio mood analyser and queue builder.
 *
 * No Android imports are used here so the math can be unit-tested quickly on the JVM.
 */
object AudioMoodEngine {

    private const val MIN_BPM = 60
    private const val MAX_BPM = 190

    // Frame length in milliseconds (~46 ms balances time precision and noise resistance).
    private const val FRAME_MS = 46

    /**
     * Estimates a song's tempo (BPM) and energy (0..1) from raw 16-bit PCM audio samples.
     *
     * How the method works in plain English:
     * 1. Mix channels to mono so we measure the overall song instead of just left or right.
     * 2. Chop the audio into short ~46 ms slices ("frames") and measure each slice's loudness (RMS).
     * 3. Compute an overall energy score (0 = very quiet/calm, 1 = very loud/intense) by combining
     *    average loudness with how strongly peaks stand out.
     * 4. Build an "onset envelope" by recording upward jumps in loudness from one frame to the next.
     *    Drum hits, piano attacks, and guitar strums create clear spikes.
     * 5. Use autocorrelation on those spikes across lags matching 60–190 BPM to find which repeating
     *    beat spacing lines up best with itself.
     * 6. Apply a gentle preference toward the natural 80–155 BPM range so we avoid common
     *    half-time (e.g. 62 instead of 124) or double-time errors.
     */
    fun estimateFromPcm(
        samples: ShortArray,
        sampleRate: Int,
        channelCount: Int = 1
    ): Pair<Int, Float> {
        if (samples.isEmpty() || sampleRate <= 0) return 96 to 0.3f

        val channels = channelCount.coerceAtLeast(1)
        val totalFrames = samples.size / channels
        if (totalFrames < sampleRate / 2) return 96 to 0.3f

        // Step 1: Mix down interleaved channels (e.g., L/R stereo) into a single mono array.
        val mono = FloatArray(totalFrames)
        val scale = 1f / (32768f * channels)
        for (i in 0 until totalFrames) {
            var sum = 0f
            val base = i * channels
            for (c in 0 until channels) {
                sum += samples[base + c].toFloat()
            }
            mono[i] = sum * scale
        }

        // Step 2: Measure RMS loudness for each short frame (~46 ms).
        val frameSize = ((sampleRate * FRAME_MS) / 1000).coerceAtLeast(256)
        val hopSize = (frameSize / 2).coerceAtLeast(128) // 50% overlap makes beats smoother.
        val numWindows = ((mono.size - frameSize) / hopSize) + 1
        if (numWindows < 16) return 96 to 0.3f

        val rmsValues = FloatArray(numWindows)
        var rmsSum = 0f
        var rmsMax = 0f
        for (w in 0 until numWindows) {
            val start = w * hopSize
            var sqSum = 0f
            for (j in 0 until frameSize) {
                val v = mono[start + j]
                sqSum += v * v
            }
            val rms = sqrt(sqSum / frameSize)
            rmsValues[w] = rms
            rmsSum += rms
            if (rms > rmsMax) rmsMax = rms
        }

        // Step 3: Turn RMS loudness into a simple 0..1 energy score.
        // We combine average loudness (main indicator of intensity) with peak loudness
        // (captures punchy tracks that still have quiet gaps between hits).
        val meanRms = rmsSum / numWindows
        var varianceSum = 0f
        for (rms in rmsValues) {
            val diff = rms - meanRms
            varianceSum += diff * diff
        }
        val dynamicSpread = sqrt(varianceSum / numWindows)
        val rawEnergy = (meanRms * 2.4f) + (rmsMax * 0.45f) + (dynamicSpread * 0.9f)
        val energy = rawEnergy.coerceIn(0.05f, 0.98f)

        // Step 4: Onset envelope — keep only positive loudness jumps from frame to frame.
        // These upward spikes highlight when a beat or note starts.
        val onsets = FloatArray(numWindows - 1)
        var onsetMean = 0f
        for (i in 1 until numWindows) {
            val rise = (rmsValues[i] - rmsValues[i - 1]).coerceAtLeast(0f)
            onsets[i - 1] = rise
            onsetMean += rise
        }
        onsetMean /= onsets.size.coerceAtLeast(1)

        // Subtract the tiny average so steady background hum doesn't dominate autocorrelation.
        for (i in onsets.indices) {
            onsets[i] = (onsets[i] - onsetMean * 0.6f).coerceAtLeast(0f)
        }

        // Step 5: Autocorrelation over lags that correspond to 60..190 BPM.
        // For each candidate BPM, we multiply each onset spike with the spike one beat later
        // and add them up. The true tempo creates the strongest repeating match.
        val windowsPerSecond = sampleRate.toFloat() / hopSize.toFloat()
        val minLag = (windowsPerSecond * 60f / MAX_BPM).roundToInt().coerceAtLeast(2)
        val maxLag = (windowsPerSecond * 60f / MIN_BPM).roundToInt().coerceAtMost(onsets.size / 2)

        if (maxLag <= minLag) {
            val fallbackBpm = (72 + (energy * 64)).roundToInt().coerceIn(MIN_BPM, MAX_BPM)
            return fallbackBpm to energy
        }

        var bestScore = -1f
        var bestBpm = 100
        for (lag in minLag..maxLag) {
            var corr = 0f
            val limit = onsets.size - lag
            for (i in 0 until limit) {
                corr += onsets[i] * onsets[i + lag]
            }
            val normalizedCorr = corr / limit.coerceAtLeast(1)
            val candidateBpm = (windowsPerSecond * 60f) / lag.toFloat()

            // Step 6: Gentle perceptual weighting around ~112 BPM reduces half-time / double-time mistakes.
            val distFromCenter = (candidateBpm - 112f) / 55f
            val tempoWeight = 1f / (1f + 0.35f * distFromCenter * distFromCenter)
            val weightedScore = normalizedCorr * tempoWeight

            if (weightedScore > bestScore) {
                bestScore = weightedScore
                bestBpm = candidateBpm.roundToInt().coerceIn(MIN_BPM, MAX_BPM)
            }
        }

        // If the clip had almost no beat spikes (e.g., pure ambient pad or drone),
        // fall back to a calm tempo estimate derived from energy rather than returning noise.
        if (bestScore <= 0.00001f) {
            bestBpm = (68 + (energy * 48)).roundToInt().coerceIn(MIN_BPM, 125)
        }

        return bestBpm to energy
    }

    /**
     * Builds a "Play similar" queue starting with [seedTrack], followed by the closest songs
     * in tempo and energy.
     *
     * Distance formula (lower = more similar):
     *   distance = 0.55 * |energy diff| + 0.45 * |bpm diff / 80|
     * Energy gets slightly higher weight so calm songs stay calm and upbeat songs stay upbeat.
     */
    fun buildSimilarQueue(
        seedTrack: Track,
        allTracks: List<Track>,
        featuresById: Map<String, TrackAudioFeatures>,
        maxTracks: Int = 25
    ): List<Track> {
        val seedFeatures = featuresById[seedTrack.id]
        val candidates = allTracks.filter { it.id != seedTrack.id && it.contentUri.isNotBlank() }

        val ranked = if (seedFeatures != null) {
            candidates.sortedBy { track ->
                val f = featuresById[track.id]
                if (f != null) {
                    val energyDiff = abs(f.energy - seedFeatures.energy)
                    val bpmDiff = abs(f.bpm - seedFeatures.bpm).toFloat() / 80f
                    (0.55f * energyDiff) + (0.45f * bpmDiff)
                } else {
                    // Place unanalysed songs after analysed ones, keeping same artist/album closer.
                    when {
                        track.artist == seedTrack.artist -> 1.5f
                        track.folder == seedTrack.folder -> 1.8f
                        else -> 2.2f
                    }
                }
            }
        } else {
            // If the seed song hasn't finished analysing yet, group by artist/album/folder first.
            candidates.sortedBy { track ->
                when {
                    track.album == seedTrack.album -> 0
                    track.artist == seedTrack.artist -> 1
                    track.folder == seedTrack.folder -> 2
                    else -> 3
                }
            }
        }

        return listOf(seedTrack) + ranked.take((maxTracks - 1).coerceAtLeast(0))
    }

    /**
     * Builds an automatic "Calm queue" by picking the lowest-energy, gentlest-tempo songs.
     *
     * Calmness score (lower = calmer):
     *   calmScore = 0.70 * energy + 0.30 * normalizedBpm
     * Tracks that haven't been analysed yet are kept after analysed calm tracks.
     */
    fun buildCalmQueue(
        allTracks: List<Track>,
        featuresById: Map<String, TrackAudioFeatures>,
        maxTracks: Int = 20
    ): List<Track> {
        val playable = allTracks.filter { it.contentUri.isNotBlank() }
        val analysed = playable.filter { it.id in featuresById }

        if (analysed.isEmpty()) {
            return playable.take(maxTracks)
        }

        val ranked = analysed.sortedBy { track ->
            val f = featuresById.getValue(track.id)
            val normBpm = ((f.bpm - MIN_BPM).toFloat() / (MAX_BPM - MIN_BPM).toFloat()).coerceIn(0f, 1f)
            (0.70f * f.energy) + (0.30f * normBpm)
        }

        // Prefer genuinely calm tracks when enough exist; otherwise include the calmest available.
        val calmOnly = ranked.filter { featuresById.getValue(it.id).energy <= 0.58f }
        val selection = if (calmOnly.size >= 3) calmOnly else ranked
        return selection.take(maxTracks)
    }
}
