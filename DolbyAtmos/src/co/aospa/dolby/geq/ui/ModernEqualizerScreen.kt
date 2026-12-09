/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 *           (C) 2026 samakshkambxj
 *
 * SPDX-License-Identifier: Apache-2.0
 */

@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package co.aospa.dolby.geq.ui

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.ImportExport
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import co.aospa.dolby.R
import co.aospa.dolby.geq.PresetImportExportActivity
import co.aospa.dolby.geq.data.BandGain
import co.aospa.dolby.geq.data.BandMode
import co.aospa.dolby.geq.data.Preset
import co.aospa.dolby.ui.DolbyTopAppBar
import co.aospa.dolby.ui.DolbyTooltip
import co.aospa.dolby.ui.ExpressiveEmptyState
import co.aospa.dolby.ui.ExpressiveSlider
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

enum class EqualizerViewMode {
    CURVE,
    SLIDERS,
}

private enum class PresetFilter {
    ALL,
    STOCK,
    CUSTOM,
    AUTOEQ,
}

@Composable
fun ModernEqualizerScreen(
    viewModel: EqualizerViewModel,
    enabled: Boolean = true,
    scrollState: ScrollState = rememberScrollState(),
    bottomPadding: Dp = 0.dp,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val presets by viewModel.presets.collectAsState()
    val preset by viewModel.preset.collectAsState()
    val reloading by viewModel.reloading.collectAsState()
    val bandMode by viewModel.bandMode.collectAsState()
    val bandGains = remember(preset.bandGains, bandMode) { bandMode.project(preset.bandGains) }

    var showActions by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var showManagePresets by remember { mutableStateOf(false) }
    var showAutoEqDialog by remember { mutableStateOf(false) }
    var viewMode by remember { mutableStateOf(EqualizerViewMode.CURVE) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val savedMessage = stringResource(R.string.dolby_preset_saved)
    val deletedMessage = stringResource(R.string.dolby_preset_deleted)
    val gainsResetMessage = stringResource(R.string.dolby_gains_reset)
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier =
            modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = 96.dp),
            )
        },
        topBar = {
            DolbyTopAppBar(
                title = stringResource(R.string.dolby_preset),
                subtitle = preset.name,
                scrollBehavior = scrollBehavior,
                actions = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AnimatedVisibility(visible = reloading) {
                            LoadingIndicator(
                                modifier = Modifier.padding(end = 8.dp).size(24.dp),
                            )
                        }
                        DolbyTooltip(text = stringResource(R.string.preset_import_export)) {
                            IconButton(
                                onClick = {
                                    context.startActivity(
                                        Intent(context, PresetImportExportActivity::class.java)
                                    )
                                },
                                enabled = enabled,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ImportExport,
                                    contentDescription =
                                        stringResource(R.string.preset_import_export),
                                )
                            }
                        }
                        DolbyTooltip(text = stringResource(R.string.dolby_autoeq_title)) {
                            IconButton(
                                onClick = { showAutoEqDialog = true },
                                enabled = enabled,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Headphones,
                                    contentDescription = stringResource(R.string.dolby_autoeq_title),
                                )
                            }
                        }
                        Box(modifier = Modifier.padding(end = 8.dp)) {
                        SplitButtonLayout(
                            leadingButton = {
                                DolbyTooltip(
                                    text = stringResource(R.string.dolby_save_preset)
                                ) {
                                    SplitButtonDefaults.TonalLeadingButton(
                                        enabled = enabled,
                                        onClick = { showSaveDialog = true },
                                        colors =
                                            ButtonDefaults.filledTonalButtonColors(
                                                containerColor =
                                                    MaterialTheme.colorScheme.surfaceContainerHigh,
                                                contentColor = MaterialTheme.colorScheme.onSurface,
                                            ),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Save,
                                            contentDescription =
                                                stringResource(R.string.dolby_save_preset),
                                            modifier =
                                                Modifier.size(SplitButtonDefaults.LeadingIconSize),
                                        )
                                    }
                                }
                            },
                            trailingButton = {
                                DolbyTooltip(
                                    text = stringResource(R.string.dolby_more_options)
                                ) {
                                    SplitButtonDefaults.TonalTrailingButton(
                                        enabled = enabled,
                                        checked = showActions,
                                        onCheckedChange = { showActions = it },
                                        colors =
                                            ButtonDefaults.filledTonalButtonColors(
                                                containerColor =
                                                    MaterialTheme.colorScheme.surfaceContainerHigh,
                                                contentColor = MaterialTheme.colorScheme.onSurface,
                                            ),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.MoreVert,
                                            contentDescription =
                                                stringResource(R.string.dolby_more_options),
                                            modifier =
                                                Modifier.size(SplitButtonDefaults.TrailingIconSize),
                                        )
                                    }
                                }
                            },
                        )
                        DropdownMenu(
                            expanded = showActions,
                            onDismissRequest = { showActions = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.dolby_geq_reset_gains)) },
                                leadingIcon = { Icon(Icons.Rounded.RestartAlt, null) },
                                onClick = {
                                    showActions = false
                                    showResetDialog = true
                                },
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(stringResource(R.string.dolby_geq_manage_presets))
                                },
                                leadingIcon = { Icon(Icons.Rounded.LibraryMusic, null) },
                                onClick = {
                                    showActions = false
                                    showManagePresets = true
                                },
                            )
                            if (preset.isUserDefined) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(R.string.dolby_geq_delete_preset),
                                            color = MaterialTheme.colorScheme.error,
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Delete,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                        )
                                    },
                                    onClick = {
                                        showActions = false
                                        showDeleteDialog = true
                                    },
                                )
                            }
                        }
                        }
                    }
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { paddingValues ->
        Box(
            modifier = Modifier.padding(paddingValues).fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            ModernEqualizerContent(
                presets = presets,
                preset = preset,
                bandMode = bandMode,
                bandGains = bandGains,
                enabled = enabled,
                scrollState = scrollState,
                viewMode = viewMode,
                onViewModeChange = { viewMode = it },
                onPresetSelected = viewModel::setPreset,
                onBandGainChange = viewModel::setGain,
                onBandModeChange = viewModel::setBandMode,
                bottomPadding = bottomPadding,
                modifier = Modifier.fillMaxHeight().widthIn(max = 640.dp).fillMaxWidth(),
            )
        }
    }

    if (showSaveDialog) {
        SavePresetDialog(
            onSave = { name ->
                val result = viewModel.createNewPreset(name)
                if (result == null) {
                    scope.launch { snackbarHostState.showSnackbar(savedMessage) }
                }
                result
            },
            onDismiss = { showSaveDialog = false },
        )
    }

    if (showDeleteDialog && preset.isUserDefined) {
        ModernConfirmDialog(
            title = stringResource(R.string.dolby_geq_delete_preset),
            message = stringResource(R.string.dolby_geq_delete_preset_prompt),
            icon = Icons.Rounded.Delete,
            isDestructive = true,
            onConfirm = {
                viewModel.deletePreset(preset)
                showDeleteDialog = false
                scope.launch { snackbarHostState.showSnackbar(deletedMessage) }
            },
            onDismiss = { showDeleteDialog = false },
        )
    }

    if (showResetDialog) {
        ModernConfirmDialog(
            title = stringResource(R.string.dolby_geq_reset_gains),
            message = stringResource(R.string.dolby_geq_reset_gains_prompt),
            icon = Icons.Rounded.RestartAlt,
            isDestructive = true,
            onConfirm = {
                viewModel.reset()
                showResetDialog = false
                scope.launch { snackbarHostState.showSnackbar(gainsResetMessage) }
            },
            onDismiss = { showResetDialog = false },
        )
    }

    if (showManagePresets) {
        ManagePresetsSheet(
            presets = presets.filter { it.isUserDefined },
            currentPreset = preset,
            onDelete = { presetToDelete ->
                viewModel.deletePreset(presetToDelete)
                scope.launch { snackbarHostState.showSnackbar(deletedMessage) }
            },
            onDismiss = { showManagePresets = false },
        )
    }

    if (showAutoEqDialog) {
        AutoEqSelectionDialog(
            viewModel = viewModel,
            onDismiss = { showAutoEqDialog = false },
        )
    }
}

