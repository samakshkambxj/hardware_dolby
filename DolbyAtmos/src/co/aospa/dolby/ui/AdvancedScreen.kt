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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
    onReset: () -> Unit,
) {
    var showReset by remember { mutableStateOf(false) }
    var showCurve by remember { mutableStateOf(false) }

    val curveEntries = stringArrayResource(id = R.array.dolby_bass_curve_entries)
    val curveValues = stringArrayResource(id = R.array.dolby_bass_curve_values).map { it.toInt() }
    val curveIndex = curveValues.indexOf(state.bassCurve)
    val curveLabel =
        if (curveIndex >= 0) curveEntries[curveIndex] else stringResource(R.string.dolby_unknown)

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            DolbyTopAppBar(
                title = stringResource(R.string.dolby_advanced),
                scrollBehavior = scrollBehavior,
                actions = {
                    AdvancedActions(onReset = { showReset = true }, enabled = state.enabled)
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { paddingValues ->
        Box(
            modifier = Modifier.padding(paddingValues).fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier =
                    Modifier.fillMaxHeight()
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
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
                            enter =
                                fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()) +
                                    expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()),
                            exit =
                                fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) +
                                    shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec()),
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
                            enter =
                                fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()) +
                                    expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()),
                            exit =
                                fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) +
                                    shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec()),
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
                            enter =
                                fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()) +
                                    expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()),
                            exit =
                                fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) +
                                    shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec()),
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
                            subtitle = stringResource(id = R.string.dolby_dialogue_ducking_summary),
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
                            subtitle = stringResource(id = R.string.dolby_reverb_suppression_summary),
                            checked = state.reverbSuppression,
                            enabled = state.enabled,
                            onCheckedChange = onReverbSuppression,
                        )
                        AnimatedVisibility(
                            visible = state.reverbSuppression,
                            enter =
                                fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()) +
                                    expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()),
                            exit =
                                fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) +
                                    shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec()),
                        ) {
                            AdvancedSliderRow(
                                title = stringResource(id = R.string.dolby_reverb_amount),
                                subtitle = stringResource(id = R.string.dolby_reverb_amount_summary),
                                value = state.reverbAmount,
                                valueRange = 0..9,
                                steps = 8,
                                enabled = state.enabled,
                                onValueChange = onReverbAmount,
                            )
                        }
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
            descriptions =
                listOf(
                    stringResource(R.string.dolby_bass_curve_balanced_summary),
                    stringResource(R.string.dolby_bass_curve_sub_boost_summary),
                    stringResource(R.string.dolby_bass_curve_punch_summary),
                ),
            iconRes = R.drawable.ic_bass,
            selectedIndex = curveIndex,
            onSelect = { index -> onBassCurve(curveValues[index]) },
            onDismiss = { showCurve = false },
        )
    }
}

@Composable
private fun AdvancedActions(onReset: () -> Unit, enabled: Boolean) {
    var menuExpanded by remember { mutableStateOf(false) }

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
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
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

private const val BASS_DEFAULT = 50
private const val MID_DEFAULT = 40
private const val TREBLE_DEFAULT = 30
