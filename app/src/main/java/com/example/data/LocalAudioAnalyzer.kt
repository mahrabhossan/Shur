package com.example.data

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import com.example.core.state.AudioFingerprintEngine
import com.example.core.state.AudioMoodEngine
import com.example.core.state.FingerprintHash
import com.example.core.state.TrackAudioFeatures
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteOrder

/**
 * Combined offline result produced from one decode pass of a local audio file:
 * - [features]: tempo (BPM) and energy (0..1) for Play Similar / Calm Queue.
 * - [fingerprints]: compact peak-pair hashes for offline song recognition.
 */
data class LocalTrackAnalysisResult(
    val features: TrackAudioFeatures,
    val fingerprints: List<FingerprintHash>
)

/**
 * Decodes a representative slice of a local audio file on the phone (100% offline),
 * mixes it down to mono 11,025 Hz on the fly to keep memory small, and computes both:
 * 1. Tempo (BPM) & energy via [AudioMoodEngine].
 * 2. Spectrogram FFT peak-pair fingerprints via [AudioFingerprintEngine].
 *
 * Decoding up to 35 seconds starting ~20% into longer songs avoids quiet intros
 * and gives plenty of memorable chorus/verse hashes to match microphone clips against.
 */
class LocalAudioAnalyzer(private val context: Context) {

    suspend fun analyzeAndFingerprint(
        trackId: String,
        contentUri: String,
        durationSeconds: Int
    ): LocalTrackAnalysisResult? = withContext(Dispatchers.IO) {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, Uri.parse(contentUri), null)

            // Find the first audio track inside the container.
            var audioTrackIndex = -1
            var inputFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    inputFormat = format
                    break
                }
            }
            if (audioTrackIndex < 0 || inputFormat == null) return@withContext null

            val mime = inputFormat.getString(MediaFormat.KEY_MIME) ?: return@withContext null
            extractor.selectTrack(audioTrackIndex)

            // Skip past quiet intros on songs longer than ~50 seconds.
            val durationUs = if (inputFormat.containsKey(MediaFormat.KEY_DURATION)) {
                inputFormat.getLong(MediaFormat.KEY_DURATION)
            } else {
                durationSeconds.toLong() * 1_000_000L
            }
            if (durationUs > 50_000_000L) {
                extractor.seekTo(durationUs / 5L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            }

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(inputFormat, null, null, 0)
            codec.start()

            var sampleRate = if (inputFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } else {
                44_100
            }
            var channelCount = if (inputFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            } else {
                1
            }

            // Cap buffer to 35 seconds at 11,025 Hz mono (~770 KB in memory).
            val targetRate = AudioFingerprintEngine.TARGET_SAMPLE_RATE
            val targetSeconds = 35
            val maxMonoSamples = targetRate * targetSeconds
            val mono11kShorts = ShortArray(maxMonoSamples)
            var monoCount = 0

            // Track fractional source position so consecutive decoder buffers resample smoothly.
            var srcPos = 0.0
            var tempPcm = ShortArray(8192)
            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var iterations = 0

            while (!outputDone && monoCount < maxMonoSamples && iterations < 2400) {
                iterations++

                if (!inputDone) {
                    val inIndex = codec.dequeueInputBuffer(5_000L)
                    if (inIndex >= 0) {
                        val inBuffer = codec.getInputBuffer(inIndex)
                        if (inBuffer != null) {
                            val readSize = extractor.readSampleData(inBuffer, 0)
                            if (readSize < 0) {
                                codec.queueInputBuffer(
                                    inIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(
                                    inIndex, 0, readSize, extractor.sampleTime, 0
                                )
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIndex = codec.dequeueOutputBuffer(bufferInfo, 5_000L)
                when {
                    outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFormat = codec.outputFormat
                        if (outFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            sampleRate = outFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (outFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            channelCount = outFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        }
                    }

                    outIndex >= 0 -> {
                        val outBuffer = codec.getOutputBuffer(outIndex)
                        if (outBuffer != null && bufferInfo.size > 0 && sampleRate > 0 && channelCount > 0) {
                            outBuffer.position(bufferInfo.offset)
                            outBuffer.limit(bufferInfo.offset + bufferInfo.size)
                            val shortBuf = outBuffer.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                            val count = shortBuf.remaining()
                            if (count > tempPcm.size) tempPcm = ShortArray(count)
                            shortBuf.get(tempPcm, 0, count)

                            // Mix channels down to mono and downsample to 11,025 Hz immediately.
                            val framesInChunk = count / channelCount
                            val ratio = sampleRate.toDouble() / targetRate.toDouble()
                            while (monoCount < maxMonoSamples && srcPos < framesInChunk) {
                                val frameIdx = srcPos.toInt()
                                val base = frameIdx * channelCount
                                var sum = 0
                                for (ch in 0 until channelCount) {
                                    sum += tempPcm[base + ch]
                                }
                                mono11kShorts[monoCount] = (sum / channelCount).toShort()
                                monoCount++
                                srcPos += ratio
                            }
                            srcPos -= framesInChunk
                            if (srcPos < 0.0) srcPos = 0.0
                        }
                        codec.releaseOutputBuffer(outIndex, false)
                        if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                            outputDone = true
                        }
                    }
                }
            }

            // Require at least ~1.5 seconds of usable audio.
            if (monoCount < targetRate * 3 / 2) return@withContext null

            val compactPcm = if (monoCount == mono11kShorts.size) {
                mono11kShorts
            } else {
                mono11kShorts.copyOf(monoCount)
            }

            // Estimate BPM and energy from the mono audio slice.
            val (bpm, energy) = AudioMoodEngine.estimateFromPcm(
                samples = compactPcm,
                sampleRate = targetRate,
                channelCount = 1
            )
            val features = TrackAudioFeatures(
                trackId = trackId,
                bpm = bpm,
                energy = energy,
                analyzedAtMs = System.currentTimeMillis()
            )

            // Build spectrogram -> pick peaks -> create compact peak-pair hashes.
            val monoFloats = FloatArray(compactPcm.size) { idx -> compactPcm[idx] / 32768f }
            val fingerprints = AudioFingerprintEngine.fingerprintMono11k(monoFloats)

            LocalTrackAnalysisResult(
                features = features,
                fingerprints = fingerprints
            )
        } catch (_: Exception) {
            // Skip unreadable or unsupported files without stopping the rest of the library.
            null
        } finally {
            try {
                codec?.stop()
            } catch (_: Exception) {
            }
            try {
                codec?.release()
            } catch (_: Exception) {
            }
            try {
                extractor.release()
            } catch (_: Exception) {
            }
        }
    }
}
