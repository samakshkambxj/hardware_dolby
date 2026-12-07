/*
 * Copyright (C) 2026 samakshkambxj
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.dolby.ui

import android.app.Application
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import co.aospa.dolby.DolbyConstants.Companion.PREF_BASS
import co.aospa.dolby.DolbyConstants.Companion.PREF_BASS_CURVE
import co.aospa.dolby.DolbyConstants.Companion.PREF_BASS_LEVEL
import co.aospa.dolby.DolbyConstants.Companion.PREF_DIALOGUE
import co.aospa.dolby.DolbyConstants.Companion.PREF_DIALOGUE_DUCKING
import co.aospa.dolby.DolbyConstants.Companion.PREF_HP_VIRTUALIZER
import co.aospa.dolby.DolbyConstants.Companion.PREF_IEQ
import co.aospa.dolby.DolbyConstants.Companion.PREF_IEQ_AMOUNT
import co.aospa.dolby.DolbyConstants.Companion.PREF_MID_LEVEL
import co.aospa.dolby.DolbyConstants.Companion.PREF_PROFILE
import co.aospa.dolby.DolbyConstants.Companion.PREF_REVERB
import co.aospa.dolby.DolbyConstants.Companion.PREF_REVERB_AMOUNT
import co.aospa.dolby.DolbyConstants.Companion.PREF_SPK_VIRTUALIZER
import co.aospa.dolby.DolbyConstants.Companion.PREF_STEREO
import co.aospa.dolby.DolbyConstants.Companion.PREF_TREBLE_LEVEL
import co.aospa.dolby.DolbyConstants.Companion.PREF_VIRTUAL_BASS
import co.aospa.dolby.DolbyConstants.Companion.PREF_VOLUME
import co.aospa.dolby.DolbyConstants.Companion.PREF_VOLUME_AMOUNT
import co.aospa.dolby.DolbyController
import co.aospa.dolby.R
import co.aospa.dolby.preference.DolbyPreferenceStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The DAP stereo-widening parameter is a continuous value in this range. */
private const val STEREO_MIN = 4
private const val STEREO_MAX = 64
private const val STEREO_DEFAULT = 32

/**
 * Immutable snapshot of everything the Home and Advanced tabs render.
 *
 * The controller owns the real Dolby state. This model is only a cache that is refreshed after
 * every write, so the Compose UI never has to talk to the effect directly.
 */
data class DolbyUiState(
    val dsOn: Boolean = true,
    val profile: Int = 0,
    val profileName: String = "",
    val presetName: String = "",
    val presetGains: List<Int> = List(10) { 0 },
    val ieq: Int = 0,
    val ieqAmount: Int = 0,
    val dialogue: Int = 0,
    val dialogueDucking: Int = 0,
    val bass: Boolean = false,
    val bassLevel: Int = 0,
    val bassCurve: Int = 0,
    val midLevel: Int = 0,
    val trebleLevel: Int = 0,
    val virtualBass: Boolean = false,
    val reverbSuppression: Boolean = false,
    val reverbAmount: Int = 0,
    val speakerVirtualizer: Boolean = false,
    val headphoneVirtualizer: Boolean = false,
    val stereo: Int = 32,
    val volumeLeveler: Boolean = false,
    val volumeLevelerAmount: Int = 0,
    val labParams: Map<Int, Int> = emptyMap(),
    val labLoading: Boolean = false,
    val isOnSpeaker: Boolean = true,
    val deviceName: String = "",
    val stereoSupported: Boolean = true,
) {
    val enabled: Boolean
        get() = dsOn && profile != -1
}

/**
 * Bridges the existing [DolbyController] and the profile-scoped preference stores to Compose.
 *
 * Writes deliberately go through both the controller and [DolbyPreferenceStore]: the controller
 * applies the value to the running effect, while the store keeps the same keys and the same
 * `profile_<id>` files that [DolbyController.onBootCompleted] reads back on boot.
 */
class DolbyViewModel(application: Application) : ViewModel() {

    private val context = application.applicationContext
    private val controller = DolbyController.getInstance(context)
    private val audioManager = context.getSystemService(AudioManager::class.java)!!
    private val handler = Handler(Looper.getMainLooper())

    private val store =
        DolbyPreferenceStore(context).apply {
            // The controller can briefly lose control of the effect; fall back to Dynamic.
            profile = runCatching { controller.profile }.getOrDefault(0)
        }

    private val _uiState = MutableStateFlow(DolbyUiState())
    val uiState = _uiState.asStateFlow()

