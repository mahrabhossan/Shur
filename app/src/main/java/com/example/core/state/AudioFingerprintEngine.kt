package com.example.core.state

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * One bright note/frequency spike found in the spectrogram.
 * [timeFrame] is which slice of time it appeared in, and [freqBin] is its pitch bucket.
 */
data class SpectralPeak(
    val timeFrame: Int,
    val freqBin: Int,
    val magnitude: Float
)

/**
 * One compact fingerprint hash built from a pair of nearby peaks.
 * Storing only the hash plus the first peak's [timeFrame] lets us match songs quickly offline.
 */
data class FingerprintHash(
    val hash: Long,
    val timeFrame: Int
)

/**
 * Winning song match after checking which song has the strongest consistent time offset.
 */
data class FingerprintMatch(
    val trackId: String,
    val alignedHits: Int,
    val offsetFrames: Int,
    val confidence: Float,
    val totalQueryHashes: Int
)

/**
 * Pure Kotlin offline song recognition engine (Shazam-style audio fingerprinting).
 *
 * Every step works 100% locally with no Android or internet dependencies:
 * 1. Mix audio down to mono and resample to 11,025 Hz (fast & keeps main musical frequencies).
 * 2. Slice audio into overlapping windows, apply a Hann window, and run FFT to build a spectrogram.
 * 3. Pick the loudest frequency peaks inside each frequency band.
 * 4. Pair each anchor peak with a few later target peaks to create compact hashes.
 * 5. Match a recorded clip by finding a song whose matching hashes line up at the same time offset.
 */
object AudioFingerprintEngine {

    // 11,025 Hz covers frequencies up to ~5,512 Hz — ideal for melodies, vocals, and chords.
    const val TARGET_SAMPLE_RATE = 11_025

    // 1024 samples per FFT window (~93 ms). Step forward by 512 samples (~46 ms overlap).
    const val FFT_SIZE = 1024
    const val HOP_SIZE = 512

    // Only look at musically useful bins (~300 Hz to ~4,500 Hz) to ignore rumble and hiss.
    private const val MIN_BIN = 28
    private const val MAX_BIN = 420

    // Split the frequency range into 6 bands so loud bass doesn't hide vocals or treble notes.
    private val BAND_EDGES = intArrayOf(28, 56, 96, 152, 224, 312, 420)

    // Keep up to 4 strongest peaks per time frame for crisp, compact fingerprints.
    private const val MAX_PEAKS_PER_FRAME = 4

    // Pair each anchor peak with up to 3 later peaks occurring 2..20 frames later (~0.09s..0.93s).
    private const val FAN_VALUE = 3
    private const val MIN_DELTA_FRAMES = 2
    private const val MAX_DELTA_FRAMES = 20
    private const val MAX_FREQ_DELTA_BINS = 160

    // Minimum aligned hash hits needed before we trust a match instead of returning "not found".
    const val DEFAULT_MIN_ALIGNED_HITS = 8

    // Precomputed Hann window tapers each frame's edges to zero so FFT doesn't invent fake spikes.
    private val hannWindow = FloatArray(FFT_SIZE) { i ->
        (0.5 * (1.0 - cos(2.0 * PI * i / (FFT_SIZE - 1)))).toFloat()
    }

    /**
     * Converts any PCM recording (mono or stereo, any sample rate) into a mono 11,025 Hz array
     * scaled to -1.0..+1.0.
     */
    fun resampleToMono(
        samples: ShortArray,
        sampleRate: Int,
        channelCount: Int,
        targetRate: Int = TARGET_SAMPLE_RATE
    ): FloatArray {
        if (samples.isEmpty() || sampleRate <= 0 || channelCount <= 0) return FloatArray(0)
        val channels = channelCount.coerceAtLeast(1)
        val frameCount = samples.size / channels
        if (frameCount == 0) return FloatArray(0)

        // Step 1a: average all channels down to a single mono track.
        val mono = FloatArray(frameCount)
        var outIndex = 0
        var i = 0
        while (outIndex < frameCount && i + channels <= samples.size) {
            var sum = 0f
            for (ch in 0 until channels) {
                sum += samples[i + ch].toFloat() / 32768f
            }
            mono[outIndex] = sum / channels
            i += channels
            outIndex++
        }

        if (sampleRate == targetRate) return mono

        // Step 1b: resample with simple linear interpolation between neighboring samples.
        val ratio = sampleRate.toDouble() / targetRate.toDouble()
        val targetLength = (mono.size / ratio).toInt()
        if (targetLength <= 0) return FloatArray(0)

        val resampled = FloatArray(targetLength)
        for (idx in 0 until targetLength) {
            val srcPos = idx * ratio
            val low = srcPos.toInt().coerceAtMost(mono.lastIndex)
            val high = (low + 1).coerceAtMost(mono.lastIndex)
            val frac = (srcPos - low).toFloat()
            resampled[idx] = mono[low] * (1f - frac) + mono[high] * frac
        }
        return resampled
    }

