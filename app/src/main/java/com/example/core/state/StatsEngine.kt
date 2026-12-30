package com.example.core.state

import kotlin.math.roundToInt

enum class ListeningEventType {
    PLAY,
    SKIP,
    LISTEN
}

/**
 * One locally recorded listening event (play start, skip, or accumulated listening chunk).
 */
data class ListeningEvent(
    val id: Long = 0L,
    val timestampMs: Long,
    val dateKey: String,
    val hourOfDay: Int,
    val trackId: String,
    val trackTitle: String,
    val artist: String,
    val eventType: ListeningEventType,
    val listenedSeconds: Int = 0,
    val duringFocusSession: Boolean = false
)

/**
 * One locally recorded focus session (completed or ended early with logged focus time).
 */
data class FocusSessionRecord(
    val id: Long = 0L,
    val startedAtMs: Long,
    val endedAtMs: Long,
    val dateKey: String,
    val presetName: String,
    val plannedMinutes: Int,
    val actualSeconds: Int,
    val completed: Boolean
)

/**
 * Per-song aggregated stats computed offline from local events.
 */
data class SongStats(
    val trackId: String,
    val title: String,
    val artist: String,
    val playCount: Int,
    val skipCount: Int,
    val listenedSeconds: Int,
    val focusPlayCount: Int,
    val focusSkipCount: Int,
    val focusListenedSeconds: Int
) {
    val skipRatePercent: Float
        get() = if (playCount <= 0) 0f
        else ((skipCount.toFloat() / playCount.toFloat()) * 100f).coerceIn(0f, 100f)

    val playedInFocusWithoutSkipping: Boolean
        get() = focusPlayCount > 0 && focusSkipCount == 0
}

/**
 * One hour bucket (0..23) for the Listening by Hour chart.
 */
data class HourlyListeningPoint(
    val hour: Int,
    val listenedSeconds: Int,
    val playCount: Int
) {
    val listenedMinutes: Float
        get() = listenedSeconds / 60f

    val label: String
        get() = when (hour) {
            0 -> "12a"
            6 -> "6a"
            12 -> "12p"
            18 -> "6p"
            23 -> "11p"
            else -> "${hour}h"
        }

    val fullRangeLabel: String
        get() {
            val suffix = if (hour < 12) "AM" else "PM"
            val hour12 = when (val h = hour % 12) {
                0 -> 12
                else -> h
            }
            return "$hour12 $suffix"
        }
}

/**
 * One day bucket for the Weekly Focus Minutes chart.
 */
data class WeeklyFocusDay(
    val dateKey: String,
    val dayLabel: String,
    val focusMinutes: Int,
    val sessionCount: Int
)

/**
 * Complete offline snapshot displayed on the My Stats screen and exported to CSV.
 */
data class MyStatsSummary(
    val totalListeningSeconds: Int = 0,
    val totalPlays: Int = 0,
    val totalSkips: Int = 0,
    val skipRatePercent: Float = 0f,
    val completedFocusSessions: Int = 0,
    val totalFocusSessions: Int = 0,
    val weeklyFocusMinutes: Int = 0,
    val peakHour: Int? = null,
    val topSongs: List<SongStats> = emptyList(),
    val focusNoSkipSongs: List<SongStats> = emptyList(),
    val hourlyBreakdown: List<HourlyListeningPoint> = (0..23).map { HourlyListeningPoint(it, 0, 0) },
    val weeklyFocusDays: List<WeeklyFocusDay> = emptyList(),
    val recentFocusSessions: List<FocusSessionRecord> = emptyList()
)

/**
 * Pure Kotlin stats aggregator and RFC-4180 CSV exporter — zero Android dependencies.
 */
object StatsEngine {

    private data class MutableSongAcc(
        val trackId: String,
        var title: String,
        var artist: String,
        var playCount: Int = 0,
        var skipCount: Int = 0,
        var listenedSeconds: Int = 0,
        var focusPlayCount: Int = 0,
        var focusSkipCount: Int = 0,
        var focusListenedSeconds: Int = 0
    )

