/*
 * Copyright (C) 2024 Paranoid Android
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.dolby.geq.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import co.aospa.dolby.DolbyConstants.Companion.dlog
import co.aospa.dolby.geq.data.BandGain
import co.aospa.dolby.geq.data.BandMode
import co.aospa.dolby.geq.data.EqualizerRepository
import co.aospa.dolby.geq.data.Preset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

const val TAG = "EqViewModel"

class EqualizerViewModel(private val repository: EqualizerRepository) : ViewModel() {

    private val _presets = MutableStateFlow(repository.builtInPresets)
    val presets = _presets.asStateFlow()

    private val _bandMode = MutableStateFlow(repository.getBandMode())
    val bandMode = _bandMode.asStateFlow()

    private val _preset =
        MutableStateFlow(repository.defaultPreset.copy(bandMode = _bandMode.value))
    val preset = _preset.asStateFlow()

    private val _reloading = MutableStateFlow(false)
    val reloading = _reloading.asStateFlow()

    private var presetRestored = false

    init {
        // Update the list of presets: combined list of user defined presets if any,
        // and then the built in presets.
        repository.userPresets
            .onEach { presets ->
                dlog(TAG, "updated userPresets: $presets")
                _presets.value =
                    mutableListOf<Preset>()
                        .apply {
                            addAll(presets)
                            addAll(repository.builtInPresets)
                        }
                        .toList()

                // We can restore the active preset only after the presets list is populated,
                // since we do not save the preset name but only its gains.
                if (!presetRestored) {
                    val bandGains = repository.getBandGains()
                    _preset.value =
                        (_presets.value.find { bandGains == it.bandGains }
                                ?: Preset(name = "Custom", bandGains = bandGains))
                            .copy(bandMode = _bandMode.value)
                    dlog(TAG, "restored preset: ${_preset.value}")
                    presetRestored = true
                }
            }
            .launchIn(viewModelScope)

        // Update the preset in repository everytime we set it here
        _preset
            .drop(1) // skip the initial value
            .onEach {
                // wait till the active preset is restored
                if (!presetRestored) {
                    return@onEach
                }
                dlog(TAG, "updated preset: $it")
                repository.setBandGains(it.bandGains)
                if (it.isUserDefined) {
                    repository.addPreset(it)
                }
            }
            .launchIn(viewModelScope)
    }

    /**
     * Re-reads the gains for the currently active Dolby profile. Called when the profile changes
     * on the Home tab, and after a profile reset, so the equalizer never keeps stale values.
     */
    fun reload() {
        repository.updateProfile()
        if (!presetRestored) return
        viewModelScope.launch {
            _reloading.value = true
            try {
                val bandGains = repository.getBandGains()
                _preset.value =
                    (_presets.value.find { bandGains == it.bandGains }
                            ?: Preset(name = "Custom", bandGains = bandGains))
                        .copy(bandMode = _bandMode.value)
            } finally {
                _reloading.value = false
            }
        }
    }

    fun reset() {
        dlog(TAG, "reset()")
        if (_preset.value.isUserDefined) {
            // Reset gains to 0 while keeping the user preset selected.
            _preset.value =
                _preset.value.copy(
                    bandGains =
                        BandMode.TWENTY_BAND.frequencies.map { frequency ->
                            BandGain(band = frequency, gain = 0)
                        },
                    isMutated = true,
                )
        } else {
            // Switch to flat preset, keeping the mode the UI is currently showing.
            _preset.value = repository.defaultPreset.copy(bandMode = _bandMode.value)
        }
    }

    fun setBandMode(mode: BandMode) {
        if (_bandMode.value == mode) return
        dlog(TAG, "setBandMode($mode)")
        _bandMode.value = mode
        repository.setBandMode(mode)
    }

    fun setPreset(preset: Preset) {
        dlog(TAG, "setPreset($preset)")
        // Selecting a preset adapts it to the mode the user is looking at. Switching the mode
        // afterwards is what makes the current preset read-only until it is selected again.
        _preset.value = preset.copy(bandMode = _bandMode.value)
    }

    fun setGain(index: Int, gain: Int) {
        val current = _preset.value
        val isFlatPreset = current.name == repository.defaultPreset.name
        if (!isFlatPreset && current.bandMode != _bandMode.value) {
            dlog(TAG, "setGain ignored: preset is ${current.bandMode}, UI is ${_bandMode.value}")
            return
        }
        dlog(TAG, "setGain($index, $gain) in ${_bandMode.value}")
        _preset.value =
            current.copy(
                name = if (!current.isUserDefined) "Custom" else current.name,
                bandGains = _bandMode.value.applyGain(current.bandGains, index, gain),
                isMutated = true,
                bandMode = _bandMode.value,
            )
    }

    // Returns string containing the error message if it failed, otherwise null
    private fun validatePresetName(
        name: String,
        except: Preset? = null,
    ): PresetNameValidationError? {
        val trimmed = name.trim()
        return when {
            trimmed.isEmpty() -> PresetNameValidationError.NAME_EMPTY
            trimmed.length > 50 -> PresetNameValidationError.NAME_TOO_LONG
            // Ignore the preset that is being renamed so keeping its name stays valid.
            _presets.value.any {
                it.name != except?.name && it.name.equals(trimmed, ignoreCase = true)
            } -> PresetNameValidationError.NAME_EXISTS
            else -> null
        }
    }

    fun createNewPreset(name: String): PresetNameValidationError? {
        dlog(TAG, "createNewPreset($name)")
        validatePresetName(name)?.let {
            dlog(TAG, "createNewPreset failed: $it")
            return it
        }
        _preset.value =
            _preset.value.copy(
                name = name.trim(),
                isUserDefined = true,
                isMutated = false,
                bandMode = _bandMode.value,
            )
        return null
    }

    /**
     * Persists edits to the selected user preset in place.
     *
     * The state flow already applies the gains to the effect; flipping [Preset.isMutated] makes it
     * write the updated gains back to the stored preset as well.
     */
    fun saveCurrentPreset() {
        val current = _preset.value
        if (!current.isUserDefined || !current.isMutated) return
        _preset.value = current.copy(isMutated = false)
    }

    fun renamePreset(preset: Preset, name: String): PresetNameValidationError? {
        dlog(TAG, "renamePreset($preset, $name)")
        validatePresetName(name, except = preset)?.let {
            dlog(TAG, "renamePreset failed: $it")
            return it
        }

        val renamed = preset.copy(name = name.trim(), isUserDefined = true, isMutated = false)
        if (renamed.name == preset.name) {
            // Nothing changed; keep the existing entry instead of deleting and re-adding it.
            return null
        }

        if (preset.name == _preset.value.name) {
            // Renaming the selected preset: keep the selection, let the state flow persist the
            // new entry, then remove the old one.
            _preset.value =
                _preset.value.copy(
                    name = renamed.name,
                    isUserDefined = true,
                    isMutated = false,
                )
            viewModelScope.launch { repository.removePreset(preset) }
        } else {
            // Renaming a preset that is not selected must not touch the current selection.
            viewModelScope.launch {
                repository.removePreset(preset)
                repository.addPreset(renamed)
            }
        }
        return null
    }

    fun deletePreset(preset: Preset, shouldReset: Boolean = true) {
        dlog(TAG, "deletePreset($preset)")
        viewModelScope.launch { repository.removePreset(preset) }
        // Only reset the selection when the preset being deleted is the active one.
        if (shouldReset && preset.name == _preset.value.name) {
            _preset.value = repository.defaultPreset.copy(bandMode = _bandMode.value)
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                EqualizerViewModel(
                    repository =
                        EqualizerRepository(
                            this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]!!
                        )
                )
            }
        }
    }
}
