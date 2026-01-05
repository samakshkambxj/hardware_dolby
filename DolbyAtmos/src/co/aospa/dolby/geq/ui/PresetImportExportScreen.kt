/*
 * Copyright (C) 2026 samakshkambxj
 *
 * SPDX-License-Identifier: Apache-2.0
 */

@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package co.aospa.dolby.geq.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import co.aospa.dolby.R
import co.aospa.dolby.data.PresetExportManager
import co.aospa.dolby.geq.data.Preset
import co.aospa.dolby.ui.DolbyTopAppBar
import co.aospa.dolby.ui.DolbyTooltip
import co.aospa.dolby.ui.ExpressiveEmptyState
import co.aospa.dolby.utils.ToastHelper
import kotlinx.coroutines.launch

@Composable
fun PresetImportExportScreen(
    viewModel: EqualizerViewModel,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val exportManager = remember { PresetExportManager(context) }
    val presets by viewModel.presets.collectAsState()
    val customPresets = presets.filter { it.isUserDefined }
    var selectedPreset by remember { mutableStateOf<Preset?>(null) }
    var showBatchExport by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val duplicateMessage = stringResource(R.string.dolby_geq_preset_name_exists)
    val emptyNameMessage = stringResource(R.string.dolby_geq_preset_name_empty)
    val longNameMessage = stringResource(R.string.dolby_geq_preset_name_too_long)

    suspend fun runIo(block: suspend () -> Unit) {
        isLoading = true
        try {
            block()
        } finally {
            isLoading = false
        }
    }

    fun showImportResult(error: PresetNameValidationError?, name: String) {
        if (error == null) {
            ToastHelper.showToast(
                context,
                context.getString(R.string.preset_import_named_success, name),
            )
        } else {
            ToastHelper.showToast(
                context,
                when (error) {
                    PresetNameValidationError.NAME_EXISTS -> duplicateMessage
                    PresetNameValidationError.NAME_EMPTY -> emptyNameMessage
                    PresetNameValidationError.NAME_TOO_LONG -> longNameMessage
                },
            )
        }
    }

    val exportLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) {
            uri ->
            val preset = selectedPreset
            if (uri != null && preset != null) {
                scope.launch {
                    runIo {
                        exportManager
                            .exportPresetToFile(preset, uri)
                            .fold(
                                onSuccess = {
                                    ToastHelper.showToast(context, R.string.preset_export_success)
                                },
                                onFailure = { error ->
                                    ToastHelper.showToast(
                                        context,
                                        context.getString(
                                            R.string.preset_operation_failed,
                                            error.message ?: error::class.simpleName ?: "Unknown error",
                                        ),
                                    )
                                },
                            )
                    }
                }
            }
        }

    val importLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                scope.launch {
                    runIo {
                        exportManager
                            .importPresetFromFile(uri)
                            .fold(
                                onSuccess = { preset ->
                                    showImportResult(viewModel.importPreset(preset), preset.name)
                                },
                                onFailure = { error ->
                                    ToastHelper.showToast(
                                        context,
                                        context.getString(
                                            R.string.preset_operation_failed,
                                            error.message ?: error::class.simpleName ?: "Unknown error",
                                        ),
                                    )
                                },
                            )
                    }
                }
            }
        }

    val batchExportLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) {
            uri ->
            if (uri != null) {
                scope.launch {
                    runIo {
                        exportManager
                            .exportMultiplePresets(customPresets, uri)
                            .fold(
                                onSuccess = {
                                    ToastHelper.showToast(
                                        context,
                                        context.getString(
                                            R.string.preset_batch_export_success,
                                            customPresets.size,
                                        ),
                                    )
                                },
                                onFailure = { error ->
                                    ToastHelper.showToast(
                                        context,
                                        context.getString(
                                            R.string.preset_operation_failed,
                                            error.message ?: error::class.simpleName ?: "Unknown error",
                                        ),
                                    )
                                },
                            )
                    }
                }
            }
            showBatchExport = false
        }

    val batchImportLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                scope.launch {
                    runIo {
                        exportManager
                            .importMultiplePresets(uri)
                            .fold(
                                onSuccess = { imported ->
                                    val successCount =
                                        imported.count { preset ->
                                            viewModel.importPreset(preset) == null
                                        }
                                    ToastHelper.showToast(
                                        context,
                                        context.getString(
                                            R.string.preset_batch_import_success,
                                            successCount,
                                            imported.size,
                                        ),
                                    )
                                },
                                onFailure = { error ->
                                    ToastHelper.showToast(
                                        context,
                                        context.getString(
                                            R.string.preset_operation_failed,
                                            error.message ?: error::class.simpleName ?: "Unknown error",
                                        ),
                                    )
                                },
                            )
                    }
                }
            }
        }

    Scaffold(
        topBar = {
            DolbyTopAppBar(
                title = stringResource(R.string.preset_import_export),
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
                    DolbyTooltip(text = stringResource(R.string.preset_export_batch)) {
                        IconButton(
                            onClick = { showBatchExport = true },
                            enabled = customPresets.isNotEmpty() && !isLoading,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderCopy,
                                contentDescription = stringResource(R.string.preset_export_batch),
                            )
                        }
                    }
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { paddingValues ->
        Box(modifier = Modifier.padding(paddingValues).fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item(key = "import") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.extraLarge,
                        colors =
                            CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            ),
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Text(
                                text = stringResource(R.string.preset_import_title),
                                style = MaterialTheme.typography.titleLargeEmphasized,
                            )
                            Text(
                                text = stringResource(R.string.preset_import_summary),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp, bottom = 16.dp),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { importLauncher.launch("*/*") },
                                    enabled = !isLoading,
                                    modifier = Modifier.weight(1f),
                                    shape = CircleShape,
                                ) {
                                    Icon(Icons.Rounded.FileUpload, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.preset_import_single))
                                }
                                Button(
                                    onClick = { batchImportLauncher.launch("*/*") },
                                    enabled = !isLoading,
                                    modifier = Modifier.weight(1f),
                                    shape = CircleShape,
                                ) {
                                    Icon(Icons.Rounded.FolderCopy, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.preset_import_batch_short))
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        runIo {
                                            exportManager
                                                .importPresetFromClipboard()
                                                .fold(
                                                    onSuccess = { preset ->
                                                        showImportResult(
                                                            viewModel.importPreset(preset),
                                                            preset.name,
                                                        )
                                                    },
                                                    onFailure = { error ->
                                                        ToastHelper.showToast(
                                                            context,
                                                            context.getString(
                                                                R.string.preset_operation_failed,
                                                                error.message
                                                                    ?: error::class.simpleName ?: "Unknown error",
                                                            ),
                                                        )
                                                    },
                                                )
                                        }
                                    }
                                },
                                enabled = !isLoading,
                                modifier = Modifier.fillMaxWidth(),
                                shape = CircleShape,
                            ) {
                                Icon(Icons.Rounded.ContentPaste, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.preset_paste_clipboard))
                            }
                        }
                    }
                }

                item(key = "heading") {
                    Text(
                        text = stringResource(R.string.preset_custom_presets),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                    )
                }

                if (customPresets.isEmpty()) {
                    item(key = "empty") {
                        ExpressiveEmptyState(
                            icon = Icons.Rounded.LibraryMusic,
                            title = stringResource(R.string.dolby_geq_no_custom_presets),
                        )
                    }
                } else {
                    items(customPresets, key = { "${it.name}:${it.bandMode.value}" }) { preset ->
                        PresetExportCard(
                            preset = preset,
                            onExportFile = {
                                selectedPreset = preset
                                exportLauncher.launch(
                                    "${preset.name.replace(" ", "_")}.ldp"
                                )
                            },
                            onCopyClipboard = {
                                scope.launch {
                                    runIo {
                                        exportManager.copyPresetToClipboard(preset).fold(
                                            onSuccess = {
                                                ToastHelper.showToast(
                                                    context,
                                                    R.string.preset_clipboard_success,
                                                )
                                            },
                                            onFailure = { error ->
                                                ToastHelper.showToast(
                                                    context,
                                                    context.getString(
                                                        R.string.preset_operation_failed,
                                                        error.message
                                                            ?: error::class.simpleName ?: "Unknown error",
                                                    ),
                                                )
                                            },
                                        )
                                    }
                                }
                            },
                            onShare = {
                                scope.launch {
                                    runIo {
                                        exportManager.createShareIntent(preset).fold(
                                            onSuccess = { intent ->
                                                context.startActivity(intent)
                                            },
                                            onFailure = { error ->
                                                ToastHelper.showToast(
                                                    context,
                                                    context.getString(
                                                        R.string.preset_operation_failed,
                                                        error.message
                                                            ?: error::class.simpleName ?: "Unknown error",
                                                    ),
                                                )
                                            },
                                        )
                                    }
                                }
                            },
                        )
                    }
                }
            }

            if (isLoading) {
                Box(
                    modifier =
                        Modifier.fillMaxSize()
                            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        tonalElevation = 6.dp,
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            CircularWavyProgressIndicator()
                            Text(stringResource(R.string.preset_processing))
                        }
                    }
                }
            }
        }
    }

    if (showBatchExport) {
        AlertDialog(
            onDismissRequest = { showBatchExport = false },
            icon = { Icon(Icons.Rounded.FolderCopy, contentDescription = null) },
            title = { Text(stringResource(R.string.preset_export_batch)) },
            text = {
                Text(stringResource(R.string.preset_batch_export_prompt, customPresets.size))
            },
            confirmButton = {
                Button(
                    onClick = { batchExportLauncher.launch("dolby_presets_backup.ldp") },
                    shape = CircleShape,
                ) {
                    Text(stringResource(R.string.preset_export_all))
                }
            },
            dismissButton = {
                TextButton(onClick = { showBatchExport = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
            shape = MaterialTheme.shapes.extraLarge,
        )
    }
}

@Composable
private fun PresetExportCard(
    preset: Preset,
    onExportFile: () -> Unit,
    onCopyClipboard: () -> Unit,
    onShare: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = preset.name, style = MaterialTheme.typography.titleMediumEmphasized)
                Text(
                    text = "${preset.bandMode.displayName} · ${preset.bandGains.size} stored bands",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onExportFile) {
                Icon(
                    imageVector = Icons.Rounded.FileDownload,
                    contentDescription = stringResource(R.string.preset_export_single),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            IconButton(onClick = onCopyClipboard) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = stringResource(R.string.preset_copy_clipboard),
                    tint = MaterialTheme.colorScheme.secondary,
                )
            }
            IconButton(onClick = onShare) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = stringResource(R.string.preset_share),
                    tint = MaterialTheme.colorScheme.tertiary,
                )
            }
        }
    }
}