@Composable
private fun ManagePresetsSheet(
    presets: List<Preset>,
    currentPreset: Preset,
    onDelete: (Preset) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = MaterialTheme.colorScheme

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceContainerLow,
    ) {
        Column(
            modifier =
                Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.dolby_geq_manage_presets),
                style = MaterialTheme.typography.titleLargeEmphasized,
            )
            Text(
                text = stringResource(R.string.dolby_geq_swipe_to_delete),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
            if (presets.isEmpty()) {
                Text(
                    text = stringResource(R.string.dolby_geq_no_custom_presets),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            } else {
                presets.forEach { item ->
                    key(item.name) {
                        val dismissState =
                            rememberSwipeToDismissBoxState(
                                confirmValueChange = { value ->
                                    if (value == SwipeToDismissBoxValue.EndToStart) {
                                        onDelete(item)
                                        true
                                    } else {
                                        false
                                    }
                                }
                            )
                        SwipeToDismissBox(
                            state = dismissState,
                            enableDismissFromStartToEnd = false,
                            modifier = Modifier.clip(RoundedCornerShape(20.dp)),
                            backgroundContent = {
                                Box(
                                    modifier =
                                        Modifier.fillMaxSize()
                                            .background(colors.errorContainer)
                                            .padding(horizontal = 20.dp),
                                    contentAlignment = Alignment.CenterEnd,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = null,
                                        tint = colors.onErrorContainer,
                                    )
                                }
                            },
                        ) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                color = colors.surfaceContainerHigh,
                            ) {
                                Row(
                                    modifier =
                                        Modifier.fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = colors.primaryContainer,
                                        modifier = Modifier.size(32.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.Person,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                                tint = colors.onPrimaryContainer,
                                            )
                                        }
                                    }
                                    Text(
                                        text = item.name,
                                        style =
                                            if (item.name == currentPreset.name) {
                                                MaterialTheme.typography.titleSmallEmphasized
                                            } else {
                                                MaterialTheme.typography.titleSmall
                                            },
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (item.name == currentPreset.name) {
                                        Text(
                                            text = stringResource(R.string.dolby_geq_preset),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.primary,
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription =
                                            stringResource(R.string.dolby_geq_delete_preset),
                                        tint = colors.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModernEqualizerContent(
    presets: List<Preset>,
    preset: Preset,
    bandMode: BandMode,
    bandGains: List<BandGain>,
    enabled: Boolean,
    scrollState: ScrollState,
    viewMode: EqualizerViewMode,
    onViewModeChange: (EqualizerViewMode) -> Unit,
    onPresetSelected: (Preset) -> Unit,
    onBandGainChange: (Int, Int) -> Unit,
    onBandModeChange: (BandMode) -> Unit,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
) {
    val isFlatPreset = preset.name == stringResource(R.string.dolby_preset_default)
    val isBandModeCompatible = preset.bandMode == bandMode
    val canEdit = enabled && (isBandModeCompatible || isFlatPreset)
    val isActive = canEdit && !isFlatPreset
    var searchQuery by remember { mutableStateOf("") }
    var presetFilter by remember { mutableStateOf(PresetFilter.ALL) }
    val filteredPresets =
        remember(presets, searchQuery, presetFilter) {
            presets.filter { item ->
                val isAutoEq = item.name.startsWith("AutoEQ:", ignoreCase = true)
                val matchesFilter =
                    when (presetFilter) {
                        PresetFilter.ALL -> true
                        PresetFilter.STOCK -> !item.isUserDefined
                        PresetFilter.CUSTOM -> item.isUserDefined && !isAutoEq
                        PresetFilter.AUTOEQ -> isAutoEq
                    }
                matchesFilter && item.name.contains(searchQuery, ignoreCase = true)
            }
        }

    Column(
        modifier =
            modifier.fillMaxSize().verticalScroll(scrollState).padding(
                start = 20.dp,
                top = 8.dp,
                end = 20.dp,
                bottom = bottomPadding,
            ).alpha(if (enabled) 1f else 0.38f),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        PresetSearchAndFilters(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            selectedFilter = presetFilter,
            onFilterChange = { presetFilter = it },
        )

        if (filteredPresets.isEmpty()) {
            ExpressiveEmptyState(
                icon = Icons.Rounded.SearchOff,
                title = stringResource(R.string.preset_search_no_results),
            )
        } else {
            PresetHeroCard(
                presets = filteredPresets,
                currentPreset = preset,
                customPresetCount = presets.count { it.isUserDefined },
                enabled = enabled,
                isActive = enabled,
                onPresetSelected = onPresetSelected,
            )
        }

        AnimatedVisibility(
            visible = !isBandModeCompatible && !isFlatPreset,
            enter =
                fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()) +
                    expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()),
            exit =
                fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) +
                    shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec()),
        ) {
            BandModeMismatchCard(
                presetMode = preset.bandMode,
                currentMode = bandMode,
                enabled = enabled,
                onSwitch = { onBandModeChange(preset.bandMode) },
            )
        }

        EqualizerViewModeSwitcher(
            viewMode = viewMode,
            onViewModeChange = onViewModeChange,
            enabled = enabled,
        )

        val viewTransitionSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
        AnimatedContent(
            targetState = viewMode,
            transitionSpec = {
                fadeIn(animationSpec = viewTransitionSpec) togetherWith
                    fadeOut(animationSpec = viewTransitionSpec)
            },
            label = "equalizer_view_transition",
        ) { mode ->
            when (mode) {
                EqualizerViewMode.CURVE ->
                    CurveViewContent(
                        bandGains = bandGains,
                        onBandGainChange = onBandGainChange,
                        canEdit = canEdit,
                        isActive = isActive,
                    )
                EqualizerViewMode.SLIDERS ->
                    SlidersViewContent(
                        bandGains = bandGains,
                        onBandGainChange = onBandGainChange,
                        canEdit = canEdit,
                    )
            }
        }

        BandModeSelector(currentMode = bandMode, onModeChange = onBandModeChange, enabled = enabled)

        BandTunerCard(
            bandGains = bandGains,
            bandMode = bandMode,
            onGainChange = onBandGainChange,
            enabled = canEdit,
        )
    }
}

@Composable
private fun PresetSearchAndFilters(
    query: String,
    onQueryChange: (String) -> Unit,
    selectedFilter: PresetFilter,
    onFilterChange: (PresetFilter) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.preset_search_hint)) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = stringResource(R.string.preset_search_hint),
                )
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Rounded.Clear,
                            contentDescription = stringResource(R.string.dolby_autoeq_clear),
                        )
                    }
                }
            },
            singleLine = true,
            shape = CircleShape,
            colors =
                OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                ),
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(PresetFilter.entries) { filter ->
                val selected = filter == selectedFilter
                FilterChip(
                    selected = selected,
                    onClick = { onFilterChange(filter) },
                    label = {
                        Text(
                            text =
                                stringResource(
                                    when (filter) {
                                        PresetFilter.ALL -> R.string.preset_filter_all
                                        PresetFilter.STOCK -> R.string.preset_filter_stock
                                        PresetFilter.CUSTOM -> R.string.preset_filter_custom
                                        PresetFilter.AUTOEQ -> R.string.preset_filter_autoeq
                                    }
                                ),
                            style =
                                if (selected) {
                                    MaterialTheme.typography.labelLargeEmphasized
                                } else {
                                    MaterialTheme.typography.labelLarge
                                },
                        )
                    },
                    leadingIcon =
                        if (selected) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(FilterChipDefaults.IconSize),
                                )
                            }
                        } else null,
                    shape = CircleShape,
                )
            }
        }
    }
}

