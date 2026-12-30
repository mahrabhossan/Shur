package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.state.HourlyListeningPoint
import com.example.core.state.MyStatsSummary
import com.example.core.state.SongStats
import com.example.core.state.WeeklyFocusDay
import com.example.ui.components.rememberThrottledAction
import com.example.ui.theme.ShurDesign
import com.example.ui.theme.asShurHeadline
import com.example.ui.theme.shurScreenBackground
import java.util.Locale

@Composable
fun MyStatsScreen(
    summary: MyStatsSummary,
    onBack: () -> Unit,
    onExportCsv: (Uri) -> Unit,
    onClearStats: () -> Unit,
    modifier: Modifier = Modifier,
    isExportingCsv: Boolean = false
) {
    val colors = ShurDesign.colors
    val spec = ShurDesign.spec
    val type = ShurDesign.type
    val cardShape = RoundedCornerShape(spec.shapes.mediumRadiusDp.dp)

    var showClearConfirm by remember { mutableStateOf(false) }

    val safeBack = rememberThrottledAction(cooldownMs = 350L, onAction = onBack)
    val safeClearStats = rememberThrottledAction(cooldownMs = 350L, onAction = onClearStats)

    val csvExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) onExportCsv(uri)
    }
    val safeOpenCsvPicker = rememberThrottledAction(cooldownMs = 400L) {
        csvExportLauncher.launch("shur_my_stats.csv")
    }

    val hasAnyData = summary.totalPlays > 0 ||
        summary.totalSkips > 0 ||
        summary.totalListeningSeconds > 0 ||
        summary.weeklyFocusMinutes > 0 ||
        summary.totalFocusSessions > 0

    Box(
        modifier = modifier
            .fillMaxSize()
            .shurScreenBackground()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top bar
            item(key = "stats_header", contentType = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = safeBack,
                        modifier = Modifier.testTag("stats_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.stats_back_desc),
                            tint = colors.onSurface
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.stats_title).asShurHeadline(spec),
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(
                                if (spec.flags.monoSubtitles) R.string.stats_subtitle_retro
                                else R.string.stats_subtitle_minimal
                            ),
                            style = if (spec.flags.monoSubtitles) type.monoMedium else MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = safeOpenCsvPicker,
                        enabled = !isExportingCsv,
                        modifier = Modifier.testTag("stats_export_icon_button")
                    ) {
                        if (isExportingCsv) {
                            CircularProgressIndicator(
                                color = colors.accent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = stringResource(R.string.stats_export_csv),
                                tint = colors.accent
                            )
                        }
                    }
                    IconButton(
                        onClick = { showClearConfirm = true },
                        enabled = hasAnyData,
                        modifier = Modifier.testTag("stats_clear_icon_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteSweep,
                            contentDescription = stringResource(R.string.stats_clear_desc),
                            tint = if (hasAnyData) colors.onSurfaceVariant else colors.onSurfaceVariant.copy(alpha = 0.35f)
                        )
                    }
                }
            }

            // Overview 2x2 KPI grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatKpiCard(
                            label = stringResource(R.string.stats_kpi_listening_time),
                            value = formatCompactDuration(summary.totalListeningSeconds),
                            supporting = if (summary.peakHour != null) {
                                val peakPoint = summary.hourlyBreakdown.getOrNull(summary.peakHour)
                                stringResource(R.string.stats_hourly_peak, peakPoint?.fullRangeLabel ?: "")
                            } else {
                                stringResource(R.string.stats_hourly_no_peak)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        StatKpiCard(
                            label = stringResource(R.string.stats_kpi_plays_skips),
                            value = summary.totalPlays.toString(),
                            supporting = stringResource(
                                R.string.stats_kpi_plays_sub,
                                summary.totalPlays,
                                summary.totalSkips
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatKpiCard(
                            label = stringResource(R.string.stats_kpi_skip_rate),
                            value = String.format(Locale.US, "%.1f%%", summary.skipRatePercent),
                            supporting = "${summary.totalSkips} / ${summary.totalPlays}",
                            modifier = Modifier.weight(1f)
                        )
                        StatKpiCard(
                            label = stringResource(R.string.stats_kpi_weekly_focus),
                            value = "${summary.weeklyFocusMinutes}m",
                            supporting = stringResource(
                                R.string.stats_kpi_focus_sessions,
                                summary.completedFocusSessions
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Skip Rate Donut Chart Card
            item {
                SkipRateChartCard(
                    totalPlays = summary.totalPlays,
                    totalSkips = summary.totalSkips,
                    skipRatePercent = summary.skipRatePercent,
                    cardShape = cardShape
                )
            }

            // Listening by Hour Chart Card (24-hour Canvas bar chart)
            item {
                HourlyListeningChartCard(
                    hourly = summary.hourlyBreakdown,
                    peakHour = summary.peakHour,
                    cardShape = cardShape
                )
            }

            // Weekly Focus Minutes Chart Card (7-day Canvas bar chart)
            item {
                WeeklyFocusChartCard(
                    days = summary.weeklyFocusDays,
                    weeklyMinutes = summary.weeklyFocusMinutes,
                    totalSessions = summary.totalFocusSessions,
                    completedSessions = summary.completedFocusSessions,
                    cardShape = cardShape
                )
            }

            // Top Songs Card
            item {
                TopSongsCard(
                    songs = summary.topSongs,
                    cardShape = cardShape
                )
            }

            // Focus Without Skipping Card
            item {
                FocusNoSkipSongsCard(
                    songs = summary.focusNoSkipSongs,
                    cardShape = cardShape
                )
            }

            // Bottom Export CSV pill button
            item(key = "stats_export_footer", contentType = "footer_button") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(CircleShape)
                        .background(colors.accent)
                        .clickable(enabled = !isExportingCsv, onClick = safeOpenCsvPicker)
                        .padding(horizontal = 20.dp)
                        .testTag("stats_export_csv_button"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isExportingCsv) {
                        CircularProgressIndicator(
                            color = colors.onAccent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = null,
                            tint = colors.onAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.stats_export_csv),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onAccent,
                        maxLines = 1
                    )
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = colors.surfaceContainerLow,
            titleContentColor = colors.onSurface,
            textContentColor = colors.onSurfaceVariant,
            title = {
                Text(
                    text = stringResource(R.string.stats_clear_dialog_title),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.stats_clear_dialog_body),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        safeClearStats()
                    },
                    modifier = Modifier.testTag("stats_clear_confirm_button")
                ) {
                    Text(
                        text = stringResource(R.string.stats_clear_confirm),
                        color = colors.accentText
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text(
                        text = stringResource(R.string.stats_cancel),
                        color = colors.onSurfaceVariant
                    )
                }
            }
        )
    }
}

@Composable
private fun StatKpiCard(
    label: String,
    value: String,
    supporting: String,
    modifier: Modifier = Modifier
) {
    val colors = ShurDesign.colors
    val spec = ShurDesign.spec
    val type = ShurDesign.type
    val shape = RoundedCornerShape(spec.shapes.mediumRadiusDp.dp)

    Column(
        modifier = modifier
            .clip(shape)
            .background(colors.surfaceContainerLow)
            .border(1.dp, colors.outlineVariant, shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = if (spec.flags.monoSubtitles) type.monoLarge else MaterialTheme.typography.headlineMedium,
            color = colors.onSurface,
            maxLines = 1
        )
        Text(
            text = supporting,
            style = MaterialTheme.typography.bodySmall,
            color = colors.accentText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SkipRateChartCard(
    totalPlays: Int,
    totalSkips: Int,
    skipRatePercent: Float,
    cardShape: RoundedCornerShape
) {
    val colors = ShurDesign.colors
    val spec = ShurDesign.spec
    val type = ShurDesign.type
    val keptCount = (totalPlays - totalSkips).coerceAtLeast(0)
    val skipSweep = (skipRatePercent / 100f).coerceIn(0f, 1f) * 360f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(colors.surfaceContainerLow)
            .border(1.dp, colors.outlineVariant, cardShape)
            .padding(16.dp)
            .testTag("stats_skip_rate_card"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = stringResource(R.string.stats_card_skip_rate_title).asShurHeadline(spec),
            style = MaterialTheme.typography.titleLarge,
            color = colors.onSurface
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Box(
                modifier = Modifier.size(96.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokePx = 11.dp.toPx()
                    val inset = strokePx / 2f
                    val arcSize = Size(size.width - strokePx, size.height - strokePx)
                    val topLeft = Offset(inset, inset)

                    // Base ring representing kept / finished plays
                    drawArc(
                        color = if (totalPlays > 0) colors.secondary else colors.surfaceContainerHighest,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                    // Highlighted arc representing skipped share
                    if (skipSweep > 0f && totalPlays > 0) {
                        drawArc(
                            color = colors.accent,
                            startAngle = -90f,
                            sweepAngle = skipSweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    }
                }
                Text(
                    text = String.format(Locale.US, "%.0f%%", skipRatePercent),
                    style = if (spec.flags.monoSubtitles) type.monoMedium else MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                    fontWeight = FontWeight.Bold
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LegendMetricRow(
                    dotColor = colors.secondary,
                    label = stringResource(R.string.stats_skip_played_label),
                    value = keptCount.toString()
                )
                LegendMetricRow(
                    dotColor = colors.accent,
                    label = stringResource(R.string.stats_skip_skipped_label),
                    value = totalSkips.toString()
                )
                LegendMetricRow(
                    dotColor = colors.outline,
                    label = stringResource(R.string.stats_skip_total_plays),
                    value = totalPlays.toString()
                )
            }
        }
    }
}

@Composable
private fun LegendMetricRow(
    dotColor: androidx.compose.ui.graphics.Color,
    label: String,
    value: String
) {
    val colors = ShurDesign.colors
    val type = ShurDesign.type
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant
            )
        }
        Text(
            text = value,
            style = type.monoMedium,
            color = colors.onSurface
        )
    }
}

@Composable
private fun HourlyListeningChartCard(
    hourly: List<HourlyListeningPoint>,
    peakHour: Int?,
    cardShape: RoundedCornerShape
) {
    val colors = ShurDesign.colors
    val spec = ShurDesign.spec
    val type = ShurDesign.type

    var selectedHour by remember(peakHour) {
        mutableIntStateOf(peakHour ?: 12)
    }
    val selectedPoint = hourly.getOrNull(selectedHour) ?: HourlyListeningPoint(selectedHour, 0, 0)
    val maxSeconds = remember(hourly) {
        maxOf(hourly.maxOfOrNull { it.listenedSeconds } ?: 0, 60)
    }
    val maxPlaysFallback = remember(hourly) {
        maxOf(hourly.maxOfOrNull { it.playCount } ?: 0, 1)
    }
    val hasDuration = remember(hourly) { hourly.any { it.listenedSeconds > 0 } }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(colors.surfaceContainerLow)
            .border(1.dp, colors.outlineVariant, cardShape)
            .padding(16.dp)
            .testTag("stats_hourly_chart_card"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.stats_card_hourly_title).asShurHeadline(spec),
                style = MaterialTheme.typography.titleLarge,
                color = colors.onSurface,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.surfaceContainer)
                    .border(1.dp, colors.outlineVariant, CircleShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = if (peakHour != null) {
                        val peak = hourly.getOrNull(peakHour)
                        stringResource(R.string.stats_hourly_peak, peak?.fullRangeLabel ?: "")
                    } else {
                        stringResource(R.string.stats_hourly_no_peak)
                    },
                    style = type.monoMedium,
                    color = colors.accentText,
                    maxLines = 1
                )
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
                .pointerInput(hourly) {
                    detectTapGestures { offset ->
                        val colWidth = size.width / 24f
                        val tappedHour = (offset.x / colWidth).toInt().coerceIn(0, 23)
                        selectedHour = tappedHour
                    }
                }
        ) {
            val barSlot = size.width / 24f
            val barWidth = (barSlot * 0.62f).coerceAtLeast(3.dp.toPx())
            val chartHeight = size.height

            // Subtle horizontal reference grid lines
            listOf(0.25f, 0.65f, 1f).forEach { frac ->
                val y = chartHeight * frac
                drawLine(
                    color = colors.outlineVariant.copy(alpha = 0.5f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            hourly.forEachIndexed { hour, point ->
                val ratio = if (hasDuration) {
                    point.listenedSeconds.toFloat() / maxSeconds.toFloat()
                } else {
                    point.playCount.toFloat() / maxPlaysFallback.toFloat()
                }
                val isNonZero = point.listenedSeconds > 0 || point.playCount > 0
                val isSelected = hour == selectedHour
                val barHeight = if (isNonZero) {
                    (chartHeight * ratio.coerceIn(0.08f, 1f)).coerceAtLeast(6.dp.toPx())
                } else {
                    4.dp.toPx()
                }
                val left = hour * barSlot + (barSlot - barWidth) / 2f
                val top = chartHeight - barHeight
                val barColor = when {
                    isSelected && isNonZero -> colors.accent
                    isSelected -> colors.secondary
                    isNonZero -> colors.accent.copy(alpha = 0.55f)
                    else -> colors.surfaceContainerHighest
                }

                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(left, top),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                )
            }
        }

        // Hour tick labels
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            listOf("12a", "6a", "12p", "6p", "11p").forEach { tick ->
                Text(
                    text = tick,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant
                )
            }
        }

        Text(
            text = stringResource(
                R.string.stats_hourly_selected,
                selectedPoint.fullRangeLabel,
                formatCompactDuration(selectedPoint.listenedSeconds),
                selectedPoint.playCount
            ),
            style = if (spec.flags.monoSubtitles) type.monoMedium else MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant
        )
    }
}

@Composable
private fun WeeklyFocusChartCard(
    days: List<WeeklyFocusDay>,
    weeklyMinutes: Int,
    totalSessions: Int,
    completedSessions: Int,
    cardShape: RoundedCornerShape
) {
    val colors = ShurDesign.colors
    val spec = ShurDesign.spec
    val type = ShurDesign.type
    val maxMinutes = remember(days) {
        maxOf(days.maxOfOrNull { it.focusMinutes } ?: 0, 25)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(colors.surfaceContainerLow)
            .border(1.dp, colors.outlineVariant, cardShape)
            .padding(16.dp)
            .testTag("stats_weekly_focus_card"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.stats_card_weekly_focus_title).asShurHeadline(spec),
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onSurface
                )
                Text(
                    text = stringResource(
                        R.string.stats_weekly_focus_sessions,
                        totalSessions,
                        completedSessions
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
            Text(
                text = "${weeklyMinutes} min",
                style = type.monoMedium,
                color = colors.accentText
            )
        }

        if (days.isNotEmpty()) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
            ) {
                val slot = size.width / days.size.toFloat()
                val barWidth = (slot * 0.48f).coerceAtMost(28.dp.toPx())
                val chartHeight = size.height

                // Mid and bottom baseline
                listOf(0.5f, 1f).forEach { frac ->
                    val y = chartHeight * frac
                    drawLine(
                        color = colors.outlineVariant.copy(alpha = 0.45f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                days.forEachIndexed { index, day ->
                    val isToday = index == days.lastIndex
                    val hasMins = day.focusMinutes > 0
                    val ratio = (day.focusMinutes.toFloat() / maxMinutes.toFloat()).coerceIn(0f, 1f)
                    val barHeight = if (hasMins) {
                        (chartHeight * ratio.coerceAtLeast(0.10f)).coerceAtLeast(8.dp.toPx())
                    } else {
                        5.dp.toPx()
                    }
                    val left = index * slot + (slot - barWidth) / 2f
                    val top = chartHeight - barHeight
                    val barColor = when {
                        isToday && hasMins -> colors.accent
                        hasMins -> colors.accent.copy(alpha = 0.55f)
                        else -> colors.surfaceContainerHighest
                    }
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(left, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                days.forEachIndexed { index, day ->
                    val isToday = index == days.lastIndex
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "${day.focusMinutes}m",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (day.focusMinutes > 0) colors.onSurface else colors.onSurfaceVariant,
                            maxLines = 1
                        )
                        Text(
                            text = day.dayLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isToday) colors.accentText else colors.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TopSongsCard(
    songs: List<SongStats>,
    cardShape: RoundedCornerShape
) {
    val colors = ShurDesign.colors
    val spec = ShurDesign.spec
    val type = ShurDesign.type
    val maxPlays = remember(songs) {
        maxOf(songs.maxOfOrNull { it.playCount } ?: 0, 1)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(colors.surfaceContainerLow)
            .border(1.dp, colors.outlineVariant, cardShape)
            .padding(16.dp)
            .testTag("stats_top_songs_card"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.stats_card_top_songs_title).asShurHeadline(spec),
            style = MaterialTheme.typography.titleLarge,
            color = colors.onSurface
        )

        if (songs.isEmpty()) {
            Text(
                text = stringResource(R.string.stats_top_songs_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant
            )
        } else {
            songs.forEachIndexed { index, song ->
                key(song.trackId) {
                    val barRatio = (song.playCount.toFloat() / maxPlays.toFloat()).coerceIn(0.08f, 1f)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(if (index == 0) colors.accent else colors.surfaceContainer)
                                    .border(
                                        1.dp,
                                        if (index == 0) colors.accent else colors.outlineVariant,
                                        CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${index + 1}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (index == 0) colors.onAccent else colors.onSurface
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = song.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${song.artist} · " + stringResource(
                                        R.string.stats_song_meta,
                                        song.playCount,
                                        song.skipCount,
                                        formatCompactDuration(song.listenedSeconds)
                                    ),
                                    style = if (spec.flags.monoSubtitles) type.monoMedium else MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Clean theme-matched horizontal bar
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(colors.surfaceContainerHighest)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(barRatio)
                                    .height(6.dp)
                                    .clip(CircleShape)
                                    .background(if (index == 0) colors.accent else colors.accent.copy(alpha = 0.6f))
                            )
                        }
                    }
                    if (index < songs.lastIndex) {
                        HorizontalDivider(thickness = 1.dp, color = colors.outlineVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusNoSkipSongsCard(
    songs: List<SongStats>,
    cardShape: RoundedCornerShape
) {
    val colors = ShurDesign.colors
    val spec = ShurDesign.spec
    val type = ShurDesign.type

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(colors.surfaceContainerLow)
            .border(1.dp, colors.outlineVariant, cardShape)
            .padding(16.dp)
            .testTag("stats_focus_noskip_card"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(colors.accentContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Spa,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.stats_card_focus_noskip_title).asShurHeadline(spec),
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onSurface
                )
                Text(
                    text = stringResource(R.string.stats_focus_noskip_sub),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
        }

        if (songs.isEmpty()) {
            Text(
                text = stringResource(R.string.stats_focus_noskip_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant
            )
        } else {
            songs.forEachIndexed { index, song ->
                key(song.trackId) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        ) {
                            Text(
                                text = song.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${song.artist} · " + stringResource(
                                    R.string.stats_focus_noskip_meta,
                                    song.focusPlayCount,
                                    formatCompactDuration(song.focusListenedSeconds)
                                ),
                                style = if (spec.flags.monoSubtitles) type.monoMedium else MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.accentContainer)
                                .border(1.dp, colors.accent.copy(alpha = 0.4f), CircleShape)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.stats_focus_noskip_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.accentText,
                                maxLines = 1
                            )
                        }
                    }
                    if (index < songs.lastIndex) {
                        HorizontalDivider(thickness = 1.dp, color = colors.outlineVariant)
                    }
                }
            }
        }
    }
}

private fun formatCompactDuration(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val hours = safe / 3600
    val mins = (safe % 3600) / 60
    val secs = safe % 60
    return when {
        hours > 0 -> "${hours}h ${mins}m"
        mins > 0 -> "${mins}m ${secs}s"
        else -> "${secs}s"
    }
}