    /**
     * Multiplies a single frame of audio by the Hann window in place.
     */
    fun applyHannWindow(frame: FloatArray) {
        val len = frame.size.coerceAtMost(hannWindow.size)
        for (i in 0 until len) {
            frame[i] *= hannWindow[i]
        }
    }

    /**
     * Iterative radix-2 Cooley-Tukey FFT (runs in place).
     * Turns a chunk of time-domain audio waves into frequency strengths.
     * Array length must be a power of 2 (like 1024).
     */
    fun fftInPlace(real: FloatArray, imag: FloatArray) {
        val n = real.size
        // Reorder samples by reversing their binary index bits so pairs combine cleanly.
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while ((j and bit) != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tmpR = real[i]
                real[i] = real[j]
                real[j] = tmpR
                val tmpI = imag[i]
                imag[i] = imag[j]
                imag[j] = tmpI
            }
        }

        // Combine smaller transforms into bigger ones until we have the full spectrum.
        var size = 2
        while (size <= n) {
            val half = size / 2
            val angleStep = -2.0 * PI / size
            var start = 0
            while (start < n) {
                for (k in 0 until half) {
                    val angle = angleStep * k
                    val wr = cos(angle).toFloat()
                    val wi = sin(angle).toFloat()
                    val even = start + k
                    val odd = even + half
                    val tr = wr * real[odd] - wi * imag[odd]
                    val ti = wr * imag[odd] + wi * real[odd]
                    real[odd] = real[even] - tr
                    imag[odd] = imag[even] - ti
                    real[even] += tr
                    imag[even] += ti
                }
                start += size
            }
            size = size shl 1
        }
    }

    /**
     * Builds a 2D spectrogram: rows are time frames, columns are frequency bins (0..FFT_SIZE/2).
     * We use log magnitude (ln(1 + mag)) so quiet instruments aren't drowned out by drums.
     */
    fun computeSpectrogram(
        mono: FloatArray,
        fftSize: Int = FFT_SIZE,
        hopSize: Int = HOP_SIZE
    ): Array<FloatArray> {
        if (mono.size < fftSize) return emptyArray()
        val frameCount = ((mono.size - fftSize) / hopSize) + 1
        val bins = fftSize / 2
        val spectrogram = Array(frameCount) { FloatArray(bins) }
        val real = FloatArray(fftSize)
        val imag = FloatArray(fftSize)

        for (frameIdx in 0 until frameCount) {
            val offset = frameIdx * hopSize
            for (k in 0 until fftSize) {
                real[k] = mono[offset + k]
                imag[k] = 0f
            }
            // Step 2a: smooth the frame edges with a Hann window.
            applyHannWindow(real)
            // Step 2b: run the FFT to measure each frequency's strength.
            fftInPlace(real, imag)
            // Step 2c: convert complex numbers into easy-to-compare log loudness values.
            val row = spectrogram[frameIdx]
            for (b in 0 until bins) {
                val mag = sqrt(real[b] * real[b] + imag[b] * imag[b])
                row[b] = ln(1f + mag)
            }
        }
        return spectrogram
    }

    /**
     * Step 3: Picks standout peaks from the spectrogram.
     * In each time frame we take the loudest bin from each of our 6 frequency bands,
     * keep only those louder than the frame's dynamic average, and check that each peak
     * stands out above its immediate neighbors in pitch and time.
     */
    fun pickPeaks(spectrogram: Array<FloatArray>): List<SpectralPeak> {
        if (spectrogram.size < 3) return emptyList()
        val peaks = ArrayList<SpectralPeak>(spectrogram.size * 2)

        for (t in spectrogram.indices) {
            val frame = spectrogram[t]
            val bandPeaks = ArrayList<SpectralPeak>(BAND_EDGES.size - 1)
            var bandSum = 0f

            for (band in 0 until BAND_EDGES.size - 1) {
                val startBin = BAND_EDGES[band].coerceAtLeast(MIN_BIN)
                val endBin = BAND_EDGES[band + 1].coerceAtMost(MAX_BIN).coerceAtMost(frame.lastIndex)
                if (startBin >= endBin) continue

                var bestBin = startBin
                var bestMag = -1f
                for (b in startBin until endBin) {
                    val m = frame[b]
                    if (m > bestMag) {
                        bestMag = m
                        bestBin = b
                    }
                }
                bandSum += bestMag
                bandPeaks.add(SpectralPeak(timeFrame = t, freqBin = bestBin, magnitude = bestMag))
            }

            if (bandPeaks.isEmpty()) continue
            val dynamicThreshold = (bandSum / bandPeaks.size) * 1.15f

            val frameAccepted = ArrayList<SpectralPeak>(MAX_PEAKS_PER_FRAME)
            for (candidate in bandPeaks) {
                if (candidate.magnitude < 0.12f || candidate.magnitude < dynamicThreshold) continue
                if (isLocalMaximum(spectrogram, t, candidate.freqBin, candidate.magnitude)) {
                    frameAccepted.add(candidate)
                }
            }

            // Keep only the strongest peaks in this frame so database size stays lean.
            frameAccepted.sortByDescending { it.magnitude }
            val limit = frameAccepted.size.coerceAtMost(MAX_PEAKS_PER_FRAME)
            for (i in 0 until limit) {
                peaks.add(frameAccepted[i])
            }
        }

        return peaks
    }

    private fun isLocalMaximum(
        spectrogram: Array<FloatArray>,
        t: Int,
        freqBin: Int,
        mag: Float
    ): Boolean {
        val fStart = (freqBin - 2).coerceAtLeast(MIN_BIN)
        val fEnd = (freqBin + 2).coerceAtMost(spectrogram[t].lastIndex)

        // Must beat neighboring frequencies in the same frame.
        val current = spectrogram[t]
        for (f in fStart..fEnd) {
            if (f != freqBin && current[f] > mag) return false
        }

        // Must not be overshadowed by the immediately previous or next frame at the same pitch.
        if (t > 0 && spectrogram[t - 1][freqBin] > mag) return false
        if (t < spectrogram.lastIndex && spectrogram[t + 1][freqBin] >= mag) return false

        return true
    }

    /**
     * Step 4: Turns peaks into compact hashes by pairing each anchor peak with up to 3 later peaks.
     * Packing (f1, f2, dt) into one Long ignores *when* the song started, so a clip from 1:30
     * still produces the exact same hash as the original track.
     */
    fun generateHashes(peaks: List<SpectralPeak>): List<FingerprintHash> {
        if (peaks.size < 2) return emptyList()
        val sorted = peaks.sortedWith(compareBy<SpectralPeak> { it.timeFrame }.thenBy { it.freqBin })
        val hashes = ArrayList<FingerprintHash>(sorted.size * FAN_VALUE)

        for (i in sorted.indices) {
            val anchor = sorted[i]
            var paired = 0
            for (j in i + 1 until sorted.size) {
                val target = sorted[j]
                val dt = target.timeFrame - anchor.timeFrame
                if (dt < MIN_DELTA_FRAMES) continue
                if (dt > MAX_DELTA_FRAMES) break
                if (abs(target.freqBin - anchor.freqBin) > MAX_FREQ_DELTA_BINS) continue

                val packedHash = packHash(anchor.freqBin, target.freqBin, dt)
                hashes.add(FingerprintHash(hash = packedHash, timeFrame = anchor.timeFrame))
                paired++
                if (paired >= FAN_VALUE) break
            }
        }
        return hashes
    }

    private fun packHash(f1: Int, f2: Int, dt: Int): Long {
        val a = f1.toLong() and 0x3FFL
        val b = f2.toLong() and 0x3FFL
        val c = dt.toLong() and 0x3FFL
        return (a shl 20) or (b shl 10) or c
    }

    /**
     * Runs the full offline pipeline on raw PCM audio:
     * resample -> spectrogram (Hann + FFT) -> pick peaks -> generate hashes.
     */
    fun fingerprintPcm(
        samples: ShortArray,
        sampleRate: Int,
        channelCount: Int
    ): List<FingerprintHash> {
        val mono = resampleToMono(samples, sampleRate, channelCount, TARGET_SAMPLE_RATE)
        return fingerprintMono11k(mono)
    }

    /**
     * Shortcut when audio is already mono at 11,025 Hz.
     */
    fun fingerprintMono11k(mono: FloatArray): List<FingerprintHash> {
        val spectrogram = computeSpectrogram(mono, FFT_SIZE, HOP_SIZE)
        if (spectrogram.isEmpty()) return emptyList()
        val peaks = pickPeaks(spectrogram)
        return generateHashes(peaks)
    }

    /**
     * Step 5: Matches a recorded clip by checking for consistent time offsets.
     *
     * For every hash that exists in both the clip and a library song, we compute:
     *     offset = dbTimeFrame - queryTimeFrame
     *
     * Random accidents scatter across random offsets, while the real song stacks up lots of hits
     * at the *exact same* offset. If the top spike is too small or too close to a runner-up song,
     * we return null so the app honestly shows "Not found".
     */
    fun matchByTimeOffset(
        queryHashes: List<FingerprintHash>,
        candidateMatches: List<Pair<String, FingerprintHash>>,
        minAlignedHits: Int = DEFAULT_MIN_ALIGNED_HITS
    ): FingerprintMatch? {
        if (queryHashes.isEmpty() || candidateMatches.isEmpty()) return null

        // Group query timestamps by hash for fast lookup (one hash can appear more than once).
        val queryTimesByHash = HashMap<Long, MutableList<Int>>(queryHashes.size)
        for (q in queryHashes) {
            queryTimesByHash.getOrPut(q.hash) { ArrayList(2) }.add(q.timeFrame)
        }

        // Count how many times each (trackId, offset) pair agrees.
        val trackBestOffset = HashMap<String, Pair<Int, Int>>()
        val offsetHistograms = HashMap<String, HashMap<Int, Int>>()

        for ((trackId, dbEntry) in candidateMatches) {
            val qTimes = queryTimesByHash[dbEntry.hash] ?: continue
            val histogram = offsetHistograms.getOrPut(trackId) { HashMap() }
            for (qTime in qTimes) {
                val offset = dbEntry.timeFrame - qTime
                val count = (histogram[offset] ?: 0) + 1
                histogram[offset] = count
                val prevBest = trackBestOffset[trackId]
                if (prevBest == null || count > prevBest.second) {
                    trackBestOffset[trackId] = offset to count
                }
            }
        }

        // Pick the song with the tallest single-offset spike, and remember the runner-up song.
        var bestTrackId: String? = null
        var bestOffset = 0
        var bestHits = 0
        var secondBestHits = 0

        for ((trackId, bestPair) in trackBestOffset) {
            val hits = bestPair.second
            if (hits > bestHits) {
                secondBestHits = bestHits
                bestHits = hits
                bestTrackId = trackId
                bestOffset = bestPair.first
            } else if (hits > secondBestHits) {
                secondBestHits = hits
            }
        }

        val winner = bestTrackId ?: return null

        // Guardrail 1: reject low-hit noise or silence.
        if (bestHits < minAlignedHits) return null

        // Guardrail 2: reject ambiguous ties where another song matched almost as well.
        if (secondBestHits > 0 && (bestHits < secondBestHits + 3 || bestHits < secondBestHits * 1.35f)) {
            return null
        }

        // Confidence combines match ratio with how cleanly the spike stood out.
        val hitRatio = (bestHits.toFloat() / queryHashes.size.coerceAtLeast(1)).coerceIn(0f, 1f)
        val dominance = if (secondBestHits == 0) 1f else ((bestHits - secondBestHits).toFloat() / bestHits).coerceIn(0f, 1f)
        val confidence = ((hitRatio * 1.8f).coerceAtMost(0.75f) + dominance * 0.25f).coerceIn(0f, 1f)

        return FingerprintMatch(
            trackId = winner,
            alignedHits = bestHits,
            offsetFrames = bestOffset,
            confidence = confidence,
            totalQueryHashes = queryHashes.size
        )
    }

    /**
     * Converts a frame offset into whole seconds for display in the UI.
     */
    fun framesToSeconds(frames: Int): Int =
        ((frames.coerceAtLeast(0).toFloat() * HOP_SIZE) / TARGET_SAMPLE_RATE).toInt()
}