@Composable
private fun BandModeMismatchCard(
    presetMode: BandMode,
    currentMode: BandMode,
    onSwitch: () -> Unit,
    enabled: Boolean = true,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.errorContainer
            ),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    modifier = Modifier.size(40.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.band_mode_mismatch),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text =
                            stringResource(
                                R.string.band_mode_mismatch_desc,
                                presetMode.displayName,
                                currentMode.displayName,
                            ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.9f),
                    )
                }
            }
            Button(
                onClick = onSwitch,
                enabled = enabled,
                shape = CircleShape,
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.SwapHoriz,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.dolby_eq_switch_to_mode, presetMode.displayName),
                    style = MaterialTheme.typography.labelLargeEmphasized,
                )
            }
        }
    }
}

@Composable
private fun EqualizerViewModeSwitcher(
    viewMode: EqualizerViewMode,
    onViewModeChange: (EqualizerViewMode) -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val haptic = rememberHapticFeedback()
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        ViewModeToggle(
            title = stringResource(R.string.dolby_eq_view_curve),
            icon = Icons.Rounded.ShowChart,
            checked = viewMode == EqualizerViewMode.CURVE,
            enabled = enabled,
            shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
            colors = colors,
            onCheckedChange = {
                if (viewMode != EqualizerViewMode.CURVE) {
                    scope.launch {
                        haptic.performHaptic(HapticFeedbackHelper.HapticIntensity.CLICK)
                    }
                    onViewModeChange(EqualizerViewMode.CURVE)
                }
            },
            modifier = Modifier.weight(1f),
        )
        ViewModeToggle(
            title = stringResource(R.string.dolby_eq_view_sliders),
            icon = Icons.Rounded.Tune,
            checked = viewMode == EqualizerViewMode.SLIDERS,
            enabled = enabled,
            shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
            colors = colors,
            onCheckedChange = {
                if (viewMode != EqualizerViewMode.SLIDERS) {
                    scope.launch {
                        haptic.performHaptic(HapticFeedbackHelper.HapticIntensity.CLICK)
                    }
                    onViewModeChange(EqualizerViewMode.SLIDERS)
                }
            },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ViewModeToggle(
    title: String,
    icon: ImageVector,
    checked: Boolean,
    shapes: ToggleButtonShapes,
    colors: androidx.compose.material3.ColorScheme,
    onCheckedChange: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    ToggleButton(
        checked = checked,
        enabled = enabled,
        onCheckedChange = { if (it) onCheckedChange() },
        modifier = modifier,
        shapes = shapes,
        colors =
            ToggleButtonDefaults.toggleButtonColors(
                containerColor = colors.surfaceContainerLow,
                contentColor = colors.onSurfaceVariant,
                checkedContainerColor = colors.primary,
                checkedContentColor = colors.onPrimary,
            ),
        contentPadding = PaddingValues(horizontal = 12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelLargeEmphasized,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CurveViewContent(
    bandGains: List<BandGain>,
    onBandGainChange: (Int, Int) -> Unit,
    canEdit: Boolean,
    isActive: Boolean,
) {
    Card(
        modifier = Modifier.fillMaxWidth().height(360.dp),
        shape = MaterialTheme.shapes.extraLarge,
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ),
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text =
                        stringResource(
                            if (canEdit) R.string.frequency_response
                            else R.string.dolby_eq_readonly_title
                        ),
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color =
                        if (canEdit) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                )
                Surface(
                    shape = CircleShape,
                    color =
                        if (canEdit) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.errorContainer
                        },
                ) {
                    Text(
                        text = getFrequencyRange(bandGains),
                        style = MaterialTheme.typography.labelSmallEmphasized,
                        color =
                            if (canEdit) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onErrorContainer
                            },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
            Text(
                text =
                    stringResource(
                        if (canEdit) R.string.dolby_eq_drag_hint
                        else R.string.dolby_eq_readonly_hint
                    ),
                style = MaterialTheme.typography.bodySmall,
                color =
                    if (canEdit) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                modifier = Modifier.padding(top = 4.dp, bottom = 14.dp),
            )
            InteractiveFrequencyResponseCurve(
                bandGains = bandGains,
                onBandGainChange = onBandGainChange,
                isActive = isActive,
                isEditable = canEdit,
                modifier = Modifier.fillMaxWidth().weight(1f),
            )
        }
    }
}

@Composable
private fun SlidersViewContent(
    bandGains: List<BandGain>,
    onBandGainChange: (Int, Int) -> Unit,
    canEdit: Boolean,
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Card(
            modifier = Modifier.fillMaxWidth().height(172.dp),
            shape = MaterialTheme.shapes.extraLarge,
            colors =
                CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.frequency_response),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Text(
                            text = getFrequencyRange(bandGains),
                            style = MaterialTheme.typography.labelSmallEmphasized,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                CompactFrequencyResponseCurve(
                    bandGains = bandGains,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                )
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth().height(376.dp),
            shape = MaterialTheme.shapes.extraLarge,
            colors =
                CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.dolby_geq_slider_label_gain),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color =
                            if (canEdit) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                    )

                    if (!canEdit) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.errorContainer,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                )
                                Text(
                                    text = stringResource(R.string.locked),
                                    style = MaterialTheme.typography.labelSmallEmphasized,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    itemsIndexed(bandGains) { index, bandGain ->
                        ModernEqualizerBand(
                            frequency = bandGain.frequency,
                            gain = bandGain.gain,
                            onGainChange = { newGain ->
                                if (canEdit) {
                                    onBandGainChange(index, newGain)
                                }
                            },
                            enabled = canEdit,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BandTunerCard(
    bandGains: List<BandGain>,
    bandMode: BandMode,
    onGainChange: (Int, Int) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    if (bandGains.isEmpty()) return

    val haptic = rememberHapticFeedback()
    val scope = rememberCoroutineScope()
    var selectedIndex by remember(bandMode, bandGains.size) { mutableIntStateOf(0) }
    val index = selectedIndex.coerceIn(0, bandGains.lastIndex)
    val band = bandGains[index]

    var sliderValue by remember(index, band.gain) { mutableFloatStateOf(band.gain / 10f) }
    var lastHapticStep by remember(index) { mutableIntStateOf(band.gain / 10) }
    val isNonZero = abs(sliderValue) > 0.05f

    ModernSettingsCard(
        title = stringResource(R.string.band_tuner),
        subtitle = stringResource(R.string.band_tuner_desc),
        icon = Icons.Rounded.GraphicEq,
        modifier = modifier,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BandStepButton(
                        icon = Icons.Rounded.ChevronLeft,
                        contentDescription = stringResource(R.string.band_tuner_previous),
                        enabled = enabled && index > 0,
                        onClick = { selectedIndex = index - 1 },
                    )

                    val tunerMotionScheme = MaterialTheme.motionScheme
                    AnimatedContent(
                        targetState = index,
                        transitionSpec = {
                            val direction = if (targetState > initialState) 1 else -1
                            (slideInHorizontally(tunerMotionScheme.fastSpatialSpec()) {
                                    direction * it / 3
                                } + fadeIn(tunerMotionScheme.fastEffectsSpec()))
                                .togetherWith(
                                    slideOutHorizontally(tunerMotionScheme.fastSpatialSpec()) {
                                        -direction * it / 3
                                    } + fadeOut(tunerMotionScheme.fastEffectsSpec())
                                )
                        },
                        label = "band_tuner_step",
                        modifier = Modifier.weight(1f),
                    ) { targetIndex ->
                        val targetBand = bandGains.getOrElse(targetIndex) { band }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text =
                                    stringResource(
                                        R.string.band_tuner_label,
                                        targetIndex + 1,
                                        formatFrequency(targetBand.frequency),
                                    ),
                                style = MaterialTheme.typography.titleMediumEmphasized,
                                color =
                                    if (enabled) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text =
                                    stringResource(
                                        R.string.band_tuner_position,
                                        targetIndex + 1,
                                        bandGains.size,
                                    ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    BandStepButton(
                        icon = Icons.Rounded.ChevronRight,
                        contentDescription = stringResource(R.string.band_tuner_next),
                        enabled = enabled && index < bandGains.lastIndex,
                        onClick = { selectedIndex = index + 1 },
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.dolby_geq_slider_label_gain),
                        style = MaterialTheme.typography.titleSmallEmphasized,
                        color =
                            if (enabled) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                    )
                    Surface(
                        shape = CircleShape,
                        color =
                            when {
                                !enabled -> MaterialTheme.colorScheme.surfaceContainerHighest
                                isNonZero -> MaterialTheme.colorScheme.primaryContainer
                                else -> MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                    ) {
                        Text(
                            text = formatGain(sliderValue),
                            style = MaterialTheme.typography.labelLargeEmphasized,
                            color =
                                when {
                                    !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
                                    isNonZero -> MaterialTheme.colorScheme.onPrimaryContainer
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        )
                    }
                }

                ExpressiveSlider(
                    value = sliderValue,
                    onValueChange = { newValue ->
                        val step = newValue.roundToInt()
                        if (step != lastHapticStep) {
                            scope.launch {
                                haptic.performHaptic(
                                    HapticFeedbackHelper.HapticIntensity.TEXTURE_TICK
                                )
                            }
                            lastHapticStep = step
                        }
                        sliderValue = newValue
                    },
                    onValueChangeFinished = {
                        onGainChange(index, (sliderValue * 10).roundToInt().coerceIn(-100, 100))
                    },
                    enabled = enabled,
                    valueRange = -10f..10f,
                    steps = 199,
                    modifier = Modifier.fillMaxWidth(),
                    colors =
                        SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            activeTickColor = MaterialTheme.colorScheme.onPrimary,
                            inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            inactiveTickColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            disabledThumbColor = MaterialTheme.colorScheme.outline,
                            disabledActiveTrackColor = MaterialTheme.colorScheme.outline,
                            disabledInactiveTrackColor =
                                MaterialTheme.colorScheme.surfaceContainerHighest,
                        ),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
            ) {
                BandAdjustButton(
                    label = stringResource(R.string.band_tuner_decrement),
                    enabled = enabled && band.gain > -100,
                    shape =
                        RoundedCornerShape(
                            topStart = 24.dp,
                            bottomStart = 24.dp,
                            topEnd = 10.dp,
                            bottomEnd = 10.dp,
                        ),
                    onClick = {
                        val newGain = (band.gain - 1).coerceAtLeast(-100)
                        sliderValue = newGain / 10f
                        onGainChange(index, newGain)
                    },
                    modifier = Modifier.weight(1f),
                )
                BandAdjustButton(
                    label = stringResource(R.string.band_tuner_reset),
                    enabled = enabled && band.gain != 0,
                    shape = RoundedCornerShape(10.dp),
                    onClick = {
                        sliderValue = 0f
                        onGainChange(index, 0)
                    },
                    modifier = Modifier.weight(1f),
                )
                BandAdjustButton(
                    label = stringResource(R.string.band_tuner_increment),
                    enabled = enabled && band.gain < 100,
                    shape =
                        RoundedCornerShape(
                            topStart = 10.dp,
                            bottomStart = 10.dp,
                            topEnd = 24.dp,
                            bottomEnd = 24.dp,
                        ),
                    onClick = {
                        val newGain = (band.gain + 1).coerceAtMost(100)
                        sliderValue = newGain / 10f
                        onGainChange(index, newGain)
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun BandStepButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val haptic = rememberHapticFeedback()
    val scope = rememberCoroutineScope()
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        modifier =
            Modifier.size(width = 48.dp, height = 42.dp)
                .expressivePress(interactionSource, enabled = enabled, scaleDown = 0.9f)
                .clickable(enabled = enabled, role = Role.Button) {
                    scope.launch {
                        haptic.performHaptic(HapticFeedbackHelper.HapticIntensity.CLICK)
                    }
                    onClick()
                },
        shape = CircleShape,
        color =
            if (enabled) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f)
            },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(22.dp),
                tint =
                    if (enabled) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                    },
            )
        }
    }
}

@Composable
private fun BandAdjustButton(
    label: String,
    enabled: Boolean,
    shape: RoundedCornerShape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = rememberHapticFeedback()
    val interactionSource = remember { MutableInteractionSource() }

    Button(
        onClick = {
            haptic.tick()
            onClick()
        },
        enabled = enabled,
        modifier =
            modifier.height(48.dp).expressivePress(
                interactionSource = interactionSource,
                enabled = enabled,
                scaleDown = 0.94f,
            ),
        shape = shape,
        colors =
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                disabledContainerColor =
                    MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f),
                disabledContentColor = MaterialTheme.colorScheme.outline,
            ),
        contentPadding = PaddingValues(horizontal = 8.dp),
        interactionSource = interactionSource,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLargeEmphasized,
            maxLines = 1,
        )
    }
}

