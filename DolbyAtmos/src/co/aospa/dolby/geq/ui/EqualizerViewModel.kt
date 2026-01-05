/*
 * Copyright (C) 2024 Paranoid Android
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.dolby.geq.ui

import android.content.Context
import android.widget.Toast
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import co.aospa.dolby.DolbyConstants.Companion.dlog
import co.aospa.dolby.R
import co.aospa.dolby.data.autoeq.AutoEqRepository
import co.aospa.dolby.data.autoeq.IndexEntry
import co.aospa.dolby.geq.data.BandGain
import co.aospa.dolby.geq.data.BandMode
import co.aospa.dolby.geq.data.EqualizerRepository
import co.aospa.dolby.geq.data.Preset
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

const val TAG = "EqViewModel"

class EqualizerViewModel(
    private val repository: EqualizerRepository,
    private val context: Context,
) : ViewModel() {

    private val _presets = MutableStateFlow(repository.builtInPresets)
    val presets = _presets.asStateFlow()

    private val _bandMode = MutableStateFlow(repository.getBandMode())
    val bandMode = _bandMode.asStateFlow()

    private val _preset =
        MutableStateFlow(repository.defaultPreset.copy(bandMode = _bandMode.value))
    val preset = _preset.asStateFlow()

    private val _reloading = MutableStateFlow(false)
    val reloading = _reloading.asStateFlow()

    private val autoEqPrefs = context.getSharedPreferences("autoeq_prefs", Context.MODE_PRIVATE)
    private lateinit var autoEqRepository: AutoEqRepository

    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _currentAppliedAutoEqId =
        MutableStateFlow(autoEqPrefs.getString("last_applied_id", "").orEmpty())
    val currentAppliedAutoEqId: StateFlow<String> = _currentAppliedAutoEqId.asStateFlow()

    private val _isSearchLoading = MutableStateFlow(false)
    val isSearchLoading = _isSearchLoading.asStateFlow()

    private val _autoEqReady = MutableStateFlow(false)

    @OptIn(FlowPreview::class)
    val filteredAutoEqList: StateFlow<List<IndexEntry>> =
        combine(_searchQuery.debounce(250L), _autoEqReady) { query, ready -> query to ready }
            .map { (query, ready) ->
                if (ready && ::autoEqRepository.isInitialized) {
                    try {
                        autoEqRepository.search(query)
                    } catch (e: Exception) {
                        dlog(TAG, "AutoEQ search failed: ${e.message}")
                        emptyList()
                    }
                } else {
                    emptyList()
                }
            }
            .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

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

    fun initAutoEq(ctx: Context) {
        if (!::autoEqRepository.isInitialized) {
            autoEqRepository = AutoEqRepository(ctx.applicationContext)
        }
        viewModelScope.launch {
            _isSearchLoading.value = true
            try {
                autoEqRepository.initialize()
                _autoEqReady.value = true
            } catch (e: Exception) {
                dlog(TAG, "Error initializing AutoEQ: ${e.message}")
                Toast.makeText(
                        ctx,
                        R.string.dolby_autoeq_load_failed,
                        Toast.LENGTH_SHORT,
                    )
                    .show()
            } finally {
                _isSearchLoading.value = false
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun applyAutoEqProfileNetwork(ctx: Context, entry: IndexEntry) {
        viewModelScope.launch {
            _isSearchLoading.value = true
            try {
                val profile = autoEqRepository.getProfile(entry.id)
                if (profile != null && applyAutoEqProfile(profile.name, profile.graphicEq)) {
                    autoEqPrefs.edit().putString("last_applied_id", entry.id).apply()
                    _currentAppliedAutoEqId.value = entry.id
                    Toast.makeText(
                            ctx,
                            ctx.getString(R.string.dolby_autoeq_applied, entry.name),
                            Toast.LENGTH_SHORT,
                        )
                        .show()
                } else {
                    Toast.makeText(
                            ctx,
                            ctx.getString(R.string.dolby_autoeq_download_failed, entry.name),
                            Toast.LENGTH_SHORT,
                        )
                        .show()
                }
            } catch (e: Exception) {
                dlog(TAG, "Error downloading AutoEQ profile: ${e.message}")
                Toast.makeText(
                        ctx,
                        ctx.getString(R.string.dolby_autoeq_download_failed, entry.name),
                        Toast.LENGTH_SHORT,
                    )
                    .show()
            } finally {
                _isSearchLoading.value = false
            }
        }
    }

    private fun applyAutoEqProfile(headphoneName: String, autoEqString: String): Boolean {
        val parsedAutoEq = parseAutoEqString(autoEqString)
        if (parsedAutoEq.isEmpty()) {
            dlog(TAG, "Failed to parse AutoEQ string")
            return false
        }

        // The backend always stores 20 values. Keeping that representation here lets every UI
        // band mode project the same imported correction without losing its non-displayed bands.
        val newBandGains =
            BandMode.TWENTY_BAND.frequencies.map { targetHz ->
                BandGain(
                    band = targetHz,
                    gain =
                        interpolateGainForFrequency(targetHz, parsedAutoEq)
                            .coerceIn(BandMode.GAIN_MIN, BandMode.GAIN_MAX),
                )
            }
        val presetName = context.getString(R.string.dolby_autoeq_preset_name, headphoneName)
        _preset.value =
            Preset(
                name = presetName,
                bandGains = newBandGains,
                isUserDefined = true,
                isMutated = false,
                bandMode = _bandMode.value,
            )
        return true
    }

    private fun parseAutoEqString(eqString: String): Map<Int, Int> {
        val map = mutableMapOf<Int, Int>()
        val cleanString = eqString.removePrefix("GraphicEQ:").trim()
        for (pair in cleanString.split(";")) {
            val parts = pair.trim().split(Regex("\\s+"))
            if (parts.size == 2) {
                val hz = parts[0].toIntOrNull()
                val db = parts[1].toFloatOrNull()
                if (hz != null && db != null) map[hz] = (db * 10).toInt()
            }
        }
        return map
    }

    private fun interpolateGainForFrequency(targetHz: Int, autoEqData: Map<Int, Int>): Int {
        autoEqData[targetHz]?.let {
            return it
        }
        val sortedFreqs = autoEqData.keys.sorted()
        val lowerHz = sortedFreqs.lastOrNull { it < targetHz }
        val upperHz = sortedFreqs.firstOrNull { it > targetHz }
        if (lowerHz == null) return autoEqData[upperHz] ?: 0
        if (upperHz == null) return autoEqData[lowerHz] ?: 0
        val lowerGain = autoEqData.getValue(lowerHz)
        val upperGain = autoEqData.getValue(upperHz)
        val ratio = (targetHz - lowerHz).toFloat() / (upperHz - lowerHz)
        return (lowerGain + ratio * (upperGain - lowerGain)).toInt()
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

    fun importPreset(preset: Preset): PresetNameValidationError? {
        validatePresetName(preset.name)?.let {
            return it
        }
        val imported =
            preset.copy(
                name = preset.name.trim(),
                isUserDefined = true,
                isMutated = false,
            )
        // Reserve the name immediately so a batch import cannot accept duplicates before the
        // preferences listener emits its next list.
        _presets.value = listOf(imported) + _presets.value
        viewModelScope.launch { repository.addPreset(imported) }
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
                val application =
                    this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]!!
                EqualizerViewModel(
                    repository = EqualizerRepository(application),
                    context = application,
                )
            }
        }
    }
}
