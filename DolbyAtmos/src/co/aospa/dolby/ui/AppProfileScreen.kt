/*
 * Copyright (C) 2026 samakshkambxj
 *
 * SPDX-License-Identifier: Apache-2.0
 */

@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package co.aospa.dolby.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import co.aospa.dolby.R
import co.aospa.dolby.data.AppInfo
import co.aospa.dolby.domain.models.AppProfileUiState
import co.aospa.dolby.geq.ui.ModernConfirmDialog

@Composable
fun AppProfileScreen(
    viewModel: AppProfileViewModel,
    onBack: () -> Unit,
    bottomPadding: Dp = 24.dp,
) {
    val uiState by viewModel.uiState.collectAsState()
    var searchQuery by remember { mutableStateOf("") }
    var assignedOnly by remember { mutableStateOf(false) }
    var showClearAllDialog by remember { mutableStateOf(false) }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            DolbyTopAppBar(
                title = stringResource(R.string.app_profiles_title),
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.app_profiles_back),
                        )
                    }
                },
                actions = {
                    val state = uiState
                    if (state is AppProfileUiState.Success && state.appsWithProfiles.isNotEmpty()) {
                        DolbyTooltip(text = stringResource(R.string.app_profiles_clear_all)) {
                            IconButton(onClick = { showClearAllDialog = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.ClearAll,
                                    contentDescription =
                                        stringResource(R.string.app_profiles_clear_all),
                                )
                            }
                        }
                    }
                    DolbyTooltip(text = stringResource(R.string.app_profiles_refresh)) {
                        IconButton(onClick = viewModel::loadApps) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription =
                                    stringResource(R.string.app_profiles_refresh),
                            )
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
            when (val state = uiState) {
                is AppProfileUiState.Loading -> {
                    ExpressiveLoadingState(
                        message = stringResource(R.string.app_profiles_loading),
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
                is AppProfileUiState.Error -> {
                    ExpressiveErrorState(
                        message = state.message,
                        onRetry = viewModel::loadApps,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
                is AppProfileUiState.Success -> {
                    val filteredApps =
                        remember(state.apps, searchQuery, assignedOnly) {
                            state.apps.filter { app ->
                                val matchesFilter = assignedOnly.not() || app.assignedProfile >= 0
                                val matchesQuery =
                                    searchQuery.isBlank() ||
                                        app.appName.contains(searchQuery, ignoreCase = true) ||
                                        app.packageName.contains(searchQuery, ignoreCase = true)
                                matchesFilter && matchesQuery
                            }
                        }
                    LazyColumn(
                        state = rememberLazyListState(),
                        modifier = Modifier.fillMaxSize().widthIn(max = 720.dp),
                        contentPadding =
                            PaddingValues(
                                start = 20.dp,
                                top = 8.dp,
                                end = 20.dp,
                                bottom = bottomPadding,
                            ),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        item(key = "search") {
                            Surface(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ) {
                                Row(
                                    modifier =
                                        Modifier.fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    TextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        placeholder = {
                                            Text(stringResource(R.string.app_profiles_search_hint))
                                        },
                                        modifier = Modifier.weight(1f),
                                        colors =
                                            TextFieldDefaults.colors(
                                                focusedContainerColor = Color.Transparent,
                                                unfocusedContainerColor = Color.Transparent,
                                                focusedIndicatorColor = Color.Transparent,
                                                unfocusedIndicatorColor = Color.Transparent,
                                            ),
                                        singleLine = true,
                                    )
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { searchQuery = "" }) {
                                            Icon(
                                                imageVector = Icons.Rounded.Clear,
                                                contentDescription =
                                                    stringResource(R.string.dolby_autoeq_clear),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        item(key = "filters") {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                FilterChip(
                                    selected = !assignedOnly,
                                    onClick = { assignedOnly = false },
                                    label = {
                                        Text(
                                            stringResource(
                                                R.string.app_profiles_filter_all,
                                                state.apps.size,
                                            )
                                        )
                                    },
                                    leadingIcon =
                                        if (!assignedOnly) {
                                            {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    modifier =
                                                        Modifier.size(FilterChipDefaults.IconSize),
                                                )
                                            }
                                        } else null,
                                    shape = CircleShape,
                                )
                                FilterChip(
                                    selected = assignedOnly,
                                    onClick = { assignedOnly = true },
                                    label = {
                                        Text(
                                            stringResource(
                                                R.string.app_profiles_filter_assigned,
                                                state.appsWithProfiles.size,
                                            )
                                        )
                                    },
                                    leadingIcon =
                                        if (assignedOnly) {
                                            {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    modifier =
                                                        Modifier.size(FilterChipDefaults.IconSize),
                                                )
                                            }
                                        } else null,
                                    shape = CircleShape,
                                )
                            }
                        }

                        if (filteredApps.isEmpty()) {
                            item(key = "empty") {
                                ExpressiveEmptyState(
                                    icon = Icons.Rounded.SearchOff,
                                    title = stringResource(R.string.app_profiles_no_apps),
                                    modifier = Modifier.padding(top = 24.dp),
                                )
                            }
                        } else {
                            itemsIndexed(filteredApps, key = { _, app -> app.packageName }) {
                                index,
                                app ->
                                AppProfileItem(
                                    app = app,
                                    shape = appGroupShape(index, filteredApps.lastIndex),
                                    onProfileSelected = { profile ->
                                        viewModel.setAppProfile(app.packageName, profile)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showClearAllDialog) {
        ModernConfirmDialog(
            title = stringResource(R.string.app_profiles_clear_all),
            message = stringResource(R.string.app_profiles_clear_all_message),
            icon = Icons.Rounded.ClearAll,
            isDestructive = true,
            onConfirm = {
                viewModel.clearAllAppProfiles()
                showClearAllDialog = false
            },
            onDismiss = { showClearAllDialog = false },
        )
    }
}

@Composable
private fun AppProfileItem(
    app: AppInfo,
    shape: Shape,
    onProfileSelected: (Int) -> Unit,
) {
    var showProfileSheet by remember { mutableStateOf(false) }
    val profiles = stringArrayResource(R.array.dolby_profile_entries)
    val profileValues = stringArrayResource(R.array.dolby_profile_values)
    val assignedIndex = profileValues.indexOfFirst { it.toIntOrNull() == app.assignedProfile }
    val currentProfileName =
        if (assignedIndex >= 0) {
            profiles[assignedIndex]
        } else {
            stringResource(R.string.app_profiles_default)
        }

    Surface(
        onClick = { showProfileSheet = true },
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color =
            if (app.assignedProfile >= 0) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (app.icon != null) {
                Image(
                    bitmap = app.icon.toBitmap().asImageBitmap(),
                    contentDescription = app.appName,
                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)),
                )
            } else {
                Surface(
                    modifier = Modifier.size(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(imageVector = Icons.Rounded.Apps, contentDescription = null)
                    }
                }
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.appName,
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = currentProfileName,
                    style = MaterialTheme.typography.bodySmall,
                    color =
                        if (app.assignedProfile >= 0) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                )
            }
            Icon(
                imageVector = Icons.Rounded.ArrowDropDown,
                contentDescription = stringResource(R.string.app_profiles_change),
            )
        }
    }

    if (showProfileSheet) {
        ChoiceDialog(
            title = app.appName,
            entries = listOf(stringResource(R.string.app_profiles_default)) + profiles,
            iconRes = R.drawable.ic_profile_dynamic,
            selectedIndex = if (assignedIndex >= 0) assignedIndex + 1 else 0,
            onSelect = { index ->
                onProfileSelected(if (index == 0) -1 else profileValues[index - 1].toInt())
            },
            onDismiss = { showProfileSheet = false },
        )
    }
}

private fun appGroupShape(index: Int, lastIndex: Int): Shape {
    val top = if (index == 0) 24.dp else 6.dp
    val bottom = if (index == lastIndex) 24.dp else 6.dp
    return RoundedCornerShape(
        topStart = top,
        topEnd = top,
        bottomStart = bottom,
        bottomEnd = bottom,
    )
}
