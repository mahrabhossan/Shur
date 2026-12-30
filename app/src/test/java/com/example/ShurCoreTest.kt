package com.example

import com.example.core.model.CustomThemeJsonEngine
import com.example.core.model.CustomThemeValidationResult
import com.example.core.model.ShurFontRole
import com.example.core.model.ShurPresets
import com.example.core.model.ShurThemeId
import com.example.core.model.Track
import com.example.core.state.AudioFingerprintEngine
import com.example.core.state.AudioMoodEngine
import com.example.core.state.BreakAudioMode
import com.example.core.state.FocusSessionRecord
import com.example.core.state.FocusTimerEngine
import com.example.core.state.FocusTimerEvent
import com.example.core.state.FocusTimerState
import com.example.core.state.LibraryFilter
import com.example.core.state.LibrarySortConfig
import com.example.core.state.LibrarySortOption
import com.example.core.state.ListeningEvent
import com.example.core.state.ListeningEventType
import com.example.core.state.LyricsCandidate
import com.example.core.state.LyricsEngine
import com.example.core.state.MiniPlayerState
import com.example.core.state.NoiseLevel
import com.example.core.state.PlaybackProgressState
import com.example.core.state.PlaybackState
import com.example.core.state.PlayerEngine
import com.example.core.state.PlaylistEngine
import com.example.core.state.RecognitionTestEngine
import com.example.core.state.RecognitionTrial
import com.example.core.state.RepeatMode
import com.example.core.state.SleepTimerEngine
import com.example.core.state.SleepTimerMode
import com.example.core.state.SleepTimerState
import com.example.core.state.StatsEngine
import com.example.core.state.TimeFormatter
import com.example.core.state.TimerPhase
import com.example.core.state.TimerPreset
import com.example.core.state.TrackAudioFeatures
import com.example.data.SavedFocusPreferences
import com.example.online.YouTubeAudioSource
import com.example.ui.screens.OnlineUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ShurCoreTest {

    private val testTracks = listOf(
        Track(
            id = "1",
            title = "Midnight Rain",
            artist = "Kiasmos",
            album = "Blurred",
            year = 2023,
            formatMinimal = "FLAC",
            formatRetro = "FLAC",
            durationSeconds = 258,
            folder = "Ambient",
            contentUri = "content://media/external/audio/media/1"
        ),
        Track(
            id = "2",
            title = "Quiet Concrete",
            artist = "Nils Frahm",
            album = "All Melody",
            year = 2018,
            formatMinimal = "MP3",
            formatRetro = "MP3",
            durationSeconds = 312,
            folder = "Piano",
            contentUri = "content://media/external/audio/media/2"
        ),
        Track(
            id = "3",
            title = "Dawn Horizon",
            artist = "Tycho",
            album = "Awake",
            year = 2014,
            formatMinimal = "M4A",
            formatRetro = "M4A",
            durationSeconds = 204,
            folder = "Ambient",
            contentUri = "content://media/external/audio/media/3"
        )
    )

    @Test
    fun autoThemeResolvesMinimalByDayAndPosterAtNight() {
        val day = ShurPresets.resolveEffectiveTheme(ShurThemeId.AUTO, hourOfDay = 10, customTheme = null)
        val night = ShurPresets.resolveEffectiveTheme(ShurThemeId.AUTO, hourOfDay = 22, customTheme = null)
        val earlyMorning = ShurPresets.resolveEffectiveTheme(ShurThemeId.AUTO, hourOfDay = 5, customTheme = null)

        assertEquals(ShurThemeId.MINIMAL, day.id)
        assertEquals(ShurThemeId.POSTER, night.id)
        assertEquals(ShurThemeId.POSTER, earlyMorning.id)
    }

    @Test
    fun dotLightAndDotDarkPresetsMatchSpec() {
        assertEquals(ShurThemeId.DOT_LIGHT, ShurThemeId.fromStorageKey("dot_light"))
        assertEquals(ShurThemeId.DOT_DARK, ShurThemeId.fromStorageKey("dot_dark"))

        val light = ShurPresets.resolveEffectiveTheme(ShurThemeId.DOT_LIGHT, hourOfDay = 12, customTheme = null)
        val dark = ShurPresets.resolveEffectiveTheme(ShurThemeId.DOT_DARK, hourOfDay = 22, customTheme = null)

        assertFalse(light.flags.isDark)
        assertTrue(light.flags.isDot)
        assertTrue(light.flags.dotMatrixBackground)
        assertEquals(ShurFontRole.DOTO, light.typography.displayFont)
        assertEquals(ShurFontRole.RADIO_CANADA_BIG, light.typography.bodyFont)

        assertTrue(dark.flags.isDark)
        assertTrue(dark.flags.isDot)
        assertTrue(dark.flags.dotMatrixBackground)
        assertEquals(ShurFontRole.DOTO, dark.typography.displayFont)
        assertEquals(ShurFontRole.RADIO_CANADA_BIG, dark.typography.bodyFont)
    }

    @Test
    fun twoLevelStylesAndPresetsMatchExactCatalog() {
        val dot = ShurPresets.presetsForStyle(com.example.core.model.ShurStyleId.DOT_MATRIX)
        val poster = ShurPresets.presetsForStyle(com.example.core.model.ShurStyleId.BOLD_POSTER)
        val retro = ShurPresets.presetsForStyle(com.example.core.model.ShurStyleId.RETRO_VINYL)
        val paper = ShurPresets.presetsForStyle(com.example.core.model.ShurStyleId.WARM_PAPER)

        assertEquals(
            listOf("Dot Matrix", "Warm Paper", "Bold Poster", "Charcoal Ink"),
            dot.map { it.displayName }
        )
        assertEquals(
            listOf("Bold Poster", "Warm Paper", "Retro Vinyl", "Charcoal Ink"),
            poster.map { it.displayName }
        )
        assertEquals(
            listOf("Retro Vinyl", "Espresso Deck", "Kraft Sleeve", "Chrome C-60"),
            retro.map { it.displayName }
        )
        assertEquals(
            listOf("Warm Paper", "Late Library", "Linen Sand", "Charcoal Ink"),
            paper.map { it.displayName }
        )

        // Style controls typography, shapes & card flags; preset controls palette & polarity.
        val dotCharcoal = ShurPresets.resolveStyledTheme(
            com.example.core.model.ShurStyleId.DOT_MATRIX,
            "dot_charcoal_ink"
        )
        assertEquals(ShurFontRole.DOTO, dotCharcoal.typography.displayFont)
        assertTrue(dotCharcoal.flags.isDot)
        assertTrue(dotCharcoal.flags.dotMatrixBackground)
        assertTrue(dotCharcoal.flags.isDark)
        assertEquals(dot.first { it.id == "dot_charcoal_ink" }.palette, dotCharcoal.palette)

        val retroEspresso = ShurPresets.resolveStyledTheme(
            com.example.core.model.ShurStyleId.RETRO_VINYL,
            "retro_espresso_deck"
        )
        assertTrue(retroEspresso.flags.isRetro)
        assertTrue(retroEspresso.flags.vinylArtwork)
        assertTrue(retroEspresso.flags.isDark)
        assertEquals(retro.first { it.id == "retro_espresso_deck" }.palette, retroEspresso.palette)

        val posterLight = ShurPresets.resolveStyledTheme(
            com.example.core.model.ShurStyleId.BOLD_POSTER,
            "poster_warm_paper"
        )
        assertEquals(ShurFontRole.BARLOW_CONDENSED, posterLight.typography.displayFont)
        assertTrue(posterLight.typography.uppercaseHeadlines)
        assertTrue(posterLight.flags.isPoster)
        assertFalse(posterLight.flags.isDark)
        assertFalse(posterLight.flags.activeNavUsesOnSurfaceLabel)

        // Legacy ID migration resolves cleanly.
        assertEquals(
            com.example.core.model.ShurStyleId.DOT_MATRIX to "dot_bold_poster",
            ShurPresets.defaultStyleAndPresetForLegacyId(ShurThemeId.DOT_DARK)
        )
        assertEquals(
            com.example.core.model.ShurStyleId.RETRO_VINYL to "retro_vinyl",
            ShurPresets.defaultStyleAndPresetForLegacyId(ShurThemeId.RETRO)
        )

        // Optional styleId round-trips through CustomThemeJsonEngine.
        val raw = """
            {
              "name": "Velvet Tape",
              "description": "Warm dusk",
              "isDark": true,
              "surface": "#1B140E",
              "surfaceContainer": "#271D15",
              "onSurface": "#F5EBDC",
              "onSurfaceVariant": "#C5B39E",
              "accent": "#C44612",
              "onAccent": "#FFFFFF",
              "outline": "#4A3829",
              "font": "WIX_MADEFOR_DISPLAY",
              "cornerRadiusDp": 16,
              "styleId": "retro_vinyl"
            }
        """.trimIndent()
        val parsed = CustomThemeJsonEngine.validateAndBuild(raw) as CustomThemeValidationResult.Valid
        assertEquals(com.example.core.model.ShurStyleId.RETRO_VINYL, parsed.draft.styleId)
        val reParsed = CustomThemeJsonEngine.validateAndBuild(
            CustomThemeJsonEngine.serializeDraft(parsed.draft)
        ) as CustomThemeValidationResult.Valid
        assertEquals(com.example.core.model.ShurStyleId.RETRO_VINYL, reParsed.draft.styleId)
        val styledCustom = ShurPresets.applyStyleToCustomTheme(
            reParsed.spec,
            com.example.core.model.ShurStyleId.DOT_MATRIX
        )
        assertTrue(styledCustom.flags.isDot)
        assertEquals(ShurFontRole.DOTO, styledCustom.typography.displayFont)
        assertEquals(reParsed.spec.palette, styledCustom.palette)
    }

    @Test
    fun customThemeParserBuildsDarkSlateAndRetroModes() {
        val slate = ShurPresets.parseCustomThemePrompt("Chalkboard slate with warm cream text")
        assertTrue(slate.flags.isDark)

        val walnut = ShurPresets.parseCustomThemePrompt("70s walnut turntable with cream label")
        assertTrue(walnut.flags.isRetro)
        assertTrue(walnut.flags.vinylArtwork)
    }

    @Test
    fun playerEngineControlsPlaybackQueueShuffleAndRepeat() {
        val initial = PlaybackState(library = testTracks, currentTrackId = "1", isPlaying = false)
        val playing = PlayerEngine.togglePlayPause(initial)
        assertTrue(playing.isPlaying)

        val next = PlayerEngine.next(playing)
        assertEquals("2", next.currentTrackId)
        assertEquals(0, next.positionSeconds)

        val prev = PlayerEngine.previous(next)
        assertEquals("1", prev.currentTrackId)

        val shuffled = PlayerEngine.shuffleAndPlay(prev, random = Random(42))
        assertTrue(shuffled.shuffleEnabled)
        assertTrue(shuffled.isPlaying)

        val repeatAll = PlayerEngine.cycleRepeat(shuffled)
        assertEquals(RepeatMode.ALL, repeatAll.repeatMode)
        val repeatOne = PlayerEngine.cycleRepeat(repeatAll)
        assertEquals(RepeatMode.ONE, repeatOne.repeatMode)
        val repeatOff = PlayerEngine.cycleRepeat(repeatOne)
        assertEquals(RepeatMode.OFF, repeatOff.repeatMode)

        val added = PlayerEngine.addToCalmQueue(repeatOff, "2")
        assertTrue(added.isInCalmQueue("2"))
        val removed = PlayerEngine.toggleCalmQueue(added, "2")
        assertFalse(removed.isInCalmQueue("2"))
    }

    @Test
    fun playerEngineHandlesEmptyLibrarySafely() {
        val empty = PlaybackState(library = emptyList())
        assertNull(empty.currentTrack)
        assertFalse(PlayerEngine.togglePlayPause(empty).isPlaying)
        assertNull(PlayerEngine.next(empty).currentTrackId)
        assertNull(PlayerEngine.previous(empty).currentTrackId)
        assertNull(PlayerEngine.shuffleAndPlay(empty).currentTrackId)
        assertEquals(0f, empty.progressFraction)
    }

    @Test
    fun focusTimerEngineTicksTransitionsAndLogsDailySeconds() {
        val start = FocusTimerState(
            selectedPreset = TimerPreset.FOCUS_25_5,
            remainingSeconds = 2,
            isRunning = true,
            breakAudioMode = BreakAudioMode.FADE
        )
        val tick1 = FocusTimerEngine.tickOneSecondWithEvent(start, dateKey = "2026-12-29")
        assertEquals(1, tick1.state.remainingSeconds)
        assertEquals(1, tick1.state.todayFocusSeconds)

        val tick2 = FocusTimerEngine.tickOneSecondWithEvent(tick1.state, dateKey = "2026-12-29")
        assertEquals(FocusTimerEvent.ENTERED_BREAK, tick2.event)
        assertEquals(TimerPhase.BREAK, tick2.state.phase)
        assertEquals(5 * 60, tick2.state.remainingSeconds)
        assertEquals(2, tick2.state.todayFocusSeconds)
        assertTrue(tick2.shouldPersistFocusSeconds)

        val custom = FocusTimerEngine.updateCustomFocusMinutes(
            FocusTimerEngine.updateCustomBreakMinutes(tick2.state, 8),
            40
        )
        val resetCustom = FocusTimerEngine.selectPreset(custom, TimerPreset.CUSTOM)
        assertEquals(40 * 60, resetCustom.remainingSeconds)
        assertEquals(8, resetCustom.activeBreakMinutes)

        val encoded = FocusTimerEngine.encodeDailyHistory(mapOf("2026-12-29" to 1500, "2026-12-28" to 900))
        val decoded = FocusTimerEngine.decodeDailyHistory(encoded)
        assertEquals(1500, decoded["2026-12-29"])
        assertEquals(900, decoded["2026-12-28"])
    }

    @Test
    fun focusPlaylistResolutionSupportsCalmQueueAllAlbumAndFolder() {
        val calm = FocusTimerEngine.resolvePlaylistTracks(
            library = testTracks,
            calmQueueIds = listOf("2", "3"),
            playlistKey = FocusTimerState.PLAYLIST_KEY_CALM_QUEUE
        )
        assertEquals(listOf("2", "3"), calm.map { it.id })

        val folder = FocusTimerEngine.resolvePlaylistTracks(
            library = testTracks,
            calmQueueIds = emptyList(),
            playlistKey = "${FocusTimerState.PLAYLIST_PREFIX_FOLDER}Ambient"
        )
        assertEquals(listOf("1", "3"), folder.map { it.id })

        val album = FocusTimerEngine.resolvePlaylistTracks(
            library = testTracks,
            calmQueueIds = emptyList(),
            playlistKey = "${FocusTimerState.PLAYLIST_PREFIX_ALBUM}All Melody"
        )
        assertEquals(listOf("2"), album.map { it.id })
    }

    @Test
    fun libraryFilterAndDurationFormatting() {
        val matches = LibraryFilter.filterTracks(testTracks, "kiasmos")
        assertEquals(1, matches.size)
        assertEquals("Midnight Rain", matches.first().title)

        val albums = LibraryFilter.groupAlbums(testTracks, "")
        assertEquals(3, albums.size)

        val folders = LibraryFilter.groupFolders(testTracks, "")
        assertEquals(2, folders.size)

        assertEquals("4:18", TimeFormatter.formatDuration(258, zeroPadMinutes = false))
        assertEquals("04:18", TimeFormatter.formatDuration(258, zeroPadMinutes = true))
    }

    @Test
    fun audioMoodEngineEstimatesEnergyBuildsSimilarAndCalmQueues() {
        val sampleRate = 16000
        val seconds = 6
        val quiet = ShortArray(sampleRate * seconds) { i ->
            (kotlin.math.sin(2.0 * Math.PI * 220.0 * i / sampleRate) * 1200.0).toInt().toShort()
        }
        val loudPulse = ShortArray(sampleRate * seconds) { i ->
            val phaseInBeat = (i % (sampleRate / 2)).toFloat() / (sampleRate / 2)
            val env = if (phaseInBeat < 0.2f) 1.0 else 0.1
            (kotlin.math.sin(2.0 * Math.PI * 180.0 * i / sampleRate) * 24000.0 * env).toInt().toShort()
        }

        val (quietBpm, quietEnergy) = AudioMoodEngine.estimateFromPcm(quiet, sampleRate, 1)
        val (pulseBpm, pulseEnergy) = AudioMoodEngine.estimateFromPcm(loudPulse, sampleRate, 1)

        assertTrue(quietBpm in 60..190)
        assertTrue(pulseBpm in 60..190)
        assertTrue(pulseEnergy > quietEnergy)

        val features = mapOf(
            "1" to TrackAudioFeatures("1", bpm = 86, energy = 0.25f),
            "2" to TrackAudioFeatures("2", bpm = 90, energy = 0.30f),
            "3" to TrackAudioFeatures("3", bpm = 138, energy = 0.85f)
        )

        val similar = AudioMoodEngine.buildSimilarQueue(testTracks[0], testTracks, features)
        assertEquals(listOf("1", "2", "3"), similar.map { it.id })

        val calm = AudioMoodEngine.buildCalmQueue(testTracks, features)
        assertEquals(listOf("1", "2", "3"), calm.map { it.id })
    }

    @Test
    fun fingerprintMatchingFindsTimeShiftedSongAndRejectsNoise() {
        val sampleRate = AudioFingerprintEngine.TARGET_SAMPLE_RATE
        val durationSec = 10
        val totalSamples = sampleRate * durationSec

        // Build two distinct multi-chord melodies with clear notes changing every 0.35s.
        fun synthesizeMelody(seedNotes: DoubleArray): ShortArray {
            val out = ShortArray(totalSamples)
            val noteLen = (sampleRate * 0.35).toInt()
            for (i in 0 until totalSamples) {
                val step = (i / noteLen) % seedNotes.size
                val baseFreq = seedNotes[step]
                val harmonic1 = seedNotes[(step + 2) % seedNotes.size] * 1.5
                val harmonic2 = baseFreq * 2.0
                val tInNote = (i % noteLen).toFloat() / noteLen
                val env = (1f - tInNote * 0.55f)
                val wave =
                    kotlin.math.sin(2.0 * Math.PI * baseFreq * i / sampleRate) * 0.5 +
                        kotlin.math.sin(2.0 * Math.PI * harmonic1 * i / sampleRate) * 0.3 +
                        kotlin.math.sin(2.0 * Math.PI * harmonic2 * i / sampleRate) * 0.2
                out[i] = (wave * 18000.0 * env).toInt().coerceIn(-32767, 32767).toShort()
            }
            return out
        }

        val songA = synthesizeMelody(doubleArrayOf(392.0, 493.88, 587.33, 659.25, 440.0, 523.25, 783.99, 698.46))
        val songB = synthesizeMelody(doubleArrayOf(329.63, 415.30, 554.37, 622.25, 739.99, 466.16, 830.61, 932.33))

        val hashesA = AudioFingerprintEngine.fingerprintPcm(songA, sampleRate, 1)
        val hashesB = AudioFingerprintEngine.fingerprintPcm(songB, sampleRate, 1)

        assertTrue("Expected hashes for Song A", hashesA.size > 20)
        assertTrue("Expected hashes for Song B", hashesB.size > 20)

        val database = buildList {
            hashesA.forEach { add("songA" to it) }
            hashesB.forEach { add("songB" to it) }
        }

        // Take a 4-second clip starting at 3 seconds into Song A and add mild room noise.
        val clipStart = 3 * sampleRate
        val clipLen = 4 * sampleRate
        val rng = Random(7)
        val noisyClip = ShortArray(clipLen) { idx ->
            val noise = rng.nextInt(-1800, 1800)
            (songA[clipStart + idx].toInt() + noise).coerceIn(-32767, 32767).toShort()
        }

        val queryHashes = AudioFingerprintEngine.fingerprintPcm(noisyClip, sampleRate, 1)
        val match = AudioFingerprintEngine.matchByTimeOffset(queryHashes, database)

        assertEquals("songA", match?.trackId)
        assertTrue((match?.alignedHits ?: 0) >= AudioFingerprintEngine.DEFAULT_MIN_ALIGNED_HITS)
        assertTrue((match?.offsetFrames ?: 0) > 0)

        // Random white noise must return null ("Not found").
        val noiseClip = ShortArray(clipLen) { rng.nextInt(-12000, 12000).toShort() }
        val noiseHashes = AudioFingerprintEngine.fingerprintPcm(noiseClip, sampleRate, 1)
        val noiseMatch = AudioFingerprintEngine.matchByTimeOffset(noiseHashes, database)
        assertNull(noiseMatch)
    }

    @Test
    fun recognitionTestSummaryAndCsvExportWork() {
        val trials = listOf(
            RecognitionTrial(
                id = 1,
                timestampMs = 1_700_000_000_000L,
                correctTrackId = "1",
                correctSongTitle = "Rain, \"Soft\" Mix",
                predictedTrackId = "1",
                predictedSongTitle = "Rain, \"Soft\" Mix",
                noiseLevel = NoiseLevel.QUIET,
                clipLengthSeconds = 5,
                matchTimeMs = 40L,
                alignedHits = 24,
                confidence = 0.85f
            ),
            RecognitionTrial(
                id = 2,
                timestampMs = 1_700_000_005_000L,
                correctTrackId = "2",
                correctSongTitle = "Quiet Concrete",
                predictedTrackId = null,
                predictedSongTitle = "Not found",
                noiseLevel = NoiseLevel.LOUD,
                clipLengthSeconds = 3,
                matchTimeMs = 60L,
                alignedHits = 2,
                confidence = 0.0f
            ),
            RecognitionTrial(
                id = 3,
                timestampMs = 1_700_000_010_000L,
                correctTrackId = "3",
                correctSongTitle = "Dawn Horizon",
                predictedTrackId = "1",
                predictedSongTitle = "Rain, \"Soft\" Mix",
                noiseLevel = NoiseLevel.QUIET,
                clipLengthSeconds = 8,
                matchTimeMs = 50L,
                alignedHits = 9,
                confidence = 0.32f
            )
        )

        val summary = RecognitionTestEngine.computeSummary(trials)
        assertEquals(3, summary.totalTrials)
        assertEquals(1, summary.correctTrials)
        assertEquals(1, summary.wrongTrials)
        assertEquals(1, summary.notFoundTrials)
        assertEquals(50L, summary.avgMatchTimeMs)
        assertEquals(33.33f, summary.accuracyPercent, 0.1f)
        assertEquals(1 to 2, summary.accuracyByNoise[NoiseLevel.QUIET])
        assertEquals(0 to 1, summary.accuracyByNoise[NoiseLevel.LOUD])

        val csv = RecognitionTestEngine.exportToCsv(trials)
        val lines = csv.trim().lines()
        assertEquals(4, lines.size)
        assertTrue(lines[0].startsWith("trial_id,timestamp_ms,correct_song,predicted_song"))
        assertTrue(lines[1].contains("\"Rain, \"\"Soft\"\" Mix\""))
        assertTrue(lines[2].contains(",NOT_FOUND,Loud,3,60,2,0"))
        assertTrue(lines[3].contains(",WRONG,Quiet,8,50,9,32"))
    }

    @Test
    fun customThemeJsonValidatesContrastFontRadiusAndRoundTrips() {
        val validJson = """
            {
              "name": "Nordic Slate",
              "description": "Cool dark studio palette",
              "isDark": true,
              "surface": "#161B22",
              "surfaceContainer": "#21262D",
              "onSurface": "#F0F6FC",
              "onSurfaceVariant": "#B1BAC4",
              "accent": "#58A6FF",
              "onAccent": "#0D1117",
              "outline": "#30363D",
              "font": "BARLOW_CONDENSED",
              "cornerRadiusDp": 14
            }
        """.trimIndent()

        val validResult = CustomThemeJsonEngine.validateAndBuild(validJson)
        assertTrue(validResult is CustomThemeValidationResult.Valid)
        val valid = validResult as CustomThemeValidationResult.Valid
        assertEquals(ShurFontRole.BARLOW_CONDENSED, valid.draft.fontRole)
        assertEquals(14, valid.draft.cornerRadiusDp)
        assertTrue(valid.contrast.passesAll)

        // Round-trip serialization used for offline DataStore saving.
        val serialized = CustomThemeJsonEngine.serializeDraft(valid.draft)
        val reloaded = CustomThemeJsonEngine.validateAndBuild(serialized)
        assertTrue(reloaded is CustomThemeValidationResult.Valid)
        assertEquals(valid.draft, (reloaded as CustomThemeValidationResult.Valid).draft)

        // Reject low text contrast.
        val lowContrast = validJson.replace("#F0F6FC", "#3A3F45")
        val lowResult = CustomThemeJsonEngine.validateAndBuild(lowContrast)
        assertTrue(lowResult is CustomThemeValidationResult.Invalid)
        assertTrue((lowResult as CustomThemeValidationResult.Invalid).reason.contains("contrast", ignoreCase = true))

        // Reject unsupported font.
        val badFont = validJson.replace("BARLOW_CONDENSED", "COMIC_SANS")
        assertTrue(CustomThemeJsonEngine.validateAndBuild(badFont) is CustomThemeValidationResult.Invalid)

        // Reject out-of-range corner radius.
        val badRadius = validJson.replace("14", "48")
        assertTrue(CustomThemeJsonEngine.validateAndBuild(badRadius) is CustomThemeValidationResult.Invalid)

        // Reject invalid hex code.
        val badHex = validJson.replace("#58A6FF", "blue")
        assertTrue(CustomThemeJsonEngine.validateAndBuild(badHex) is CustomThemeValidationResult.Invalid)

        // Reject markdown-wrapped non-raw JSON.
        val fenced = "```json\n$validJson\n```"
        assertTrue(CustomThemeJsonEngine.validateAndBuild(fenced) is CustomThemeValidationResult.Invalid)
    }

    @Test
    fun myStatsAggregationFocusNoSkipAndCsvExportWork() {
        val events = listOf(
            // Song 1: played twice in focus without skipping, 240s listened at 21:00
            ListeningEvent(
                id = 1,
                timestampMs = 1_700_000_000_000L,
                dateKey = "2026-12-29",
                hourOfDay = 21,
                trackId = "1",
                trackTitle = "Midnight, \"Rain\" Mix",
                artist = "Kiasmos",
                eventType = ListeningEventType.PLAY,
                duringFocusSession = true
            ),
            ListeningEvent(
                id = 2,
                timestampMs = 1_700_000_120_000L,
                dateKey = "2026-12-29",
                hourOfDay = 21,
                trackId = "1",
                trackTitle = "Midnight, \"Rain\" Mix",
                artist = "Kiasmos",
                eventType = ListeningEventType.LISTEN,
                listenedSeconds = 240,
                duringFocusSession = true
            ),
            ListeningEvent(
                id = 3,
                timestampMs = 1_700_000_300_000L,
                dateKey = "2026-12-29",
                hourOfDay = 21,
                trackId = "1",
                trackTitle = "Midnight, \"Rain\" Mix",
                artist = "Kiasmos",
                eventType = ListeningEventType.PLAY,
                duringFocusSession = true
            ),
            // Song 2: played once in focus and skipped in focus -> excluded from focusNoSkipSongs
            ListeningEvent(
                id = 4,
                timestampMs = 1_700_000_400_000L,
                dateKey = "2026-12-29",
                hourOfDay = 10,
                trackId = "2",
                trackTitle = "Quiet Concrete",
                artist = "Nils Frahm",
                eventType = ListeningEventType.PLAY,
                duringFocusSession = true
            ),
            ListeningEvent(
                id = 5,
                timestampMs = 1_700_000_420_000L,
                dateKey = "2026-12-29",
                hourOfDay = 10,
                trackId = "2",
                trackTitle = "Quiet Concrete",
                artist = "Nils Frahm",
                eventType = ListeningEventType.SKIP,
                duringFocusSession = true
            ),
            // Song 3: played outside focus only -> not in focusNoSkipSongs
            ListeningEvent(
                id = 6,
                timestampMs = 1_700_000_500_000L,
                dateKey = "2026-12-29",
                hourOfDay = 14,
                trackId = "3",
                trackTitle = "Dawn Horizon",
                artist = "Tycho",
                eventType = ListeningEventType.PLAY,
                duringFocusSession = false
            )
        )

        val focusSessions = listOf(
            FocusSessionRecord(
                id = 1,
                startedAtMs = 1_700_000_000_000L,
                endedAtMs = 1_700_001_500_000L,
                dateKey = "2026-12-29",
                presetName = "FOCUS_25_5",
                plannedMinutes = 25,
                actualSeconds = 1500,
                completed = true
            ),
            FocusSessionRecord(
                id = 2,
                startedAtMs = 1_699_913_600_000L,
                endedAtMs = 1_699_914_200_000L,
                dateKey = "2026-12-28",
                presetName = "CUSTOM",
                plannedMinutes = 30,
                actualSeconds = 600,
                completed = false
            )
        )

        val weekDays = listOf(
            "2026-12-28" to "Mo",
            "2026-12-29" to "Tu"
        )

        val summary = StatsEngine.computeSummary(
            events = events,
            focusSessions = focusSessions,
            weekDays = weekDays,
            dailyFocusSecondsFallback = mapOf("2026-12-28" to 900)
        )

        assertEquals(4, summary.totalPlays)
        assertEquals(1, summary.totalSkips)
        assertEquals(25.0f, summary.skipRatePercent, 0.01f)
        assertEquals(240, summary.totalListeningSeconds)
        assertEquals(21, summary.peakHour)
        assertEquals(1, summary.completedFocusSessions)
        assertEquals(2, summary.totalFocusSessions)
        // 2026-12-28 uses max(600, 900)/60 = 15m; 2026-12-29 uses 1500/60 = 25m -> total 40m
        assertEquals(40, summary.weeklyFocusMinutes)
        assertEquals(listOf("1", "3", "2"), summary.topSongs.map { it.trackId })
        assertEquals(listOf("1"), summary.focusNoSkipSongs.map { it.trackId })

        val csv = StatsEngine.exportToCsv(summary, events, focusSessions)
        assertTrue(csv.startsWith("section,label,artist_or_detail,plays,skips,skip_rate_pct"))
        assertTrue(csv.contains("\"Midnight, \"\"Rain\"\" Mix\""))
        assertTrue(csv.contains("FOCUS_NO_SKIP,"))
        assertTrue(csv.contains("WEEKLY_FOCUS,"))
        assertTrue(csv.contains("FOCUS_SESSION,"))
    }

    @Test
    fun playbackStateRebuildsCurrentTrackFromRecoveredTracksAndOnlineAutoplayDefaultsOn() {
        val onlineTrack = Track(
            id = "yt:dQw4w9WgXcQ",
            title = "Recovered Stream",
            artist = "YouTube Artist",
            album = "YouTube",
            year = 2026,
            formatMinimal = "YouTube",
            formatRetro = "YouTube",
            durationSeconds = 215,
            folder = "YouTube",
            contentUri = "https://example.com/audio.webm"
        )
        val restored = PlaybackState(
            library = emptyList(),
            currentTrackId = onlineTrack.id,
            isPlaying = true,
            recoveredTracksById = mapOf(onlineTrack.id to onlineTrack),
            calmQueueIds = listOf(onlineTrack.id)
        )
        assertEquals(onlineTrack, restored.currentTrack)
        assertEquals(listOf(onlineTrack), restored.calmQueueTracks)

        assertTrue(OnlineUiState().autoplayEnabled)
        assertTrue(SavedFocusPreferences().onlineAutoplay)
    }

    @Test
    fun playbackSpeedAndSleepTimerFadeAndTimeLeftWork() {
        assertEquals(0.5f, SleepTimerEngine.clampSpeed(0.1f), 0.001f)
        assertEquals(2.0f, SleepTimerEngine.clampSpeed(3.4f), 0.001f)
        assertEquals(1.15f, SleepTimerEngine.clampSpeed(1.154f), 0.001f)
        assertEquals("1.0x", SleepTimerEngine.formatSpeed(1.0f))
        assertEquals("1.25x", SleepTimerEngine.formatSpeed(1.25f))
        assertEquals("0.5x", SleepTimerEngine.formatSpeed(0.5f))
        assertEquals("2.0x", SleepTimerEngine.formatSpeed(2.0f))

        // Duration fade: stays at 1.0 until within fade window, smoothly tapers to 0.0
        assertEquals(1.0f, SleepTimerEngine.computeFadeVolume(20_000L, 900_000L), 0.001f)
        val halfFade = SleepTimerEngine.computeFadeVolume(5_000L, 900_000L, maxFadeMs = 10_000L)
        assertEquals(0.25f, halfFade, 0.001f)
        assertEquals(0.0f, SleepTimerEngine.computeFadeVolume(0L, 900_000L), 0.001f)

        // End-of-song remaining ms accounts for 2.0x playback speed
        val remainingAt2x = SleepTimerEngine.computeEndOfSongRemainingMs(
            positionMs = 60_000L,
            durationMs = 120_000L,
            speed = 2.0f
        )
        assertEquals(30_000L, remainingAt2x)

        // Formatting covers hours, minutes/seconds, and unknown end-of-song duration
        val longSleep = SleepTimerState(
            mode = SleepTimerMode.DURATION,
            totalSeconds = 3905,
            remainingSeconds = 3905
        )
        assertEquals("1:05:05", longSleep.formatRemaining())

        val endOfSongUnknown = SleepTimerState(mode = SleepTimerMode.END_OF_SONG, remainingSeconds = 0)
        assertEquals("End of song", endOfSongUnknown.formatRemaining())
    }

    @Test
    fun libraryCatalogAndIsolatedProgressModelsBehaveConsistently() {
        val fullCatalog = LibraryFilter.buildCatalog(testTracks, "")
        assertEquals(3, fullCatalog.tracks.size)
        assertEquals(3, fullCatalog.albums.size)
        assertEquals(2, fullCatalog.folders.size)

        val ambientCatalog = LibraryFilter.buildCatalog(testTracks, "ambient")
        assertEquals(listOf("3", "1"), ambientCatalog.tracks.map { it.id })
        assertEquals(2, ambientCatalog.albums.size)
        assertEquals(listOf("Ambient"), ambientCatalog.folders.map { it.name })

        val progressWithFallback = PlaybackProgressState(positionSeconds = 100, durationSeconds = 0)
        assertEquals(0.5f, progressWithFallback.progressFraction(fallbackDurationSeconds = 200), 0.001f)

        val progressClamped = PlaybackProgressState(positionSeconds = 300, durationSeconds = 200)
        assertEquals(1.0f, progressClamped.progressFraction(fallbackDurationSeconds = 0), 0.001f)

        val mini = MiniPlayerState(currentTrack = testTracks.first(), isPlaying = true, isBuffering = false)
        assertTrue(mini.isPlaying)
        assertFalse(mini.isBuffering)
        assertEquals("1", mini.currentTrack?.id)
    }

    @Test
    fun youtubeStreamExpiryHttpCodeAndSuggestionsStateWork() {
        val nowMs = 1_700_000_000_000L
        val validExpireSec = (nowMs / 1000L) + 300L
        val soonExpireSec = (nowMs / 1000L) + 30L // inside 60s safety buffer
        val pastExpireSec = (nowMs / 1000L) - 10L

        val validUrl = "https://example.com/videoplayback?itag=140&expire=$validExpireSec&sig=abc"
        val soonUrl = "https://example.com/videoplayback?itag=140&expire=$soonExpireSec&sig=abc"
        val pastUrl = "https://example.com/videoplayback?itag=140&expire=$pastExpireSec&sig=abc"

        assertFalse(YouTubeAudioSource.isStreamUrlExpired(validUrl, nowMs))
        assertTrue(YouTubeAudioSource.isStreamUrlExpired(soonUrl, nowMs))
        assertTrue(YouTubeAudioSource.isStreamUrlExpired(pastUrl, nowMs))

        val computed = YouTubeAudioSource.computeExpiryMs(validUrl, nowMs)
        assertEquals((validExpireSec * 1000L) - 60_000L, computed)

        val http403 = YouTubeAudioSource.HttpStatusException(403, "Forbidden")
        val wrapped = RuntimeException("Stream failed", http403)
        assertEquals(403, YouTubeAudioSource.extractHttpStatusCode(wrapped))
        assertEquals(403, YouTubeAudioSource.extractHttpStatusCode(IllegalStateException("HTTP 403 Forbidden")))

        assertEquals(2, YouTubeAudioSource.MAX_STREAM_RETRIES)
        assertEquals(2, YouTubeAudioSource.MIN_SUGGESTION_CHARS)

        val botBlock = org.schabi.newpipe.extractor.exceptions.SignInConfirmNotBotException("Sign in to confirm")
        assertFalse(YouTubeAudioSource.isRetryableError(botBlock))
        assertTrue(YouTubeAudioSource.isRetryableError(java.io.IOException("transient")))
        val botMessage = YouTubeAudioSource.friendlyErrorMessage(botBlock)
        assertTrue(botMessage.contains("blocked anonymous playback", ignoreCase = true))

        val online = OnlineUiState()
        assertTrue(online.suggestions.isEmpty())
        assertFalse(online.isLoadingSuggestions)
    }

    @Test
    fun librarySortSupportsAllSixOptionsAscendingAndDescending() {
        val sortable = listOf(
            testTracks[0].copy(dateAddedSeconds = 300L), // Midnight Rain | Kiasmos | Blurred | 258s
            testTracks[1].copy(dateAddedSeconds = 100L), // Quiet Concrete | Nils Frahm | All Melody | 312s
            testTracks[2].copy(dateAddedSeconds = 200L)  // Dawn Horizon | Tycho | Awake | 204s
        )
        val playCounts = mapOf("1" to 2, "2" to 10, "3" to 5)

        assertEquals(
            listOf("3", "1", "2"),
            LibraryFilter.sortTracks(sortable, LibrarySortConfig(LibrarySortOption.TITLE, true)).map { it.id }
        )
        assertEquals(
            listOf("2", "1", "3"),
            LibraryFilter.sortTracks(sortable, LibrarySortConfig(LibrarySortOption.TITLE, false)).map { it.id }
        )

        assertEquals(
            listOf("1", "2", "3"),
            LibraryFilter.sortTracks(sortable, LibrarySortConfig(LibrarySortOption.ARTIST, true)).map { it.id }
        )
        assertEquals(
            listOf("3", "2", "1"),
            LibraryFilter.sortTracks(sortable, LibrarySortConfig(LibrarySortOption.ARTIST, false)).map { it.id }
        )

        assertEquals(
            listOf("2", "3", "1"),
            LibraryFilter.sortTracks(sortable, LibrarySortConfig(LibrarySortOption.ALBUM, true)).map { it.id }
        )
        assertEquals(
            listOf("1", "3", "2"),
            LibraryFilter.sortTracks(sortable, LibrarySortConfig(LibrarySortOption.ALBUM, false)).map { it.id }
        )

        assertEquals(
            listOf("2", "3", "1"),
            LibraryFilter.sortTracks(sortable, LibrarySortConfig(LibrarySortOption.DATE_ADDED, true)).map { it.id }
        )
        assertEquals(
            listOf("1", "3", "2"),
            LibraryFilter.sortTracks(sortable, LibrarySortConfig(LibrarySortOption.DATE_ADDED, false)).map { it.id }
        )

        assertEquals(
            listOf("3", "1", "2"),
            LibraryFilter.sortTracks(sortable, LibrarySortConfig(LibrarySortOption.DURATION, true)).map { it.id }
        )
        assertEquals(
            listOf("2", "1", "3"),
            LibraryFilter.sortTracks(sortable, LibrarySortConfig(LibrarySortOption.DURATION, false)).map { it.id }
        )

        assertEquals(
            listOf("1", "3", "2"),
            LibraryFilter.sortTracks(sortable, LibrarySortConfig(LibrarySortOption.MOST_PLAYED, true), playCounts).map { it.id }
        )
        assertEquals(
            listOf("2", "3", "1"),
            LibraryFilter.sortTracks(sortable, LibrarySortConfig(LibrarySortOption.MOST_PLAYED, false), playCounts).map { it.id }
        )
        assertEquals(LibrarySortOption.MOST_PLAYED, LibrarySortOption.fromStorageKey("MOST_PLAYED"))
        assertEquals(LibrarySortOption.TITLE, LibrarySortOption.fromStorageKey("UNKNOWN"))
    }

    @Test
    fun playlistEngineValidatesNamesReordersAndBuildsQueues() {
        assertEquals("Study Mix", PlaylistEngine.normalizeName("  Study Mix  "))
        assertTrue(PlaylistEngine.isValidName("Chill"))
        assertFalse(PlaylistEngine.isValidName("   "))
        assertFalse(PlaylistEngine.isValidName("a".repeat(PlaylistEngine.MAX_NAME_LENGTH + 1)))

        val movedDown = PlaylistEngine.moveItem(listOf("a", "b", "c"), 0, 2)
        assertEquals(listOf("b", "c", "a"), movedDown)
        val movedUp = PlaylistEngine.moveItem(movedDown, 2, 0)
        assertEquals(listOf("a", "b", "c"), movedUp)
        val unchanged = PlaylistEngine.moveItem(listOf("a", "b"), 0, 5)
        assertEquals(listOf("a", "b"), unchanged)

        val ytTrack = Track(
            id = "yt:abc12345678",
            title = "Online Study",
            artist = "YT Channel",
            album = "YouTube",
            year = 2026,
            formatMinimal = "YouTube",
            formatRetro = "YouTube",
            durationSeconds = 180,
            folder = "YouTube",
            contentUri = "https://www.youtube.com/watch?v=abc12345678"
        )
        val mixed = listOf(testTracks[0], ytTrack, testTracks[1])

        val fromSecond = PlaylistEngine.buildQueue(mixed, startIndex = 1, shuffle = false)
        assertEquals(listOf(ytTrack.id, testTracks[1].id, testTracks[0].id), fromSecond.map { it.id })

        val shuffled = PlaylistEngine.buildQueue(mixed, startIndex = 0, shuffle = true, seed = 99)
        assertEquals(3, shuffled.size)
        assertEquals(mixed.map { it.id }.toSet(), shuffled.map { it.id }.toSet())
    }

    @Test
    fun lyricsEngineCleansYouTubeTitlesAndHandlesBangla() {
        val cleaned1 = LyricsEngine.cleanYouTubeTitle(
            rawTitle = "Arijit Singh - Tum Hi Ho | Lofi Remix | Official Video | T-Series",
            rawArtist = "T-Series"
        )
        assertEquals("Tum Hi Ho", cleaned1.title)
        assertEquals("Arijit Singh", cleaned1.artist)
        assertFalse(cleaned1.searchQuery.contains("|"))
        assertFalse(cleaned1.searchQuery.contains("Lofi", ignoreCase = true))
        assertFalse(cleaned1.searchQuery.contains("Remix", ignoreCase = true))
        assertFalse(cleaned1.searchQuery.contains("T-Series", ignoreCase = true))

        val cleanedBangla = LyricsEngine.cleanYouTubeTitle(
            rawTitle = "মায়া | Maya (Slowed + Reverb) | Lofi Remix | Bangla Music Studio",
            rawArtist = "Bangla Music Studio"
        )
        assertTrue(LyricsEngine.containsBangla(cleanedBangla.title))
        assertFalse(cleanedBangla.searchQuery.contains("|"))
        assertFalse(cleanedBangla.searchQuery.contains("Remix", ignoreCase = true))
        assertFalse(cleanedBangla.searchQuery.contains("Bangla Music Studio", ignoreCase = true))

        val topicCleaned = LyricsEngine.cleanYouTubeTitle(
            rawTitle = "Blinding Lights (Official Audio)",
            rawArtist = "The Weeknd - Topic"
        )
        assertEquals("Blinding Lights", topicCleaned.title)
        assertEquals("The Weeknd", topicCleaned.artist)
    }

    @Test
    fun lyricsEngineParsesLrcWithBanglaOffsetsAndPicksBestCandidate() {
        val lrc = """
            [ti:Test Song]
            [ar:Test Artist]
            [offset:+500]
            [00:10.00]First line
            [00:15.25][01:02.500]তোমায় হৃদ মাঝারে রাখিবো
            [00:20.5]Closing line
        """.trimIndent()

        assertEquals(500L, LyricsEngine.parseLrcOffsetMs(lrc))
        val lines = LyricsEngine.parseLrc(lrc)
        assertEquals(4, lines.size)
        assertEquals(10_000L, lines[0].timestampMs)
        assertEquals("First line", lines[0].text)
        assertEquals(15_250L, lines[1].timestampMs)
        assertTrue(LyricsEngine.containsBangla(lines[1].text))
        assertEquals(20_500L, lines[2].timestampMs)
        assertEquals(62_500L, lines[3].timestampMs)

        // Before first line
        assertEquals(-1, LyricsEngine.findActiveLineIndex(lines, positionMs = 9_000L, offsetMs = 0L))
        // +0.5s shifts lyrics earlier -> 9.6s activates line at 10.0s
        assertEquals(0, LyricsEngine.findActiveLineIndex(lines, positionMs = 9_600L, offsetMs = 500L))
        // -0.5s delays lyrics -> 10.2s still before line at 10.0s
        assertEquals(-1, LyricsEngine.findActiveLineIndex(lines, positionMs = 10_200L, offsetMs = -500L))

        assertEquals("0.0s", LyricsEngine.formatOffset(0L))
        assertEquals("+0.5s", LyricsEngine.formatOffset(500L))
        assertEquals("-1.0s", LyricsEngine.formatOffset(-1000L))

        val plainOnly = LyricsCandidate(1L, "Song", "Artist", "Album", 200, false, null, "Plain text")
        val syncedMatch = LyricsCandidate(2L, "Song", "Artist", "Album", 202, false, "[00:01.00]Hi", "Plain text")
        val syncedFarDur = LyricsCandidate(3L, "Song", "Artist", "Album", 260, false, "[00:01.00]Hi", null)
        assertEquals(2L, LyricsEngine.pickBestCandidate(listOf(plainOnly, syncedFarDur, syncedMatch), 200)?.lrclibId)
    }
}