@Composable
private fun BandModeSelector(
    currentMode: BandMode,
    onModeChange: (BandMode) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val haptic = rememberHapticFeedback()
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val modes = BandMode.values()

    ModernSettingsCard(
        title = stringResource(R.string.band_configuration),
        subtitle = stringResource(R.string.choose_equalizer_precision),
        icon = Icons.Rounded.Tune,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        ) {
            modes.forEachIndexed { index, mode ->
                BandModeToggle(
                    mode = mode,
                    checked = currentMode == mode,
                    enabled = enabled,
                    shapes =
                        when (index) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            modes.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        },
                    colors = colors,
                    onCheckedChange = {
                        if (currentMode != mode) {
                            scope.launch {
                                haptic.performHaptic(
                                    HapticFeedbackHelper.HapticIntensity.CLICK
                                )
                            }
                            onModeChange(mode)
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun BandModeToggle(
    mode: BandMode,
    checked: Boolean,
    shapes: ToggleButtonShapes,
    colors: androidx.compose.material3.ColorScheme,
    onCheckedChange: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    ToggleButton(
        checked = checked,
        enabled = enabled,
        onCheckedChange = { if (it) onCheckedChange() },
        modifier = modifier.height(78.dp),
        shapes = shapes,
        colors =
            ToggleButtonDefaults.toggleButtonColors(
                containerColor = colors.surfaceContainerHigh,
                contentColor = colors.onSurface,
                checkedContainerColor = colors.primaryContainer,
                checkedContentColor = colors.onPrimaryContainer,
            ),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = mode.value,
                style = MaterialTheme.typography.labelLargeEmphasized,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = mode.displayName,
                style =
                    if (checked) {
                        MaterialTheme.typography.labelSmallEmphasized
                    } else {
                        MaterialTheme.typography.labelSmall
                    },
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun PresetHeroCard(
    presets: List<Preset>,
    currentPreset: Preset,
    customPresetCount: Int,
    onPresetSelected: (Preset) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isActive: Boolean = true,
) {
    val haptic = rememberHapticFeedback()
    val scope = rememberCoroutineScope()
    val colorScheme = MaterialTheme.colorScheme

    val containerColor by
        animateColorAsState(
            targetValue =
                if (isActive) {
                    colorScheme.primaryContainer
                } else {
                    colorScheme.surfaceContainerHigh
                },
            animationSpec = MaterialTheme.motionScheme.slowEffectsSpec(),
            label = "preset_hero_bg",
        )
    val contentColor by
        animateColorAsState(
            targetValue =
                if (isActive) {
                    colorScheme.onPrimaryContainer
                } else {
                    colorScheme.onSurface
                },
            animationSpec = MaterialTheme.motionScheme.slowEffectsSpec(),
            label = "preset_hero_fg",
        )
    val secondaryColor by
        animateColorAsState(
            targetValue =
                if (isActive) {
                    colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                } else {
                    colorScheme.onSurfaceVariant
                },
            animationSpec = MaterialTheme.motionScheme.slowEffectsSpec(),
            label = "preset_hero_secondary",
        )
    val accentColor by
        animateColorAsState(
            targetValue =
                if (isActive) {
                    colorScheme.primary
                } else {
                    colorScheme.outline
                },
            animationSpec = MaterialTheme.motionScheme.slowEffectsSpec(),
            label = "preset_hero_accent",
        )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(32.dp),
        color = containerColor,
        contentColor = contentColor,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Surface(
                        shape = CircleShape,
                        color =
                            if (isActive) {
                                colorScheme.onPrimaryContainer.copy(alpha = 0.12f)
                            } else {
                                colorScheme.surfaceContainerHighest
                            },
                        modifier = Modifier.size(44.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp),
                                tint = accentColor,
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.dolby_geq_preset),
                            style = MaterialTheme.typography.labelLarge,
                            color = secondaryColor,
                        )
                        Text(
                            text = currentPreset.name,
                            style = MaterialTheme.typography.headlineSmallEmphasized,
                            color = contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (customPresetCount > 0) {
                    Surface(
                        shape = CircleShape,
                        color =
                            if (isActive) {
                                colorScheme.onPrimaryContainer.copy(alpha = 0.12f)
                            } else {
                                colorScheme.surfaceContainerHighest
                            },
                    ) {
                        Text(
                            text = "$customPresetCount custom",
                            style = MaterialTheme.typography.labelMedium,
                            color = secondaryColor,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            maxLines = 1,
                        )
                    }
                }
            }

            Text(
                text =
                    if (currentPreset.isUserDefined) {
                        "Custom preset active"
                    } else {
                        "Choose a preset for your sound"
                    },
                style = MaterialTheme.typography.bodyMedium,
                color = secondaryColor,
            )

            if (presets.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    items(presets, key = { "${it.name}_${it.isUserDefined}_${it.bandMode.value}" }) { preset ->
                        val selected = preset.name == currentPreset.name
                        val chipInteraction = remember { MutableInteractionSource() }
                        val chipBackground by
                            animateColorAsState(
                                targetValue =
                                    when {
                                        selected && isActive -> colorScheme.primary
                                        selected -> colorScheme.secondaryContainer
                                        isActive -> colorScheme.onPrimaryContainer.copy(alpha = 0.10f)
                                        else -> colorScheme.surfaceContainerHighest
                                    },
                                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                                label = "preset_chip_bg",
                            )
                        val chipForeground by
                            animateColorAsState(
                                targetValue =
                                    when {
                                        selected && isActive -> colorScheme.onPrimary
                                        selected -> colorScheme.onSecondaryContainer
                                        isActive -> colorScheme.onPrimaryContainer
                                        else -> colorScheme.onSurfaceVariant
                                    },
                                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                                label = "preset_chip_fg",
                            )

                        Surface(
                            modifier =
                                Modifier.expressivePress(chipInteraction, scaleDown = 0.94f).selectable(
                                    selected = selected,
                                    enabled = enabled,
                                    interactionSource = chipInteraction,
                                    indication = null,
                                    role = Role.Tab,
                                    onClick = {
                                        if (!selected) {
                                            scope.launch {
                                                haptic.performHaptic(
                                                    HapticFeedbackHelper.HapticIntensity.CLICK
                                                )
                                            }
                                            onPresetSelected(preset)
                                        }
                                    },
                                ),
                            shape = CircleShape,
                            color = chipBackground,
                            contentColor = chipForeground,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (preset.isUserDefined) {
                                    Icon(
                                        imageVector = Icons.Rounded.Person,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                                Text(
                                    text = preset.name,
                                    style =
                                        if (selected) {
                                            MaterialTheme.typography.labelLargeEmphasized
                                        } else {
                                            MaterialTheme.typography.labelLarge
                                        },
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModernEqualizerBand(
    frequency: Int,
    gain: Int,
    onGainChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    var sliderValue by remember(gain) { mutableFloatStateOf(gain / 10f) }
    val haptic = rememberHapticFeedback()
    val scope = rememberCoroutineScope()
    var lastHapticValue by remember { mutableIntStateOf((gain / 10f).toInt()) }
    val isNonZero = abs(sliderValue) > 0.05f

    Column(
        modifier = modifier.width(62.dp).fillMaxHeight(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            shape = CircleShape,
            color =
                when {
                    !enabled -> MaterialTheme.colorScheme.surfaceContainerHighest
                    isNonZero -> MaterialTheme.colorScheme.primaryContainer
                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                },
        ) {
            val sign = if (sliderValue > 0.05f) "+" else ""
            Text(
                text = "$sign%.1f".format(sliderValue + 0f),
                style = MaterialTheme.typography.labelSmallEmphasized,
                color =
                    when {
                        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
                        isNonZero -> MaterialTheme.colorScheme.onPrimaryContainer
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        ExpressiveSlider(
            value = sliderValue,
            onValueChange = { newValue ->
                if (enabled) {
                    val intValue = newValue.roundToInt()
                    if (intValue != lastHapticValue) {
                        scope.launch {
                            haptic.performHaptic(
                                HapticFeedbackHelper.HapticIntensity.TEXTURE_TICK
                            )
                        }
                        lastHapticValue = intValue
                    }
                    sliderValue = newValue
                }
            },
            onValueChangeFinished = {
                if (enabled) {
                    onGainChange((sliderValue * 10).roundToInt().coerceIn(-100, 100))
                }
            },
            enabled = enabled,
            valueRange = -10f..10f,
            modifier =
                Modifier.graphicsLayer {
                        rotationZ = 270f
                        transformOrigin = TransformOrigin(0f, 0f)
                    }
                    .layout { measurable, constraints ->
                        val placeable =
                            measurable.measure(
                                Constraints(
                                    minWidth = constraints.minHeight,
                                    maxWidth = constraints.maxHeight,
                                    minHeight = constraints.minWidth,
                                    maxHeight = constraints.maxHeight,
                                )
                            )
                        layout(placeable.height, placeable.width) {
                            placeable.place(-placeable.width, 0)
                        }
                    }
                    .weight(1f)
                    .width(48.dp),
            colors =
                SliderDefaults.colors(
                    thumbColor =
                        if (enabled) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outline,
                    activeTrackColor =
                        if (enabled) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outline,
                    inactiveTrackColor =
                        if (enabled) MaterialTheme.colorScheme.secondaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHighest,
                    disabledThumbColor = MaterialTheme.colorScheme.outline,
                    disabledActiveTrackColor = MaterialTheme.colorScheme.outline,
                    disabledInactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                ),
        )
        Text(
            text = formatAxisFrequency(frequency),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color =
                if (enabled) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SavePresetDialog(
    onSave: (String) -> PresetNameValidationError?,
    onDismiss: () -> Unit,
) {
    var presetName by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<PresetNameValidationError?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Surface(
                modifier = Modifier.size(60.dp),
                shape = MaterialShapes.Cookie9Sided.toShape(),
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Save,
                        contentDescription = null,
                        modifier = Modifier.size(28.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        },
        title = {
            Text(
                text = stringResource(R.string.dolby_geq_new_preset),
                style = MaterialTheme.typography.headlineSmallEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
        },
        text = {
            Column {
                OutlinedTextField(
                    value = presetName,
                    onValueChange = {
                        presetName = it
                        error = null
                    },
                    label = {
                        Text(
                            text = stringResource(R.string.dolby_geq_preset_name),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    isError = error != null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors =
                        OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            errorBorderColor = MaterialTheme.colorScheme.error,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            focusedLabelColor = MaterialTheme.colorScheme.primary,
                            unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            cursorColor = MaterialTheme.colorScheme.primary,
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            errorContainerColor =
                                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
                        ),
                )
                val currentError = error
                if (currentError != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = currentError.toErrorMessage(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val result = onSave(presetName)
                    if (result == null) {
                        onDismiss()
                    } else {
                        error = result
                    }
                },
                enabled = presetName.isNotBlank(),
                shape = CircleShape,
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
            ) {
                Text(
                    text = stringResource(android.R.string.ok),
                    style = MaterialTheme.typography.labelLargeEmphasized,
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                shape = CircleShape,
                colors =
                    ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
            ) {
                Text(stringResource(android.R.string.cancel))
            }
        },
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        iconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private fun formatFrequency(frequency: Int): String =
    if (frequency >= 1000) "%.1f kHz".format(frequency / 1000f) else "$frequency Hz"

private fun formatGain(gain: Float): String {
    val rounded = (gain * 10f).roundToInt() / 10f
    return if (rounded > 0f) "+%.1f dB".format(rounded) else "%.1f dB".format(rounded + 0f)
}

private fun getFrequencyRange(bandGains: List<BandGain>): String {
    if (bandGains.isEmpty()) return ""
    return "${formatFrequency(bandGains.minOf { it.frequency })} – " +
        formatFrequency(bandGains.maxOf { it.frequency })
}
