package com.example.ui.screens

import android.Manifest
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.model.Track
import com.example.core.state.NoiseLevel
import com.example.core.state.RecognitionTestEngine
import com.example.core.state.RecognitionTestRunState
import com.example.core.state.RecognitionTrial
import com.example.ui.components.rememberThrottledAction
import com.example.ui.theme.ShurDesign
import com.example.ui.theme.asShurHeadline
import com.example.ui.theme.shurScreenBackground
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecognitionTestScreen(
    library: List<Track>,
    trials: List<RecognitionTrial>,
    runState: RecognitionTestRunState,
    hasMicPermission: () -> Boolean,
    onBack: () -> Unit,
    onSelectCorrectTrack: (String) -> Unit,
    onSelectNoiseLevel: (NoiseLevel) -> Unit,
    onSelectClipLength: (Int) -> Unit,
    onToggleRecordTrial: () -> Unit,
    onMicPermissionDenied: () -> Unit,
    onDeleteTrial: (Long) -> Unit,
    onClearTrials: () -> Unit,
    onExportCsv: (Uri) -> Unit,
    modifier: Modifier = Modifier,
    isExportingCsv: Boolean = false
) {
    val colors = ShurDesign.colors
    val spec = ShurDesign.spec
    val type = ShurDesign.type
    val cardShape = RoundedCornerShape(spec.shapes.mediumRadiusDp.dp)
    val pillShape = RoundedCornerShape(spec.shapes.smallRadiusDp.dp)

    val summary = remember(trials) { RecognitionTestEngine.computeSummary(trials) }
    val selectedTrack = remember(library, runState.selectedCorrectTrackId) {
        library.firstOrNull { it.id == runState.selectedCorrectTrackId } ?: library.firstOrNull()
    }

    var showSongPicker by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val safeBack = rememberThrottledAction(cooldownMs = 350L, onAction = onBack)
    val safeToggleRecord = rememberThrottledAction(cooldownMs = 350L, onAction = onToggleRecordTrial)
    val safeDeleteTrial = rememberThrottledAction<Long>(cooldownMs = 250L, onAction = onDeleteTrial)
    val safeClearTrials = rememberThrottledAction(cooldownMs = 350L, onAction = onClearTrials)

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onToggleRecordTrial() else onMicPermissionDenied()
    }

    val csvExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) onExportCsv(uri)
    }
    val safeOpenCsvPicker = rememberThrottledAction(cooldownMs = 400L) {
        csvExportLauncher.launch("shur_recognition_trials.csv")
    }

    val isBusy = runState.isRecording || runState.isMatching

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
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Top bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = safeBack,
                        modifier = Modifier.testTag("test_screen_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.test_back_desc),
                            tint = colors.onSurface
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.test_title).asShurHeadline(spec),
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.test_subtitle),
                            style = if (spec.flags.monoSubtitles) type.monoMedium else MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = safeOpenCsvPicker,
                        enabled = trials.isNotEmpty() && !isExportingCsv,
                        modifier = Modifier.testTag("test_export_csv_icon_button")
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
                                contentDescription = stringResource(R.string.test_export_csv),
                                tint = if (trials.isNotEmpty()) colors.accent else colors.onSurfaceVariant.copy(alpha = 0.4f)
                            )
                        }
                    }
                }
            }

            // Accuracy summary card
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(colors.surfaceContainerLow)
                        .border(1.dp, colors.outlineVariant, cardShape)
                        .padding(16.dp)
                        .testTag("test_summary_card"),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(R.string.test_accuracy_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurfaceVariant
                            )
                            Text(
                                text = if (summary.totalTrials == 0) {
                                    "—"
                                } else {
                                    String.format(Locale.US, "%.1f%%", summary.accuracyPercent)
                                },
                                style = MaterialTheme.typography.displaySmall,
                                color = colors.onSurface
                            )
                        }

                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.test_avg_time_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurfaceVariant
                            )
                            Text(
                                text = if (summary.totalTrials == 0) {
                                    "—"
                                } else {
                                    stringResource(R.string.test_match_time_ms, summary.avgMatchTimeMs)
                                },
                                style = if (spec.flags.monoSubtitles) type.monoMedium else MaterialTheme.typography.titleMedium,
                                color = colors.accentText
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricPill(
                            label = stringResource(R.string.test_stat_correct, summary.correctTrials),
                            modifier = Modifier.weight(1f)
                        )
                        MetricPill(
                            label = stringResource(R.string.test_stat_wrong, summary.wrongTrials),
                            modifier = Modifier.weight(1f)
                        )
                        MetricPill(
                            label = stringResource(R.string.test_stat_not_found, summary.notFoundTrials),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (summary.totalTrials > 0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            NoiseLevel.entries.forEach { level ->
                                val (hits, total) = summary.accuracyByNoise[level] ?: (0 to 0)
                                val label = if (total == 0) {
                                    "${level.label}: —"
                                } else {
                                    val pct = ((hits.toFloat() / total) * 100f).roundToInt()
                                    "${level.label}: $hits/$total ($pct%)"
                                }
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }

            // New trial configuration & record control
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(colors.surfaceContainerLow)
                        .border(1.dp, colors.outlineVariant, cardShape)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = stringResource(R.string.test_new_trial_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onSurface
                    )

                    // Correct song selector
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.test_correct_song_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clip(pillShape)
                                .background(colors.surfaceContainer)
                                .border(1.dp, colors.outlineVariant, pillShape)
                                .clickable(enabled = !isBusy && library.isNotEmpty()) { showSongPicker = true }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("test_song_picker_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MusicNote,
                                contentDescription = null,
                                tint = colors.accentText,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = selectedTrack?.title ?: stringResource(R.string.test_no_songs),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (selectedTrack != null) {
                                    Text(
                                        text = selectedTrack.artist,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Filled.ExpandMore,
                                contentDescription = null,
                                tint = colors.onSurfaceVariant
                            )
                        }
                    }

                    // Noise level selector
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.test_noise_level_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            NoiseLevel.entries.forEach { level ->
                                val selected = runState.selectedNoiseLevel == level
                                ChoicePill(
                                    label = level.label,
                                    selected = selected,
                                    enabled = !isBusy,
                                    onClick = { onSelectNoiseLevel(level) },
                                    tag = "test_noise_${level.name.lowercase()}",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // Clip length selector
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.test_clip_length_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RecognitionTestEngine.CLIP_LENGTH_OPTIONS_SECONDS.forEach { seconds ->
                                val selected = runState.selectedClipLengthSeconds == seconds
                                ChoicePill(
                                    label = stringResource(R.string.test_clip_seconds_option, seconds),
                                    selected = selected,
                                    enabled = !isBusy,
                                    onClick = { onSelectClipLength(seconds) },
                                    tag = "test_clip_${seconds}s",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    if (runState.isRecording) {
                        LinearProgressIndicator(
                            progress = { runState.audioLevel.coerceIn(0.08f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape),
                            color = colors.accent,
                            trackColor = colors.outlineVariant
                        )
                    }

                    if (runState.micPermissionDenied) {
                        Text(
                            text = stringResource(R.string.identify_status_permission_needed),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.accentText
                        )
                    }

                    // Record trial button
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clip(CircleShape)
                            .background(
                                if (selectedTrack != null) colors.accent else colors.surfaceContainer
                            )
                            .clickable(enabled = selectedTrack != null) {
                                when {
                                    isBusy -> safeToggleRecord()
                                    hasMicPermission() -> safeToggleRecord()
                                    else -> micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                            .padding(horizontal = 16.dp)
                            .testTag("test_record_trial_button"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        when {
                            runState.isMatching -> {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = colors.onAccent
                                )
                                Text(
                                    text = stringResource(R.string.test_matching_progress),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.onAccent
                                )
                            }

                            runState.isRecording -> {
                                Icon(
                                    imageVector = Icons.Filled.Stop,
                                    contentDescription = null,
                                    tint = colors.onAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = stringResource(
                                        R.string.test_recording_progress,
                                        runState.selectedClipLengthSeconds
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.onAccent
                                )
                            }

                            else -> {
                                Icon(
                                    imageVector = Icons.Filled.Mic,
                                    contentDescription = null,
                                    tint = if (selectedTrack != null) colors.onAccent else colors.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = stringResource(R.string.test_record_trial),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selectedTrack != null) colors.onAccent else colors.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Export + Clear actions row
            if (trials.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(CircleShape)
                                .background(colors.accent)
                                .clickable(enabled = !isExportingCsv, onClick = safeOpenCsvPicker)
                                .padding(horizontal = 14.dp)
                                .testTag("test_export_csv_button"),
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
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
                                text = stringResource(R.string.test_export_csv),
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.onAccent,
                                maxLines = 1
                            )
                        }

                        Row(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(CircleShape)
                                .background(colors.surfaceContainer)
                                .border(1.dp, colors.outlineVariant, CircleShape)
                                .clickable { showClearConfirm = true }
                                .padding(horizontal = 16.dp)
                                .testTag("test_clear_trials_button"),
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteSweep,
                                contentDescription = null,
                                tint = colors.onSurface,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.test_clear_all),
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Trials section header
            item {
                Text(
                    text = stringResource(R.string.test_trials_header, trials.size).asShurHeadline(spec),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.onSurface
                )
            }

            if (trials.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(cardShape)
                            .background(colors.surfaceContainerLow)
                            .border(1.dp, colors.outlineVariant, cardShape)
                            .padding(24.dp)
                            .testTag("test_trials_empty"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Mic,
                            contentDescription = null,
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = stringResource(R.string.test_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = stringResource(R.string.test_empty_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                items(
                    items = trials,
                    key = { it.id },
                    contentType = { "trial_row" }
                ) { trial ->
                    TrialRowCard(
                        trial = trial,
                        onDelete = { safeDeleteTrial(trial.id) }
                    )
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }

    if (showSongPicker) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSongPicker = false },
            sheetState = sheetState,
            containerColor = colors.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.test_pick_song_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onSurface,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(
                        items = library,
                        key = { it.id },
                        contentType = { "song_picker_row" }
                    ) { track ->
                        val isSelected = track.id == selectedTrack?.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(spec.shapes.smallRadiusDp.dp))
                                .background(
                                    if (isSelected) colors.accentContainer else colors.surface
                                )
                                .clickable {
                                    onSelectCorrectTrack(track.id)
                                    showSongPicker = false
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Filled.MusicNote,
                                contentDescription = null,
                                tint = if (isSelected) colors.accent else colors.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = track.artist,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(stringResource(R.string.test_clear_dialog_title)) },
            text = { Text(stringResource(R.string.test_clear_dialog_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        safeClearTrials()
                    }
                ) {
                    Text(stringResource(R.string.test_clear_all))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun MetricPill(label: String, modifier: Modifier = Modifier) {
    val colors = ShurDesign.colors
    val spec = ShurDesign.spec
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(spec.shapes.smallRadiusDp.dp))
            .background(colors.surfaceContainer)
            .border(1.dp, colors.outlineVariant, RoundedCornerShape(spec.shapes.smallRadiusDp.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ChoicePill(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    val colors = ShurDesign.colors
    val shape = CircleShape
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(if (selected) colors.accent else colors.surfaceContainer)
            .border(
                width = 1.dp,
                color = if (selected) colors.accent else colors.outlineVariant,
                shape = shape
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) colors.onAccent else colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TrialRowCard(
    trial: RecognitionTrial,
    onDelete: () -> Unit
) {
    val colors = ShurDesign.colors
    val spec = ShurDesign.spec
    val type = ShurDesign.type
    val shape = RoundedCornerShape(spec.shapes.mediumRadiusDp.dp)
    val timeText = remember(trial.timestampMs) {
        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(trial.timestampMs))
    }

    val statusIcon = when {
        trial.isCorrect -> Icons.Filled.CheckCircle
        trial.isNotFound -> Icons.Filled.SearchOff
        else -> Icons.Filled.Error
    }
    val statusTint = when {
        trial.isCorrect -> colors.accentText
        trial.isNotFound -> colors.onSurfaceVariant
        else -> colors.onSurface
    }
    val statusLabel = when {
        trial.isCorrect -> stringResource(R.string.test_result_correct)
        trial.isNotFound -> stringResource(R.string.identify_not_found_title)
        else -> stringResource(R.string.test_result_wrong)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surfaceContainerLow)
            .border(1.dp, colors.outlineVariant, shape)
            .padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp)
            .testTag("test_trial_row_${trial.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = statusIcon,
            contentDescription = statusLabel,
            tint = statusTint,
            modifier = Modifier.size(22.dp)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = statusTint
                )
                Text(
                    text = timeText,
                    style = if (spec.flags.monoSubtitles) type.monoMedium else MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant
                )
            }
            Text(
                text = stringResource(R.string.test_row_expected, trial.correctSongTitle),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.test_row_predicted, trial.predictedSongTitle),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(
                    R.string.test_row_meta,
                    trial.noiseLevel.label,
                    trial.clipLengthSeconds,
                    trial.matchTimeMs,
                    trial.alignedHits
                ),
                style = if (spec.flags.monoSubtitles) type.monoMedium else MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(
            onClick = onDelete,
            modifier = Modifier.testTag("test_delete_trial_${trial.id}")
        ) {
            Icon(
                imageVector = Icons.Filled.Delete,
                contentDescription = stringResource(R.string.test_delete_trial_desc),
                tint = colors.onSurfaceVariant
            )
        }
    }
}
