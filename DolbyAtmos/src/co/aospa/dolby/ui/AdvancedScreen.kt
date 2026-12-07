/*
 * Copyright (C) 2026 samakshkambxj
 *
 * SPDX-License-Identifier: Apache-2.0
 */

@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package co.aospa.dolby.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.aospa.dolby.R
import kotlin.math.roundToInt

/**
 * Advanced destination of the floating tab bar.
 *
 * Holds the controls that are too specialised for the Home page: the bass/mid/treble shelves, the
 * remaining DAP profile parameters, and the raw Tuning Lab. Everything is still profile-scoped and
 * restored by [co.aospa.dolby.DolbyController.onBootCompleted].
 */
@Composable
fun AdvancedScreen(
    state: DolbyUiState,
    scrollState: ScrollState = rememberScrollState(),
    onBassLevel: (Int) -> Unit,
    onBassCurve: (Int) -> Unit,
    onMidLevel: (Int) -> Unit,
    onTrebleLevel: (Int) -> Unit,
    onVolumeLevelerAmount: (Int) -> Unit,
    onIeqAmount: (Int) -> Unit,
    onDialogueDucking: (Int) -> Unit,
    onVirtualBass: (Boolean) -> Unit,
    onReverbSuppression: (Boolean) -> Unit,
    onReverbAmount: (Int) -> Unit,
    onLabParam: (Int, Int) -> Unit,
    onResetLab: () -> Unit,
    onReset: () -> Unit,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
) {
    var showReset by remember { mutableStateOf(false) }
    var showCurve by remember { mutableStateOf(false) }

    val curveEntries = stringArrayResource(id = R.array.dolby_bass_curve_entries)
    val curveValues = stringArrayResource(id = R.array.dolby_bass_curve_values).map { it.toInt() }
    val curveIndex = curveValues.indexOf(state.bassCurve)
    val curveLabel =
        if (curveIndex >= 0) curveEntries[curveIndex] else stringResource(R.string.dolby_unknown)

    Box(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier.fillMaxHeight().widthIn(max = 640.dp).fillMaxWidth(),
        ) {
            AdvancedHeader(onReset = { showReset = true }, enabled = state.enabled)

            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier.weight(1f),
            ) {
                Column(
                    modifier =
                        Modifier.fillMaxSize()
                            .verticalScroll(scrollState)
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 104.dp),
                ) {
                    Column(Modifier.alpha(if (state.enabled) 1f else 0.38f)) {
                        SectionLabel(
                            title = stringResource(id = R.string.dolby_section_tone),
                            meta = state.profileName,
                        )
                        SettingsGroup {
                            SwitchRow(
                                icon = R.drawable.ic_bass,
                                title = stringResource(id = R.string.dolby_bass),
                                subtitle = stringResource(id = R.string.dolby_bass_summary),
                                checked = state.bassLevel > 0,
                                enabled = state.enabled,
                                onCheckedChange = { enabled ->
                                    onBassLevel(if (enabled) BASS_DEFAULT else 0)
                                },
                            )
                            AnimatedVisibility(
                                visible = state.bassLevel > 0,
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically(),
                            ) {
                                Column {
                                    AdvancedSliderRow(
                                        title = stringResource(id = R.string.dolby_bass_level),
                                        value = state.bassLevel,
                                        valueRange = 0..100,
                                        steps = 19,
                                        enabled = state.enabled,
                                        onValueChange = onBassLevel,
                                    )
                                    ActionRow(
                                        icon = R.drawable.ic_eq_curve,
                                        title = stringResource(id = R.string.dolby_bass_curve),
                                        subtitle = curveLabel,
                                        enabled = state.enabled,
                                        onClick = { showCurve = true },
                                        trailing = {
                                            ValuePill(text = curveLabel)
                                            Chevron()
                                        },
                                    )
                                }
                            }

                            SwitchRow(
                                icon = R.drawable.ic_dialogue,
                                title = stringResource(id = R.string.dolby_mid),
                                subtitle = stringResource(id = R.string.dolby_mid_summary),
                                checked = state.midLevel > 0,
                                enabled = state.enabled,
                                onCheckedChange = { enabled ->
                                    onMidLevel(if (enabled) MID_DEFAULT else 0)
                                },
                            )
                            AnimatedVisibility(
                                visible = state.midLevel > 0,
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically(),
                            ) {
                                AdvancedSliderRow(
                                    title = stringResource(id = R.string.dolby_mid_level),
                                    value = state.midLevel,
                                    valueRange = 0..100,
                                    steps = 19,
                                    enabled = state.enabled,
                                    onValueChange = onMidLevel,
                                )
                            }

                            SwitchRow(
                                icon = R.drawable.ic_eq_curve,
                                title = stringResource(id = R.string.dolby_treble),
                                subtitle = stringResource(id = R.string.dolby_treble_summary),
                                checked = state.trebleLevel > 0,
                                enabled = state.enabled,
                                onCheckedChange = { enabled ->
                                    onTrebleLevel(if (enabled) TREBLE_DEFAULT else 0)
                                },
                            )
                            AnimatedVisibility(
                                visible = state.trebleLevel > 0,
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically(),
                            ) {
                                AdvancedSliderRow(
                                    title = stringResource(id = R.string.dolby_treble_level),
                                    value = state.trebleLevel,
                                    valueRange = 0..100,
                                    steps = 19,
                                    enabled = state.enabled,
                                    onValueChange = onTrebleLevel,
                                )
                            }
                        }

                        SectionLabel(
                            title = stringResource(id = R.string.dolby_section_advanced),
                            meta = state.profileName,
                        )
                        SettingsGroup {
                            AdvancedSliderRow(
                                title = stringResource(id = R.string.dolby_volume_leveler_amount),
                                subtitle =
                                    stringResource(id = R.string.dolby_volume_leveler_amount_summary),
                                value = state.volumeLevelerAmount,
                                valueRange = 0..10,
                                steps = 9,
                                enabled = state.enabled && state.volumeLeveler,
                                onValueChange = onVolumeLevelerAmount,
                            )
                            AdvancedSliderRow(
                                title = stringResource(id = R.string.dolby_ieq_amount),
                                subtitle = stringResource(id = R.string.dolby_ieq_amount_summary),
                                value = state.ieqAmount,
                                valueRange = 0..16,
                                steps = 15,
                                enabled = state.enabled && state.ieq > 0,
                                onValueChange = onIeqAmount,
                            )
                            AdvancedSliderRow(
                                title = stringResource(id = R.string.dolby_dialogue_ducking),
                                subtitle =
                                    stringResource(id = R.string.dolby_dialogue_ducking_summary),
                                value = state.dialogueDucking,
                                valueRange = 0..16,
                                steps = 15,
                                enabled = state.enabled && state.dialogue > 0,
                                onValueChange = onDialogueDucking,
                            )
                            SwitchRow(
                                icon = R.drawable.ic_bass,
                                title = stringResource(id = R.string.dolby_virtual_bass),
                                subtitle = stringResource(id = R.string.dolby_virtual_bass_summary),
                                checked = state.virtualBass,
                                enabled = state.enabled,
                                onCheckedChange = onVirtualBass,
                            )
                            SwitchRow(
                                icon = R.drawable.ic_volume_leveler,
                                title = stringResource(id = R.string.dolby_reverb_suppression),
                                subtitle =
                                    stringResource(id = R.string.dolby_reverb_suppression_summary),
                                checked = state.reverbSuppression,
                                enabled = state.enabled,
                                onCheckedChange = onReverbSuppression,
                            )
                            AnimatedVisibility(
                                visible = state.reverbSuppression,
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically(),
                            ) {
                                AdvancedSliderRow(
                                    title = stringResource(id = R.string.dolby_reverb_amount),
                                    subtitle =
                                        stringResource(id = R.string.dolby_reverb_amount_summary),
                                    value = state.reverbAmount,
                                    valueRange = 0..9,
                                    steps = 8,
                                    enabled = state.enabled,
                                    onValueChange = onReverbAmount,
                                )
                            }
                        }

                        SectionLabel(
                            title = stringResource(id = R.string.dolby_section_lab),
                            meta = "",
                        )
                        TuningLabCard(
                            labParams = state.labParams,
                            labLoading = state.labLoading,
                            enabled = state.enabled,
                            onParamChange = onLabParam,
                            onReset = onResetLab,
                        )

                        ResetButton(enabled = state.enabled, onClick = { showReset = true })
                    }
                }
            }
        }
    }

    if (showReset) {
        ResetDialog(
            profileName = state.profileName,
            onConfirm = {
                showReset = false
                onReset()
            },
            onDismiss = { showReset = false },
        )
    }

    if (showCurve) {
        ChoiceDialog(
            title = stringResource(id = R.string.dolby_bass_curve),
            entries = curveEntries.toList(),
            selectedIndex = curveIndex,
            onSelect = { index -> onBassCurve(curveValues[index]) },
            onDismiss = { showCurve = false },
        )
    }
}

