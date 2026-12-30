package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.state.SleepTimerEngine
import com.example.core.state.SleepTimerMode
import com.example.core.state.SleepTimerState
import com.example.ui.theme.ShurDesign
import com.example.ui.theme.asShurHeadline
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlaybackSpeedBottomSheet(
    currentSpeed: Float,
    onSelectSpeed: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = ShurDesign.colors
    val spec = ShurDesign.spec
    val type = ShurDesign.type
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val cardShape = RoundedCornerShape(spec.shapes.mediumRadiusDp.dp)

    var customText by remember(currentSpeed) {
        mutableStateOf(SleepTimerEngine.formatSpeed(currentSpeed).removeSuffix("x"))
    }
    var customError by remember { mutableStateOf(false) }

    val applyCustomText: () -> Unit = {
        val normalized = customText.trim().replace(',', '.')
        val parsed = normalized.toFloatOrNull()
        if (parsed != null && parsed in SleepTimerEngine.MIN_SPEED..SleepTimerEngine.MAX_SPEED) {
            customError = false
            onSelectSpeed(parsed)
        } else {
            customError = true
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceContainerLow,
        contentColor = colors.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.speed_sheet_title).asShurHeadline(spec),
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.onSurface
                    )
                    Text(
                        text = SleepTimerEngine.formatSpeed(currentSpeed),
                        style = type.monoLarge.copy(fontWeight = FontWeight.Bold),
                        color = colors.accentText,
                        modifier = Modifier.testTag("speed_sheet_current_value")
                    )
                }

                if (abs(currentSpeed - SleepTimerEngine.DEFAULT_SPEED) > 0.01f) {
                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceContainer)
                            .clickable {
                                customError = false
                                onSelectSpeed(SleepTimerEngine.DEFAULT_SPEED)
                            }
                            .padding(horizontal = 16.dp)
                            .testTag("speed_sheet_reset_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.speed_sheet_reset),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.accentText,
                            maxLines = 1
                        )
                    }
                }
            }

            // Preset Speed Chips (0.5x to 2.0x)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SleepTimerEngine.SPEED_PRESETS.forEach { preset ->
                    val selected = abs(currentSpeed - preset) < 0.015f
                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(CircleShape)
                            .background(if (selected) colors.accent else colors.surfaceContainer)
                            .then(
                                if (!selected && spec.flags.outlinedControls) {
                                    Modifier.border(1.dp, colors.outlineVariant, CircleShape)
                                } else {
                                    Modifier
                                }
                            )
                            .clickable {
                                customError = false
                                onSelectSpeed(preset)
                            }
                            .padding(horizontal = 16.dp)
                            .testTag("speed_preset_${SleepTimerEngine.formatSpeed(preset)}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = SleepTimerEngine.formatSpeed(preset),
                            style = type.monoMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (selected) colors.onAccent else colors.onSurface,
                            maxLines = 1
                        )
                    }
                }
            }

            // Fine Slider + Custom Steppers
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(colors.surfaceContainer)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.speed_sheet_custom_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceContainerHigh)
                            .clickable {
                                customError = false
                                onSelectSpeed(currentSpeed - 0.05f)
                            }
                            .testTag("speed_sheet_dec_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Remove,
                            contentDescription = stringResource(R.string.speed_sheet_dec_desc),
                            tint = colors.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Slider(
                        value = currentSpeed.coerceIn(
                            SleepTimerEngine.MIN_SPEED,
                            SleepTimerEngine.MAX_SPEED
                        ),
                        onValueChange = { raw ->
                            customError = false
                            val snapped = (raw * 20f).toInt() / 20f
                            onSelectSpeed(snapped)
                        },
                        valueRange = SleepTimerEngine.MIN_SPEED..SleepTimerEngine.MAX_SPEED,
                        colors = SliderDefaults.colors(
                            thumbColor = colors.accent,
                            activeTrackColor = colors.accent,
                            inactiveTrackColor = colors.surfaceContainerHighest
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("speed_sheet_slider")
                    )

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceContainerHigh)
                            .clickable {
                                customError = false
                                onSelectSpeed(currentSpeed + 0.05f)
                            }
                            .testTag("speed_sheet_inc_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = stringResource(R.string.speed_sheet_inc_desc),
                            tint = colors.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Exact Custom Speed Input
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = customText,
                        onValueChange = {
                            customText = it
                            customError = false
                        },
                        placeholder = { Text(stringResource(R.string.speed_sheet_custom_hint)) },
                        singleLine = true,
                        isError = customError,
                        shape = cardShape,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { applyCustomText() }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.accent,
                            unfocusedBorderColor = colors.outlineVariant,
                            focusedTextColor = colors.onSurface,
                            unfocusedTextColor = colors.onSurface,
                            cursorColor = colors.accent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("speed_sheet_custom_input")
                    )

                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(cardShape)
                            .background(colors.accent)
                            .clickable(onClick = applyCustomText)
                            .padding(horizontal = 18.dp)
                            .testTag("speed_sheet_apply_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.speed_sheet_apply),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = colors.onAccent,
                            maxLines = 1
                        )
                    }
                }

                if (customError) {
                    Text(
                        text = stringResource(R.string.speed_sheet_invalid),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.error
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SleepTimerBottomSheet(
    sleepTimer: SleepTimerState,
    onStartMinutes: (Int) -> Unit,
    onStartEndOfSong: () -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = ShurDesign.colors
    val spec = ShurDesign.spec
    val type = ShurDesign.type
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val cardShape = RoundedCornerShape(spec.shapes.mediumRadiusDp.dp)

    var customMinutesText by remember { mutableStateOf("") }
    var customError by remember { mutableStateOf(false) }

    val applyCustomMinutes: () -> Unit = {
        val parsed = customMinutesText.trim().toIntOrNull()
        if (parsed != null && parsed in SleepTimerEngine.MIN_CUSTOM_MINUTES..SleepTimerEngine.MAX_CUSTOM_MINUTES) {
            customError = false
            onStartMinutes(parsed)
            onDismiss()
        } else {
            customError = true
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceContainerLow,
        contentColor = colors.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.sleep_sheet_title).asShurHeadline(spec),
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.onSurface
                )
                Text(
                    text = stringResource(R.string.sleep_sheet_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }

            // Active Countdown Banner + Cancel Button
            if (sleepTimer.isActive) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(colors.accentContainer)
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("sleep_timer_active_banner"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bedtime,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = when {
                                    sleepTimer.isFading -> stringResource(R.string.sleep_sheet_fading_label)
                                    sleepTimer.mode == SleepTimerMode.END_OF_SONG ->
                                        stringResource(R.string.sleep_sheet_end_of_song_sub)
                                    else -> stringResource(R.string.sleep_sheet_active_label)
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.onSurface
                            )
                            Text(
                                text = sleepTimer.formatRemaining(zeroPadMinutes = spec.flags.zeroPaddedTime),
                                style = type.monoLarge.copy(fontWeight = FontWeight.Bold),
                                color = colors.accentText,
                                modifier = Modifier.testTag("sleep_timer_countdown_text")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(CircleShape)
                            .background(colors.surface)
                            .clickable {
                                onCancel()
                                onDismiss()
                            }
                            .padding(horizontal = 14.dp)
                            .testTag("sleep_timer_cancel_button"),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = null,
                            tint = colors.onSurface,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.sleep_sheet_cancel),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onSurface,
                            maxLines = 1
                        )
                    }
                }
            }

            // Preset Durations (15, 30, 45, 60 minutes)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SleepTimerEngine.SLEEP_PRESET_MINUTES.forEach { minutes ->
                    val selected = sleepTimer.mode == SleepTimerMode.DURATION &&
                        sleepTimer.totalSeconds == minutes * 60
                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(CircleShape)
                            .background(if (selected) colors.accent else colors.surfaceContainer)
                            .then(
                                if (!selected && spec.flags.outlinedControls) {
                                    Modifier.border(1.dp, colors.outlineVariant, CircleShape)
                                } else {
                                    Modifier
                                }
                            )
                            .clickable {
                                onStartMinutes(minutes)
                                onDismiss()
                            }
                            .padding(horizontal = 18.dp)
                            .testTag("sleep_preset_${minutes}m"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.sleep_sheet_minutes_option, minutes),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (selected) colors.onAccent else colors.onSurface,
                            maxLines = 1
                        )
                    }
                }
            }

            // End of Current Song Option
            val endSelected = sleepTimer.mode == SleepTimerMode.END_OF_SONG
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clip(cardShape)
                    .background(if (endSelected) colors.accent else colors.surfaceContainer)
                    .then(
                        if (!endSelected && spec.flags.outlinedControls) {
                            Modifier.border(1.dp, colors.outlineVariant, cardShape)
                        } else {
                            Modifier
                        }
                    )
                    .clickable {
                        onStartEndOfSong()
                        onDismiss()
                    }
                    .padding(horizontal = 16.dp)
                    .testTag("sleep_timer_end_of_song_button"),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.MusicNote,
                    contentDescription = null,
                    tint = if (endSelected) colors.onAccent else colors.accent,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.sleep_sheet_end_of_song),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (endSelected) colors.onAccent else colors.onSurface,
                    maxLines = 1
                )
            }

            // Custom Minutes Input
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(colors.surfaceContainer)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.sleep_sheet_custom_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = customMinutesText,
                        onValueChange = {
                            customMinutesText = it.filter { ch -> ch.isDigit() }
                            customError = false
                        },
                        placeholder = { Text(stringResource(R.string.sleep_sheet_custom_hint)) },
                        singleLine = true,
                        isError = customError,
                        shape = cardShape,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { applyCustomMinutes() }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.accent,
                            unfocusedBorderColor = colors.outlineVariant,
                            focusedTextColor = colors.onSurface,
                            unfocusedTextColor = colors.onSurface,
                            cursorColor = colors.accent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sleep_timer_custom_input")
                    )

                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(cardShape)
                            .background(colors.accent)
                            .clickable(onClick = applyCustomMinutes)
                            .padding(horizontal = 20.dp)
                            .testTag("sleep_timer_custom_set_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.sleep_sheet_set),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = colors.onAccent,
                            maxLines = 1
                        )
                    }
                }

                if (customError) {
                    Text(
                        text = stringResource(R.string.sleep_sheet_invalid),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.error
                    )
                }
            }
        }
    }
}