    fun computeSummary(
        events: List<ListeningEvent>,
        focusSessions: List<FocusSessionRecord>,
        weekDays: List<Pair<String, String>>,
        dailyFocusSecondsFallback: Map<String, Int> = emptyMap(),
        maxTopSongs: Int = 10
    ): MyStatsSummary {
        val songMap = linkedMapOf<String, MutableSongAcc>()
        val hourSeconds = IntArray(24)
        val hourPlays = IntArray(24)

        var totalListeningSeconds = 0
        var totalPlays = 0
        var totalSkips = 0

        for (event in events) {
            val acc = songMap.getOrPut(event.trackId) {
                MutableSongAcc(
                    trackId = event.trackId,
                    title = event.trackTitle,
                    artist = event.artist
                )
            }
            if (event.trackTitle.isNotBlank()) acc.title = event.trackTitle
            if (event.artist.isNotBlank()) acc.artist = event.artist

            val safeHour = event.hourOfDay.coerceIn(0, 23)
            val safeSeconds = event.listenedSeconds.coerceAtLeast(0)

            when (event.eventType) {
                ListeningEventType.PLAY -> {
                    totalPlays++
                    acc.playCount++
                    hourPlays[safeHour]++
                    if (event.duringFocusSession) {
                        acc.focusPlayCount++
                    }
                }

                ListeningEventType.SKIP -> {
                    totalSkips++
                    acc.skipCount++
                    if (event.duringFocusSession) {
                        acc.focusSkipCount++
                    }
                }

                ListeningEventType.LISTEN -> {
                    totalListeningSeconds += safeSeconds
                    acc.listenedSeconds += safeSeconds
                    hourSeconds[safeHour] += safeSeconds
                    if (event.duringFocusSession) {
                        acc.focusListenedSeconds += safeSeconds
                    }
                }
            }
        }

        val allSongs = songMap.values.map {
            SongStats(
                trackId = it.trackId,
                title = it.title,
                artist = it.artist,
                playCount = it.playCount,
                skipCount = it.skipCount,
                listenedSeconds = it.listenedSeconds,
                focusPlayCount = it.focusPlayCount,
                focusSkipCount = it.focusSkipCount,
                focusListenedSeconds = it.focusListenedSeconds
            )
        }

        val topSongs = allSongs
            .filter { it.playCount > 0 || it.listenedSeconds > 0 }
            .sortedWith(
                compareByDescending<SongStats> { it.playCount }
                    .thenByDescending { it.listenedSeconds }
                    .thenBy { it.title.lowercase() }
            )
            .take(maxTopSongs)

        val focusNoSkipSongs = allSongs
            .filter { it.playedInFocusWithoutSkipping }
            .sortedWith(
                compareByDescending<SongStats> { it.focusPlayCount }
                    .thenByDescending { it.focusListenedSeconds }
                    .thenBy { it.title.lowercase() }
            )

        val hourlyBreakdown = (0..23).map { h ->
            HourlyListeningPoint(
                hour = h,
                listenedSeconds = hourSeconds[h],
                playCount = hourPlays[h]
            )
        }

        val peakHour = hourlyBreakdown
            .filter { it.listenedSeconds > 0 || it.playCount > 0 }
            .maxWithOrNull(compareBy<HourlyListeningPoint> { it.listenedSeconds }.thenBy { it.playCount })
            ?.hour

        val sessionsByDate = focusSessions.groupBy { it.dateKey }
        val weeklyDays = weekDays.map { (dateKey, label) ->
            val daySessions = sessionsByDate[dateKey].orEmpty()
            val dbSeconds = daySessions.sumOf { it.actualSeconds.coerceAtLeast(0) }
            val prefSeconds = (dailyFocusSecondsFallback[dateKey] ?: 0).coerceAtLeast(0)
            val bestSeconds = maxOf(dbSeconds, prefSeconds)
            WeeklyFocusDay(
                dateKey = dateKey,
                dayLabel = label,
                focusMinutes = bestSeconds / 60,
                sessionCount = daySessions.size
            )
        }

        val skipRate = if (totalPlays <= 0) 0f
        else ((totalSkips.toFloat() / totalPlays.toFloat()) * 100f).coerceIn(0f, 100f)

        return MyStatsSummary(
            totalListeningSeconds = totalListeningSeconds,
            totalPlays = totalPlays,
            totalSkips = totalSkips,
            skipRatePercent = skipRate,
            completedFocusSessions = focusSessions.count { it.completed },
            totalFocusSessions = focusSessions.size,
            weeklyFocusMinutes = weeklyDays.sumOf { it.focusMinutes },
            peakHour = peakHour,
            topSongs = topSongs,
            focusNoSkipSongs = focusNoSkipSongs,
            hourlyBreakdown = hourlyBreakdown,
            weeklyFocusDays = weeklyDays,
            recentFocusSessions = focusSessions.take(20)
        )
    }

