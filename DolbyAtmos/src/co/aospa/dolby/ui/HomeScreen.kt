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
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import co.aospa.dolby.R
import kotlin.math.roundToInt

private data class IeqOption(
    val value: Int,
    val labelRes: Int,
    val iconRes: Int,
)

private val IEQ_OPTIONS =
    listOf(
        IeqOption(0, R.string.dolby_off, R.drawable.ic_ieq_off),
        IeqOption(1, R.string.dolby_balanced, R.drawable.ic_ieq_balanced),
        IeqOption(2, R.string.dolby_warm, R.drawable.ic_ieq_warm),
        IeqOption(3, R.string.dolby_detailed, R.drawable.ic_ieq_detailed),
    )

@Composable
fun HomeScreen(
    state: DolbyUiState,
    scrollState: ScrollState = rememberScrollState(),
    onToggle: (Boolean) -> Unit,
    onProfile: (Int) -> Unit,
    onIeq: (Int) -> Unit,
    onDialogue: (Int) -> Unit,
    onBass: (Boolean) -> Unit,
    onVolumeLeveler: (Boolean) -> Unit,
    onSpeakerVirtualizer: (Boolean) -> Unit,
    onHeadphoneVirtualizer: (Boolean) -> Unit,
    onStereo: (Int) -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenAppProfiles: () -> Unit,
    onReset: () -> Unit,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
) {
    var showReset by remember { mutableStateOf(false) }
    val profileLabel = state.profileName.ifBlank { stringResource(R.string.dolby_unknown) }
    val deviceLabel =
        state.deviceName.ifBlank {
            stringResource(
                if (state.isOnSpeaker) R.string.dolby_phone_speaker else R.string.dolby_headphones
            )
        }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            DolbyTopAppBar(
                title = stringResource(R.string.dolby_title),
                scrollBehavior = scrollBehavior,
                actions = {
                    HomeActions(
                        onOpenEqualizer = onOpenEqualizer,
                        onReset = { showReset = true },
                        enabled = state.enabled,
                    )
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { paddingValues ->
        Box(
            modifier = Modifier.padding(paddingValues).fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxHeight().widthIn(max = 640.dp).fillMaxWidth(),
            ) {
                Column(
                    modifier =
                        Modifier.fillMaxSize()
                            .verticalScroll(scrollState)
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 104.dp),
                ) {
                    DolbyMainCard(
                        enabled = state.dsOn,
                        onEnabledChange = onToggle,
                        statusText =
                            if (state.dsOn) {
                                stringResource(R.string.dolby_on_with_profile, profileLabel)
                            } else {
                                stringResource(R.string.dolby_off)
                            },
                        outputDeviceText = deviceLabel,
                        outputDeviceIcon =
                            if (state.isOnSpeaker) {
                                Icons.Rounded.Speaker
                            } else {
                                Icons.Rounded.Headphones
                            },
                        presetGains = state.presetGains,
                    )

                    Column(Modifier.alpha(if (state.enabled) 1f else 0.38f)) {
                        Spacer(Modifier.height(20.dp))
                        ProfileCarousel(
                            currentProfile = state.profile,
                            onProfileChange = onProfile,
                            enabled = state.enabled,
                        )

                        SectionLabel(
                            title = stringResource(id = R.string.dolby_section_sound),
                            meta = state.profileName,
                        )
                        SoundCard(
                            state = state,
                            onIeq = onIeq,
                            onDialogue = onDialogue,
                            onBass = onBass,
                            onVolumeLeveler = onVolumeLeveler,
                            onOpenEqualizer = onOpenEqualizer,
                        )

                        SectionLabel(
                            title = stringResource(id = R.string.dolby_section_devices),
                            meta = state.deviceName,
                        )
                        DeviceCard(
                            state = state,
                            onSpeakerVirtualizer = onSpeakerVirtualizer,
                            onHeadphoneVirtualizer = onHeadphoneVirtualizer,
                            onStereo = onStereo,
                        )

                        SectionLabel(
                            title = stringResource(R.string.dolby_section_apps),
                            meta = stringResource(R.string.app_profiles_section_meta),
                        )
                        AppProfileSettingsCard(onManageClick = onOpenAppProfiles)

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
}

@Composable
private fun HomeActions(
    onOpenEqualizer: () -> Unit,
    onReset: () -> Unit,
    enabled: Boolean,
) {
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
                text = { Text(stringResource(id = R.string.dolby_preset)) },
                enabled = enabled,
                onClick = {
                    menuExpanded = false
                    onOpenEqualizer()
                },
            )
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

@Composable
private fun SoundCard(
    state: DolbyUiState,
    onIeq: (Int) -> Unit,
    onDialogue: (Int) -> Unit,
    onBass: (Boolean) -> Unit,
    onVolumeLeveler: (Boolean) -> Unit,
    onOpenEqualizer: () -> Unit,
) {
    val unknown = stringResource(id = R.string.dolby_unknown)
    val ieqEntries = stringArrayResource(id = R.array.dolby_ieq_entries)
    val dialogueEntries = stringArrayResource(id = R.array.dolby_dialogue_entries)
    val dialogueValues = stringArrayResource(id = R.array.dolby_dialogue_values).map { it.toInt() }

    val ieqLabel = ieqEntries.getOrElse(state.ieq) { unknown }
    val dialogueIndex = dialogueValues.indexOf(state.dialogue)
    val dialogueLabel = if (dialogueIndex >= 0) dialogueEntries[dialogueIndex] else unknown

    var showDialogue by remember { mutableStateOf(false) }

    SettingsGroup {
        IeqGroup(state = state, label = ieqLabel, onIeq = onIeq)

        ActionRow(
            icon = R.drawable.ic_eq_curve,
            title = stringResource(id = R.string.dolby_preset),
            subtitle =
                stringResource(
                    id = R.string.dolby_graphic_equalizer_summary,
                    state.presetName.ifBlank { unknown },
                ),
            active = state.enabled,
            enabled = state.enabled,
            onClick = onOpenEqualizer,
            trailing = {
                Sparkline(gains = state.presetGains)
                Spacer(Modifier.width(4.dp))
                Chevron()
            },
        )

        SwitchRow(
            icon = R.drawable.ic_bass,
            title = stringResource(id = R.string.dolby_bass_enhancer),
            subtitle = stringResource(id = R.string.dolby_bass_enhancer_summary),
            checked = state.bass,
            enabled = state.enabled,
            onCheckedChange = onBass,
        )

        ActionRow(
            icon = R.drawable.ic_dialogue,
            title = stringResource(id = R.string.dolby_dialogue_enhancer),
            subtitle = stringResource(id = R.string.dolby_dialogue_enhancer_summary),
            active = state.dialogue > 0,
            enabled = state.enabled,
            onClick = { showDialogue = true },
            trailing = {
                ValuePill(text = dialogueLabel)
                Chevron()
            },
        )

        SwitchRow(
            icon = R.drawable.ic_volume_leveler,
            title = stringResource(id = R.string.dolby_volume_leveler),
            subtitle = stringResource(id = R.string.dolby_volume_leveler_summary),
            checked = state.volumeLeveler,
            enabled = state.enabled,
            onCheckedChange = onVolumeLeveler,
        )
    }

    if (showDialogue) {
        ChoiceDialog(
            title = stringResource(id = R.string.dolby_dialogue_enhancer),
            entries = dialogueEntries.toList(),
            descriptions =
                listOf(
                    stringResource(R.string.dolby_dialogue_level_off_summary),
                    stringResource(R.string.dolby_dialogue_level_low_summary),
                    stringResource(R.string.dolby_dialogue_level_medium_summary),
                    stringResource(R.string.dolby_dialogue_level_high_summary),
                    stringResource(R.string.dolby_dialogue_level_max_summary),
                ),
            iconRes = R.drawable.ic_dialogue,
            selectedIndex = dialogueIndex,
            onSelect = { index -> onDialogue(dialogueValues[index]) },
            onDismiss = { showDialogue = false },
        )
    }
}

@Composable
private fun IeqGroup(state: DolbyUiState, label: String, onIeq: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val view = LocalView.current

    Column(Modifier.fillMaxWidth().background(colors.surfaceContainer)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RowIcon(
                icon = R.drawable.ic_equalizer,
                active = state.enabled,
                enabled = state.enabled,
            )
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(id = R.string.dolby_ieq),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Row(
            modifier =
                Modifier.fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, bottom = 14.dp)
                    .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        ) {
            IEQ_OPTIONS.forEachIndexed { index, option ->
                val selected = state.ieq == option.value
                ToggleButton(
                    checked = selected,
                    enabled = state.enabled,
                    onCheckedChange = { checked ->
                        if (checked && !selected) {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onIeq(option.value)
                        }
                    },
                    modifier = Modifier.weight(1f).height(72.dp),
                    shapes =
                        when (index) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            IEQ_OPTIONS.lastIndex ->
                                ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        },
                    colors =
                        ToggleButtonDefaults.toggleButtonColors(
                            containerColor = colors.surface,
                            contentColor = colors.onSurfaceVariant,
                            checkedContainerColor = colors.primaryContainer,
                            checkedContentColor = colors.onPrimaryContainer,
                        ),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            painter = painterResource(id = option.iconRes),
                            contentDescription = null,
                            tint = if (selected) colors.primary else colors.onSurfaceVariant,
                            modifier = Modifier.size(26.dp),
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = stringResource(id = option.labelRes),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceCard(
    state: DolbyUiState,
    onSpeakerVirtualizer: (Boolean) -> Unit,
    onHeadphoneVirtualizer: (Boolean) -> Unit,
    onStereo: (Int) -> Unit,
) {
    val connect = stringResource(id = R.string.dolby_connect_headphones)

    SettingsGroup {
        SwitchRow(
            icon = R.drawable.ic_phone,
            title = stringResource(id = R.string.dolby_spk_virtualizer),
            subtitle = stringResource(id = R.string.dolby_spk_virtualizer_summary),
            checked = state.speakerVirtualizer,
            enabled = state.enabled,
            onCheckedChange = onSpeakerVirtualizer,
        )

        SwitchRow(
            icon = R.drawable.ic_headphones,
            title = stringResource(id = R.string.dolby_hp_virtualizer),
            subtitle =
                if (state.isOnSpeaker) {
                    connect
                } else {
                    stringResource(id = R.string.dolby_hp_virtualizer_summary)
                },
            checked = state.headphoneVirtualizer,
            enabled = state.enabled && !state.isOnSpeaker,
            onCheckedChange = onHeadphoneVirtualizer,
        )

        if (state.stereoSupported && !state.isOnSpeaker) {
            StrengthRow(
                value = state.stereo,
                enabled = state.enabled && state.headphoneVirtualizer,
                onValueChange = onStereo,
            )
        }
    }
}

/**
 * Single-choice sheet, the way Settings renders a list of levels: radio rows, no confirm button,
 * the value applies as soon as it is picked.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChoiceDialog(
    title: String,
    entries: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
    descriptions: List<String> = emptyList(),
    @DrawableRes iconRes: Int? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val colors = MaterialTheme.colorScheme

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceContainerLow,
    ) {
        Column(
            modifier =
                Modifier.fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (iconRes != null) {
                    Surface(
                        modifier = Modifier.size(48.dp),
                        shape = MaterialShapes.Cookie9Sided.toShape(),
                        color = colors.primaryContainer,
                        contentColor = colors.onPrimaryContainer,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(iconRes),
                                contentDescription = null,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                }
                Column {
                    Text(text = title, style = MaterialTheme.typography.titleLargeEmphasized)
                    entries.getOrNull(selectedIndex)?.let { selected ->
                        Text(
                            text = stringResource(R.string.dolby_current_choice, selected),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            }
            Column(
                modifier = Modifier.fillMaxWidth().selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                entries.forEachIndexed { index, label ->
                    val selected = index == selectedIndex
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color =
                            if (selected) colors.primaryContainer else colors.surfaceContainerHigh,
                        contentColor =
                            if (selected) colors.onPrimaryContainer else colors.onSurface,
                    ) {
                        Row(
                            modifier =
                                Modifier.fillMaxWidth()
                                    .selectable(
                                        selected = selected,
                                        role = Role.RadioButton,
                                        onClick = {
                                            onSelect(index)
                                            onDismiss()
                                        },
                                    )
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = selected, onClick = null)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = label,
                                    style =
                                        if (selected) {
                                            MaterialTheme.typography.titleSmallEmphasized
                                        } else {
                                            MaterialTheme.typography.titleSmall
                                        },
                                )
                                descriptions.getOrNull(index)?.let { description ->
                                    Text(
                                        text = description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color =
                                            if (selected) {
                                                colors.onPrimaryContainer.copy(alpha = 0.8f)
                                            } else {
                                                colors.onSurfaceVariant
                                            },
                                    )
                                }
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = colors.primary,
                                )
                            }
                        }
                    }
                }
            }
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.End).padding(top = 8.dp),
            ) {
                Text(stringResource(id = android.R.string.cancel))
            }
        }
    }
}

@Composable
internal fun SettingsGroup(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            content = content,
        )
    }
}

/**
 * Headphone surround strength. The effect exposes this as a continuous 4..64 value, so it is
 * rendered as a slider instead of a fixed Low/Medium/High/Max list. That keeps the current value
 * visible for every possible value rather than falling back to "Unknown" for anything outside the
 * four presets. The value is committed when the user lifts their finger to avoid a burst of effect
 * writes while dragging.
 */
@Composable
private fun StrengthRow(
    value: Int,
    enabled: Boolean,
    onValueChange: (Int) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val view = LocalView.current
    val current = value.coerceIn(STRENGTH_MIN, STRENGTH_MAX)
    var sliderValue by remember(current) { mutableStateOf(current.toFloat()) }
    // Haptic ticks once per whole step, not on every pixel of the drag.
    var lastTick by remember(current) { mutableStateOf(current) }
    val shown = sliderValue.roundToInt()

    Column(
        modifier =
            Modifier.fillMaxWidth()
                .background(colors.surfaceContainer)
                .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(id = R.string.dolby_hp_virtualizer_strength),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(id = R.string.dolby_hp_virtualizer_strength_summary),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            ValuePill(text = shown.toString())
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
            valueRange = STRENGTH_MIN.toFloat()..STRENGTH_MAX.toFloat(),
            steps = STRENGTH_MAX - STRENGTH_MIN - 1,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private const val STRENGTH_MIN = 4
private const val STRENGTH_MAX = 64

@Composable
internal fun SwitchRow(
    @DrawableRes icon: Int,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme

    Row(
        modifier =
            Modifier.fillMaxWidth()
                .background(colors.surfaceContainer)
                .toggleable(
                    value = checked,
                    enabled = enabled,
                    role = Role.Switch,
                    onValueChange = onCheckedChange,
                )
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowIcon(icon = icon, active = checked, enabled = enabled)
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
internal fun ActionRow(
    @DrawableRes icon: Int,
    title: String,
    subtitle: String,
    enabled: Boolean,
    onClick: () -> Unit,
    active: Boolean = false,
    trailing: @Composable RowScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme

    Row(
        modifier =
            Modifier.fillMaxWidth()
                .background(colors.surfaceContainer)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowIcon(icon = icon, active = active, enabled = enabled)
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(12.dp))
        trailing()
    }
}

@Composable
internal fun RowIcon(
    @DrawableRes icon: Int,
    active: Boolean = false,
    enabled: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    val accented = active && enabled
    val iconShape =
        if (accented) {
            rememberMorphingShape(durationMillis = 650, variant = icon)
        } else {
            RoundedCornerShape(13.dp)
        }
    Box(
        modifier =
            Modifier.size(38.dp)
                .clip(iconShape)
                .background(if (accented) colors.primaryContainer else colors.surface),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(id = icon),
            contentDescription = null,
            tint = if (accented) colors.primary else colors.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
internal fun ValuePill(text: String) {
    val colors = MaterialTheme.colorScheme
    val motionScheme = MaterialTheme.motionScheme
    Surface(
        shape = CircleShape,
        color = colors.surface,
        contentColor = colors.onSurface,
        shadowElevation = 1.dp,
    ) {
        AnimatedContent(
            targetState = text,
            transitionSpec = {
                val spatial = motionScheme.fastSpatialSpec<IntOffset>()
                val effects = motionScheme.fastEffectsSpec<Float>()
                (slideInVertically(spatial) { height -> height / 2 } + fadeIn(effects))
                    .togetherWith(
                        slideOutVertically(spatial) { height -> -height / 2 } + fadeOut(effects)
                    )
            },
            contentAlignment = Alignment.Center,
            label = "value_pill",
        ) { value ->
            Text(
                text = value,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

@Composable
internal fun Chevron() {
    Icon(
        painter = painterResource(id = R.drawable.ic_chevron_right),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(19.dp),
    )
}

@Composable
private fun Sparkline(gains: List<Int>) {
    val color = MaterialTheme.colorScheme.primary
    Canvas(Modifier.width(58.dp).height(24.dp)) {
        if (gains.isEmpty()) return@Canvas
        val path = Path()
        val step = size.width / (gains.size - 1).coerceAtLeast(1)
        gains.forEachIndexed { index, gain ->
            val x = index * step
            val y =
                size.height / 2f -
                    (gain.coerceIn(-100, 100) / 100f) * (size.height / 2f - 2.dp.toPx())
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
internal fun ResetButton(enabled: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().height(48.dp),
        colors =
            ButtonDefaults.textButtonColors(
                contentColor = colors.error,
                disabledContentColor = colors.error.copy(alpha = 0.38f),
            ),
    ) {
        Icon(
            painter = painterResource(id = R.drawable.reset_settings_24px),
            contentDescription = null,
            modifier = Modifier.size(19.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = stringResource(id = R.string.dolby_reset_profile),
            style = MaterialTheme.typography.labelLargeEmphasized,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
internal fun SectionLabel(title: String, meta: String) {
    Row(
        modifier =
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 24.dp, bottom = 10.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmallEmphasized,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = meta,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 180.dp),
        )
    }
}

@Composable
internal fun ResetDialog(profileName: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Surface(
                modifier = Modifier.size(60.dp),
                shape = MaterialShapes.Cookie9Sided.toShape(),
                color = colors.errorContainer,
                contentColor = colors.onErrorContainer,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(id = R.drawable.reset_settings_24px),
                        contentDescription = null,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
        },
        title = {
            Text(
                text = stringResource(id = R.string.dolby_reset_profile_title, profileName),
                style = MaterialTheme.typography.headlineSmallEmphasized,
            )
        },
        text = {
            Text(
                text = stringResource(id = R.string.dolby_reset_profile_message),
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = CircleShape,
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = colors.error,
                        contentColor = colors.onError,
                    ),
            ) {
                Text(
                    text = stringResource(id = R.string.dolby_reset),
                    style = MaterialTheme.typography.labelLargeEmphasized,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shape = CircleShape) {
                Text(text = stringResource(id = android.R.string.cancel))
            }
        },
        containerColor = colors.surfaceContainerHigh,
        shape = MaterialTheme.shapes.extraLarge,
    )
}