    private val audioDeviceCallback =
        object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<AudioDeviceInfo>) {
                refresh()
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<AudioDeviceInfo>) {
                refresh()
            }
        }

    init {
        audioManager.registerAudioDeviceCallback(audioDeviceCallback, handler)
        refresh()
    }

    fun refresh() {
        val previous = _uiState.value
        val profile = runCatching { controller.profile }.getOrDefault(previous.profile)
        if (store.profile != profile) store.profile = profile

        val dsOn = runCatching { controller.dsOn }.getOrDefault(previous.dsOn)
        val valid = profile != -1
        val unknown = context.getString(R.string.dolby_unknown)
        val profileName =
            if (valid) {
                runCatching { controller.getProfileName() }.getOrNull() ?: unknown
            } else {
                unknown
            }

        val storedInt = { key: String, fallback: Int ->
            store.getString(key, null)?.toIntOrNull() ?: fallback
        }

        val stereoSupported =
            context.resources.getBoolean(R.bool.dolby_stereo_widening_supported)
        val base =
            previous.copy(
                dsOn = dsOn,
                profile = profile,
                profileName = profileName,
                isOnSpeaker = isOnSpeaker(),
                deviceName = currentDeviceName(),
                stereoSupported = stereoSupported,
                // Tone levels live in prefs, so they are available even while Dolby is off. A
                // missing key means the shelf is off, which is also what a profile reset leaves.
                bassLevel = storedInt(PREF_BASS_LEVEL, 0),
                bassCurve = storedInt(PREF_BASS_CURVE, 0),
                midLevel = storedInt(PREF_MID_LEVEL, 0),
                trebleLevel = storedInt(PREF_TREBLE_LEVEL, 0),
            )

        // Reading DAP parameters requires a live effect. Mirror the old preference screen and
        // skip them while Dolby is off or the profile is unknown.
        if (!dsOn || !valid) {
            _uiState.value = base
            return
        }

        // Each parameter is read on its own. A single failing getter (the effect can briefly lose
        // control, or a tuning may not expose a parameter) must not discard every other value and
        // leave the whole card stale. Fall back to the profile-scoped preference we wrote earlier.
        // The effect can report an out-of-range or stale value for the widening amount. The
        // profile-scoped preference is what this app wrote on the last change and what boot
        // restore replays, so it is the authoritative value for the control.
        val stereo =
            if (!stereoSupported) {
                0
            } else {
                val stored = store.getString(PREF_STEREO, null)?.toIntOrNull()
                val effectValue =
                    runCatching { controller.getStereoWideningAmount(profile) }.getOrNull()
                (stored ?: effectValue?.takeIf { it in STEREO_MIN..STEREO_MAX } ?: STEREO_DEFAULT)
                    .coerceIn(STEREO_MIN, STEREO_MAX)
            }

        _uiState.value =
            base.copy(
                presetName =
                    runCatching { controller.getPresetName() }.getOrDefault(previous.presetName),
                presetGains =
                    runCatching { parseGains(controller.getPreset(profile)) }
                        .getOrDefault(previous.presetGains),
                ieq = runCatching { controller.getIeqPreset(profile) }
                    .getOrElse { storedInt(PREF_IEQ, previous.ieq) },
                ieqAmount = runCatching { controller.getIeqAmount(profile) }
                    .getOrElse { storedInt(PREF_IEQ_AMOUNT, previous.ieqAmount) },
                dialogue =
                    runCatching { controller.getDialogueEnhancerAmount(profile) }
                        .getOrElse { storedInt(PREF_DIALOGUE, previous.dialogue) },
                dialogueDucking = runCatching { controller.getDialogueDucking(profile) }
                    .getOrElse { storedInt(PREF_DIALOGUE_DUCKING, previous.dialogueDucking) },
                bass =
                    runCatching { controller.getBassEnhancerEnabled(profile) }
                        .getOrElse { store.getBoolean(PREF_BASS, previous.bass) },
                virtualBass =
                    runCatching { controller.getVirtualBassEnabled(profile) }
                        .getOrElse { store.getBoolean(PREF_VIRTUAL_BASS, previous.virtualBass) },
                reverbSuppression =
                    runCatching { controller.getReverbSuppressionEnabled(profile) }
                        .getOrElse { store.getBoolean(PREF_REVERB, previous.reverbSuppression) },
                reverbAmount =
                    runCatching { controller.getReverbSuppressionAmount(profile) }
                        .getOrElse { storedInt(PREF_REVERB_AMOUNT, previous.reverbAmount) },
                speakerVirtualizer =
                    runCatching { controller.getSpeakerVirtEnabled(profile) }
                        .getOrElse { store.getBoolean(PREF_SPK_VIRTUALIZER, previous.speakerVirtualizer) },
                headphoneVirtualizer =
                    runCatching { controller.getHeadphoneVirtEnabled(profile) }
                        .getOrElse {
                            store.getBoolean(PREF_HP_VIRTUALIZER, previous.headphoneVirtualizer)
                        },
                stereo = stereo,
                volumeLeveler =
                    runCatching { controller.getVolumeLevelerEnabled(profile) }
                        .getOrElse { store.getBoolean(PREF_VOLUME, previous.volumeLeveler) },
                volumeLevelerAmount =
                    runCatching { controller.getVolumeLevelerAmount(profile) }
                        .getOrElse { storedInt(PREF_VOLUME_AMOUNT, previous.volumeLevelerAmount) },
            )
    }

    fun setDsOn(value: Boolean) {
        applyChange { controller.setDsOnAndPersist(value) }
    }

    fun setProfile(value: Int) {
        applyChange {
            store.profile = value
            store.putString(PREF_PROFILE, value.toString())
            controller.profile = value
        }
    }

    fun setIeq(value: Int) {
        applyChange {
            store.putString(PREF_IEQ, value.toString())
            controller.setIeqPreset(value)
        }
    }

    fun setIeqAmount(value: Int) {
        applyChange {
            store.putString(PREF_IEQ_AMOUNT, value.toString())
            controller.setIeqAmount(value)
        }
    }

    fun setDialogue(value: Int) {
        applyChange {
            store.putString(PREF_DIALOGUE, value.toString())
            controller.setDialogueEnhancerAmount(value)
        }
    }

    fun setDialogueDucking(value: Int) {
        applyChange {
            store.putString(PREF_DIALOGUE_DUCKING, value.toString())
            controller.setDialogueDucking(value)
        }
    }

    fun setBass(enabled: Boolean) {
        applyChange {
            store.putBoolean(PREF_BASS, enabled)
            controller.setBassEnhancerEnabled(enabled)
        }
    }

    fun setBassLevel(value: Int) {
        val level = value.coerceIn(0, 100)
        _uiState.value = _uiState.value.copy(bassLevel = level)
        applyChange {
            store.putString(PREF_BASS_LEVEL, level.toString())
            controller.setBassLevel(level)
        }
    }

    fun setBassCurve(value: Int) {
        _uiState.value = _uiState.value.copy(bassCurve = value)
        applyChange {
            store.putString(PREF_BASS_CURVE, value.toString())
            controller.setBassCurve(value)
        }
    }

    fun setMidLevel(value: Int) {
        val level = value.coerceIn(0, 100)
        _uiState.value = _uiState.value.copy(midLevel = level)
        applyChange {
            store.putString(PREF_MID_LEVEL, level.toString())
            controller.setMidLevel(level)
        }
    }

    fun setTrebleLevel(value: Int) {
        val level = value.coerceIn(0, 100)
        _uiState.value = _uiState.value.copy(trebleLevel = level)
        applyChange {
            store.putString(PREF_TREBLE_LEVEL, level.toString())
            controller.setTrebleLevel(level)
        }
    }

    fun setVirtualBass(enabled: Boolean) {
        applyChange {
            store.putBoolean(PREF_VIRTUAL_BASS, enabled)
            controller.setVirtualBassEnabled(enabled)
        }
    }

    fun setReverbSuppression(enabled: Boolean) {
        applyChange {
            store.putBoolean(PREF_REVERB, enabled)
            controller.setReverbSuppressionEnabled(enabled)
        }
    }

    fun setReverbAmount(value: Int) {
        applyChange {
            store.putString(PREF_REVERB_AMOUNT, value.toString())
            controller.setReverbSuppressionAmount(value)
        }
    }

    fun setVolumeLeveler(enabled: Boolean) {
        applyChange {
            store.putBoolean(PREF_VOLUME, enabled)
            controller.setVolumeLevelerEnabled(enabled)
        }
    }

    fun setVolumeLevelerAmount(value: Int) {
        applyChange {
            store.putString(PREF_VOLUME_AMOUNT, value.toString())
            controller.setVolumeLevelerAmount(value)
        }
    }

    fun setSpeakerVirtualizer(enabled: Boolean) {
        applyChange {
            store.putBoolean(PREF_SPK_VIRTUALIZER, enabled)
            controller.setSpeakerVirtEnabled(enabled)
        }
    }

    fun setHeadphoneVirtualizer(enabled: Boolean) {
        applyChange {
            store.putBoolean(PREF_HP_VIRTUALIZER, enabled)
            controller.setHeadphoneVirtEnabled(enabled)
        }
    }

    fun setStereo(value: Int) {
        if (!context.resources.getBoolean(R.bool.dolby_stereo_widening_supported)) return
        val clamped = value.coerceIn(STEREO_MIN, STEREO_MAX)
        // Reflect the new strength immediately; refresh() re-reads it afterwards.
        _uiState.value = _uiState.value.copy(stereo = clamped)
        applyChange {
            store.putString(PREF_STEREO, clamped.toString())
            controller.setStereoWideningAmount(clamped)
        }
    }

    /**
     * Probes the raw DAP ids off the main thread. The effect call is synchronous and can take a
     * moment, so the Advanced tab asks for this when it becomes visible instead of blocking Home.
     */
    fun refreshLabParams() {
        val state = _uiState.value
        val profile = state.profile
        if (!state.dsOn || profile == -1) {
            _uiState.value = state.copy(labParams = emptyMap(), labLoading = false)
            return
        }
        _uiState.value = state.copy(labLoading = true)
        viewModelScope.launch {
            val params =
                withContext(Dispatchers.IO) {
                    runCatching { controller.getLabParams(profile) }
                        .getOrDefault(emptyMap<Int, Int>())
                }
            // The profile may have changed while the probe was running; drop the stale result.
            if (_uiState.value.profile == profile) {
                _uiState.value =
                    _uiState.value.copy(labParams = params, labLoading = false)
            }
        }
    }

    fun setLabParam(paramId: Int, value: Int) {
        val profile = _uiState.value.profile
        if (profile == -1) return
        // Reflect the drag immediately; the effect write follows on the IO dispatcher.
        _uiState.value = _uiState.value.copy(labParams = _uiState.value.labParams + (paramId to value))
        viewModelScope.launch {
            runCatching {
                    withContext(Dispatchers.IO) { controller.setLabParam(profile, paramId, value) }
                }
                .onFailure { Log.e(TAG, "Failed to set lab param $paramId", it) }
        }
    }

    fun resetLabParams() {
        val profile = _uiState.value.profile
        if (profile == -1) return
        viewModelScope.launch {
            runCatching {
                    withContext(Dispatchers.IO) { controller.resetLabParams(profile) }
                }
                .onFailure { Log.e(TAG, "Failed to reset lab params", it) }
            refreshLabParams()
        }
    }

    fun resetProfile() {
        runCatching { controller.resetProfileSpecificSettings() }
            .onFailure { Log.e(TAG, "Failed to reset profile", it) }
        // The profile file was deleted; re-acquire a fresh SharedPreferences instance.
        store.profile = runCatching { controller.profile }.getOrDefault(store.profile)
        refresh()
        _uiState.value = _uiState.value.copy(labParams = emptyMap(), labLoading = false)
    }

    /**
     * Applies a controller write without letting a transient effect failure take the UI down.
     * The preference write happens inside [block] first, so the value is still restored on boot.
     */
    private inline fun applyChange(block: () -> Unit) {
        runCatching(block).onFailure { Log.e(TAG, "Failed to apply Dolby change", it) }
        refresh()
    }

    override fun onCleared() {
        audioManager.unregisterAudioDeviceCallback(audioDeviceCallback)
        super.onCleared()
    }

    /**
     * `getDevicesForAttributes` reports the active route as [android.media.AudioDeviceAttributes],
     * not as an [AudioDeviceInfo]. Map it back onto the matching output so the rest of the view
     * model can keep using device type, address and product name.
     */
    private fun currentDevice(): AudioDeviceInfo? {
        val routed =
            runCatching { audioManager.getDevicesForAttributes(ATTRIBUTES_MEDIA).firstOrNull() }
                .getOrNull() ?: return null
        val outputs =
            runCatching { audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS) }
                .getOrNull() ?: return null
        val address = routed.address.orEmpty()
        return outputs.firstOrNull {
            it.isSink &&
                it.type == routed.type &&
                (address.isEmpty() || it.address == address)
        } ?: outputs.firstOrNull { it.isSink && it.type == routed.type }
    }

    private fun isOnSpeaker(): Boolean {
        val device = currentDevice()
        return device == null || device.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
    }

    /**
     * Name of the routed media device, so the Home header can show the actual output instead of
     * calling every non-speaker device "Headphones".
     */
    private fun currentDeviceName(): String {
        val device = currentDevice() ?: return context.getString(R.string.dolby_phone_speaker)
        if (device.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) {
            return context.getString(R.string.dolby_phone_speaker)
        }
        return device.productName?.toString()?.takeIf { it.isNotBlank() }
            ?: context.getString(R.string.dolby_headphones)
    }

    private fun parseGains(raw: String): List<Int> =
        raw.split(',')
            .mapNotNull { it.trim().toIntOrNull() }
            .filterIndexed { index, _ -> index % 2 == 0 }
            .take(10)
            .let { if (it.size == 10) it else ZERO_GAINS }

    companion object {
        private const val TAG = "DolbyViewModel"
        private val ATTRIBUTES_MEDIA =
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build()
        private val ZERO_GAINS = List(10) { 0 }

        val Factory = viewModelFactory {
            initializer {
                DolbyViewModel(
                    this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]!!
                )
            }
        }
    }
}