    /**
     * Exports all locally tracked stats into a single clean RFC-4180 CSV spreadsheet.
     */
    fun exportToCsv(
        summary: MyStatsSummary,
        events: List<ListeningEvent>,
        focusSessions: List<FocusSessionRecord>
    ): String {
        val sb = StringBuilder()
        sb.appendLine(
            "section,label,artist_or_detail,plays,skips,skip_rate_pct,duration_seconds,focus_plays,focus_skips,no_skip_in_focus,date,hour"
        )

        // 1. Summary row
        sb.append("SUMMARY,Overall Listening,")
        sb.append(escape("Weekly focus: ${summary.weeklyFocusMinutes} min (${summary.completedFocusSessions} completed sessions)"))
        sb.append(',')
        sb.append(summary.totalPlays)
        sb.append(',')
        sb.append(summary.totalSkips)
        sb.append(',')
        sb.append((summary.skipRatePercent * 10f).roundToInt() / 10f)
        sb.append(',')
        sb.append(summary.totalListeningSeconds)
        sb.append(",0,0,false,,")
        sb.appendLine()

        // 2. Top Songs
        for (song in summary.topSongs) {
            sb.append("TOP_SONG,")
            sb.append(escape(song.title))
            sb.append(',')
            sb.append(escape(song.artist))
            sb.append(',')
            sb.append(song.playCount)
            sb.append(',')
            sb.append(song.skipCount)
            sb.append(',')
            sb.append((song.skipRatePercent * 10f).roundToInt() / 10f)
            sb.append(',')
            sb.append(song.listenedSeconds)
            sb.append(',')
            sb.append(song.focusPlayCount)
            sb.append(',')
            sb.append(song.focusSkipCount)
            sb.append(',')
            sb.append(song.playedInFocusWithoutSkipping)
            sb.append(",,")
            sb.appendLine()
        }

        // 3. Focus Songs Without Skipping
        for (song in summary.focusNoSkipSongs) {
            sb.append("FOCUS_NO_SKIP,")
            sb.append(escape(song.title))
            sb.append(',')
            sb.append(escape(song.artist))
            sb.append(',')
            sb.append(song.playCount)
            sb.append(',')
            sb.append(song.skipCount)
            sb.append(',')
            sb.append((song.skipRatePercent * 10f).roundToInt() / 10f)
            sb.append(',')
            sb.append(song.focusListenedSeconds)
            sb.append(',')
            sb.append(song.focusPlayCount)
            sb.append(",0,true,,")
            sb.appendLine()
        }

        // 4. Listening by Hour
        for (hour in summary.hourlyBreakdown) {
            sb.append("HOURLY,")
            sb.append(escape(hour.fullRangeLabel))
            sb.append(",Hour ")
            sb.append(hour.hour)
            sb.append(',')
            sb.append(hour.playCount)
            sb.append(",0,0,")
            sb.append(hour.listenedSeconds)
            sb.append(",0,0,false,,")
            sb.append(hour.hour)
            sb.appendLine()
        }

        // 5. Weekly Focus Days
        for (day in summary.weeklyFocusDays) {
            sb.append("WEEKLY_FOCUS,")
            sb.append(escape(day.dayLabel))
            sb.append(',')
            sb.append(escape("${day.focusMinutes} min (${day.sessionCount} sessions)"))
            sb.append(",0,0,0,")
            sb.append(day.focusMinutes * 60)
            sb.append(",0,0,false,")
            sb.append(escape(day.dateKey))
            sb.append(',')
            sb.appendLine()
        }

        // 6. Focus Sessions Log
        for (session in focusSessions) {
            sb.append("FOCUS_SESSION,")
            sb.append(escape(session.presetName))
            sb.append(',')
            sb.append(escape(if (session.completed) "Completed" else "Partial"))
            sb.append(",0,0,0,")
            sb.append(session.actualSeconds)
            sb.append(",0,0,false,")
            sb.append(escape(session.dateKey))
            sb.append(',')
            sb.appendLine()
        }

        // 7. Raw Listening Events
        for (event in events) {
            sb.append("EVENT,")
            sb.append(escape(event.trackTitle))
            sb.append(',')
            sb.append(escape("${event.artist} [${event.eventType.name}]"))
            sb.append(',')
            sb.append(if (event.eventType == ListeningEventType.PLAY) 1 else 0)
            sb.append(',')
            sb.append(if (event.eventType == ListeningEventType.SKIP) 1 else 0)
            sb.append(",0,")
            sb.append(event.listenedSeconds)
            sb.append(',')
            sb.append(if (event.duringFocusSession && event.eventType == ListeningEventType.PLAY) 1 else 0)
            sb.append(',')
            sb.append(if (event.duringFocusSession && event.eventType == ListeningEventType.SKIP) 1 else 0)
            sb.append(',')
            sb.append(event.duringFocusSession)
            sb.append(',')
            sb.append(escape(event.dateKey))
            sb.append(',')
            sb.append(event.hourOfDay)
            sb.appendLine()
        }

        return sb.toString()
    }

    private fun escape(raw: String): String =
        RecognitionTestEngine.escapeCsvField(raw)
}