@Composable
private fun AdvancedHeader(onReset: () -> Unit, enabled: Boolean) {
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier =
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(id = R.string.dolby_advanced),
            fontSize = 28.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = (-0.5).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Box {
            DolbyTooltip(text = stringResource(id = R.string.dolby_more_options)) {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = stringResource(id = R.string.dolby_more_options),
                    )
                }
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(id = R.string.dolby_reset_profile)) },
                    enabled = enabled,
                    onClick = {
                        menuExpanded = false
                        onReset()
                    },
                )
            }
        }
    }
}

/**
 * Settings-style slider. The value is committed when the finger is lifted so dragging does not
 * flood the effect with writes, and haptics tick once per whole step.
 */
@Composable
private fun AdvancedSliderRow(
    title: String,
    value: Int,
    valueRange: IntRange,
    steps: Int,
    enabled: Boolean,
    onValueChange: (Int) -> Unit,
    subtitle: String? = null,
) {
    val colors = MaterialTheme.colorScheme
    val view = LocalView.current
    val current = value.coerceIn(valueRange.first, valueRange.last)
    var sliderValue by remember(current) { mutableStateOf(current.toFloat()) }
    var lastTick by remember(current) { mutableStateOf(current) }

    Column(
        modifier =
            Modifier.fillMaxWidth()
                .background(colors.surfaceContainer)
                .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        fontSize = 11.5.sp,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            ValuePill(text = sliderValue.roundToInt().toString())
        }
        ExpressiveSlider(
            value = sliderValue,
            onValueChange = {
                sliderValue = it
                val tick = it.roundToInt()
                if (tick != lastTick) {
                    lastTick = tick
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                }
            },
            onValueChangeFinished = {
                view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                onValueChange(sliderValue.roundToInt())
            },
            valueRange = valueRange.first.toFloat()..valueRange.last.toFloat(),
            steps = steps,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun TuningLabCard(
    labParams: Map<Int, Int>,
    labLoading: Boolean,
    enabled: Boolean,
    onParamChange: (Int, Int) -> Unit,
    onReset: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var expanded by remember { mutableStateOf(false) }

    Column(
        modifier =
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(colors.surfaceContainer),
    ) {
        Row(
            modifier =
                Modifier.fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RowIcon(R.drawable.ic_eq_curve)
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(id = R.string.dolby_tuning_lab),
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(id = R.string.dolby_tuning_lab_summary),
                    fontSize = 11.5.sp,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                if (labLoading && labParams.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        LoadingIndicator(modifier = Modifier.size(40.dp))
                    }
                } else if (labParams.isEmpty()) {
                    Text(
                        text = stringResource(id = R.string.dolby_tuning_lab_empty),
                        fontSize = 12.5.sp,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                } else {
                    labParams.toSortedMap().forEach { (paramId, value) ->
                        AdvancedSliderRow(
                            title = stringResource(id = R.string.dolby_tuning_lab_param, paramId),
                            value = value,
                            valueRange = 0..16,
                            steps = 15,
                            enabled = enabled,
                            onValueChange = { onParamChange(paramId, it) },
                        )
                    }
                    TextButton(
                        onClick = onReset,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    ) {
                        Text(stringResource(id = R.string.dolby_tuning_lab_reset))
                    }
                }
                Text(
                    text = stringResource(id = R.string.dolby_tuning_lab_footer),
                    fontSize = 11.5.sp,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
    }
}

private const val BASS_DEFAULT = 50
private const val MID_DEFAULT = 40
private const val TREBLE_DEFAULT = 30
