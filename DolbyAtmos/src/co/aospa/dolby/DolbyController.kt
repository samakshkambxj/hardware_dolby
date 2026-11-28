/*
 * Copyright (C) 2023-24 Paranoid Android
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.dolby

import android.content.Context
import android.content.SharedPreferences
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioManager.AudioPlaybackCallback
import android.media.AudioPlaybackConfiguration
import android.os.Handler
import android.util.Log
import androidx.preference.PreferenceManager
import co.aospa.dolby.DolbyConstants.Companion.dlog
import co.aospa.dolby.DolbyConstants.DsParam

internal class DolbyController private constructor(private val context: Context) {
    private var dolbyEffect = DolbyAudioEffect(EFFECT_PRIORITY, audioSession = 0)
    private val audioManager = context.getSystemService(AudioManager::class.java)!!
    private val handler = Handler(context.mainLooper)
    private val stereoWideningSupported =
        context.getResources().getBoolean(R.bool.dolby_stereo_widening_supported)

    // Tuning Lab support cache. Probes the effect once per id and remembers the answer.
    private val labLock = Any()
    private val labSupportCache = mutableMapOf<Int, Boolean>()
    private val labDiscoveredIds = mutableSetOf<Int>()

    // Restore current profile on every media session
    private val playbackCallback =
        object : AudioPlaybackCallback() {
            override fun onPlaybackConfigChanged(configs: List<AudioPlaybackConfiguration>) {
                val isPlaying =
                    configs.any {
                        it.playerState == AudioPlaybackConfiguration.PLAYER_STATE_STARTED
                    }
                dlog(TAG, "onPlaybackConfigChanged: isPlaying=$isPlaying")
                if (isPlaying) setCurrentProfile()
            }
        }

    // Restore current profile on audio device change
    private val audioDeviceCallback =
        object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<AudioDeviceInfo>) {
                dlog(TAG, "onAudioDevicesAdded")
                setCurrentProfile()
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<AudioDeviceInfo>) {
                dlog(TAG, "onAudioDevicesRemoved")
                setCurrentProfile()
            }
        }

    private var registerCallbacks = false
        set(value) {
            if (field == value) return
            field = value
            dlog(TAG, "setRegisterCallbacks($value)")
            if (value) {
                audioManager.registerAudioPlaybackCallback(playbackCallback, handler)
                audioManager.registerAudioDeviceCallback(audioDeviceCallback, handler)
            } else {
                audioManager.unregisterAudioPlaybackCallback(playbackCallback)
                audioManager.unregisterAudioDeviceCallback(audioDeviceCallback)
            }
        }

    var dsOn: Boolean
        get() = dolbyEffect.dsOn.also { dlog(TAG, "getDsOn: $it") }
        set(value) {
            dlog(TAG, "setDsOn: $value")
            checkEffect()
            dolbyEffect.dsOn = value
            registerCallbacks = value
            if (value) setCurrentProfile()
        }

    var profile: Int
        get() = dolbyEffect.profile.also { dlog(TAG, "getProfile: $it") }
        set(value) {
            dlog(TAG, "setProfile: $value")
            checkEffect()
            dolbyEffect.profile = value
        }

    init {
        dlog(TAG, "initialized")
    }

    fun onBootCompleted() {
        dlog(TAG, "onBootCompleted")

        // Restore our main settings
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        runCatching { dsOn = prefs.getBoolean(DolbyConstants.PREF_ENABLE, true) }
            .onFailure { Log.e(TAG, "Failed to restore enabled state", it) }

        context.resources
            .getStringArray(R.array.dolby_profile_values)
            .mapNotNull { it.toIntOrNull() }
            .forEach { profile ->
                runCatching {
                        // Reset dolby first to prevent it from loading bad settings
                        dolbyEffect.resetProfileSpecificSettings(profile)
                        // Now restore our profile-specific settings
                        restoreSettings(profile)
                    }
                    .onFailure { Log.e(TAG, "Failed to restore profile $profile", it) }
            }

        // Finally restore the current profile.
        runCatching { setCurrentProfile() }
            .onFailure { Log.e(TAG, "Failed to restore current profile", it) }
    }

    private fun restoreSettings(profile: Int) {
        dlog(TAG, "restoreSettings(profile=$profile)")
        val prefs = profilePrefs(profile)
        setPreset(prefs.getString(DolbyConstants.PREF_PRESET, getPreset(profile))!!, profile)
        setIeqPreset(
            prefs.getString(DolbyConstants.PREF_IEQ, getIeqPreset(profile).toString())!!.toInt(),
            profile,
        )
        setHeadphoneVirtEnabled(
            prefs.getBoolean(DolbyConstants.PREF_HP_VIRTUALIZER, getHeadphoneVirtEnabled(profile)),
            profile,
        )
        setSpeakerVirtEnabled(
            prefs.getBoolean(DolbyConstants.PREF_SPK_VIRTUALIZER, getSpeakerVirtEnabled(profile)),
            profile,
        )
        setStereoWideningAmount(
            prefs
                .getString(
                    DolbyConstants.PREF_STEREO,
                    getStereoWideningAmount(profile).toString(),
                )!!
                .toInt(),
            profile,
        )
        setDialogueEnhancerAmount(
            prefs
                .getString(
                    DolbyConstants.PREF_DIALOGUE,
                    getDialogueEnhancerAmount(profile).toString(),
                )!!
                .toInt(),
            profile,
        )
        setBassEnhancerEnabled(
            prefs.getBoolean(DolbyConstants.PREF_BASS, getBassEnhancerEnabled(profile)),
            profile,
        )
        setVolumeLevelerEnabled(
            prefs.getBoolean(DolbyConstants.PREF_VOLUME, getVolumeLevelerEnabled(profile)),
            profile,
        )

        // Advanced parameters. Only replay keys that were written, so a fresh profile keeps the
        // tuning defaults instead of overwriting them with zeros.
        prefsIntOrNull(prefs, DolbyConstants.PREF_IEQ_AMOUNT)?.let { setIeqAmount(it, profile) }
        prefsIntOrNull(prefs, DolbyConstants.PREF_DIALOGUE_DUCKING)?.let {
            setDialogueDucking(it, profile)
        }
        prefsIntOrNull(prefs, DolbyConstants.PREF_VOLUME_AMOUNT)?.let {
            setVolumeLevelerAmount(it, profile)
        }
        if (prefs.contains(DolbyConstants.PREF_VIRTUAL_BASS)) {
            setVirtualBassEnabled(prefs.getBoolean(DolbyConstants.PREF_VIRTUAL_BASS, false), profile)
        }
        if (prefs.contains(DolbyConstants.PREF_REVERB)) {
            setReverbSuppressionEnabled(
                prefs.getBoolean(DolbyConstants.PREF_REVERB, false),
                profile,
            )
        }
        prefsIntOrNull(prefs, DolbyConstants.PREF_REVERB_AMOUNT)?.let {
            setReverbSuppressionAmount(it, profile)
        }

        // Tone levels are layered on top of the preset by setPreset(); re-apply in case the preset
        // was restored from the effect instead of the stored base.
        runCatching { applyToneGains(profile) }
            .onFailure { Log.e(TAG, "Failed to apply tone gains", it) }

        restoreLabParams(profile)
    }

    private fun checkEffect() {
        if (!dolbyEffect.hasControl()) {
            Log.w(TAG, "lost control, recreating effect")
            dolbyEffect.release()
            dolbyEffect = DolbyAudioEffect(EFFECT_PRIORITY, audioSession = 0)
        }
    }

    private fun setCurrentProfile() {
        dlog(TAG, "setCurrentProfile")
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        profile = prefs.getString(DolbyConstants.PREF_PROFILE, "0" /*dynamic*/)!!.toInt()
    }

    fun setDsOnAndPersist(dsOn: Boolean) {
        this.dsOn = dsOn
        PreferenceManager.getDefaultSharedPreferences(context)
            .edit()
            .putBoolean(DolbyConstants.PREF_ENABLE, dsOn)
            .apply()
    }

    fun getProfileName(): String? {
        val profile = dolbyEffect.profile.toString()
        val profiles = context.resources.getStringArray(R.array.dolby_profile_values)
        val profileIndex = profiles.indexOf(profile)
        dlog(TAG, "getProfileName: profile=$profile index=$profileIndex")
        return if (profileIndex == -1) null
        else context.resources.getStringArray(R.array.dolby_profile_entries)[profileIndex]
    }

    fun resetProfileSpecificSettings() {
        dlog(TAG, "resetProfileSpecificSettings")
        checkEffect()
        dolbyEffect.resetProfileSpecificSettings()
        context.deleteSharedPreferences("profile_$profile")
        synchronized(labLock) {
            labSupportCache.clear()
            labDiscoveredIds.clear()
        }
    }

    fun getPreset(profile: Int = this.profile): String {
        val gains = dolbyEffect.getDapParameter(DsParam.GEQ_BAND_GAINS, profile)
        return gains.joinToString(separator = ",").also { dlog(TAG, "getPreset: $it") }
    }

    /**
     * Writes the base (tone-free) equalizer preset and layers the bass/mid/treble shelves on top.
     * The base is persisted so a later tone change can be recomputed without stacking gains.
     */
    fun setPreset(value: String, profile: Int = this.profile) {
        dlog(TAG, "setPreset: $value")
        checkEffect()
        val base = parseGains(value)
        if (base.isEmpty()) return
        profilePrefs(profile)
            .edit()
            .putString(DolbyConstants.PREF_PRESET, base.joinToString(","))
            .apply()
        applyToneGains(base, profile)
    }

    fun getPresetName(): String {
        // Match the stored base preset, not the tone-adjusted effective curve, so enabling a tone
        // shelf does not rename the selected equalizer preset to "Custom".
        val base = profilePrefs(profile).getString(DolbyConstants.PREF_PRESET, null) ?: getPreset()
        val presets = context.resources.getStringArray(R.array.dolby_preset_values)
        val presetIndex = presets.indexOf(base)
        return if (presetIndex == -1) {
            "Custom"
        } else {
            context.resources.getStringArray(R.array.dolby_preset_entries)[presetIndex]
        }
    }

    fun getHeadphoneVirtEnabled(profile: Int = this.profile) =
        dolbyEffect.getDapParameterBool(DsParam.HEADPHONE_VIRTUALIZER, profile).also {
            dlog(TAG, "getHeadphoneVirtEnabled: $it")
        }

    fun setHeadphoneVirtEnabled(value: Boolean, profile: Int = this.profile) {
        dlog(TAG, "setHeadphoneVirtEnabled: $value")
        checkEffect()
        dolbyEffect.setDapParameter(DsParam.HEADPHONE_VIRTUALIZER, value, profile)
    }

    fun getSpeakerVirtEnabled(profile: Int = this.profile) =
        dolbyEffect.getDapParameterBool(DsParam.SPEAKER_VIRTUALIZER, profile).also {
            dlog(TAG, "getSpeakerVirtEnabled: $it")
        }

    fun setSpeakerVirtEnabled(value: Boolean, profile: Int = this.profile) {
        dlog(TAG, "setSpeakerVirtEnabled: $value")
        checkEffect()
        dolbyEffect.setDapParameter(DsParam.SPEAKER_VIRTUALIZER, value, profile)
    }

    fun getBassEnhancerEnabled(profile: Int = this.profile) =
        dolbyEffect.getDapParameterBool(DsParam.BASS_ENHANCER_ENABLE, profile).also {
            dlog(TAG, "getBassEnhancerEnabled: $it")
        }

    fun setBassEnhancerEnabled(value: Boolean, profile: Int = this.profile) {
        dlog(TAG, "setBassEnhancerEnabled: $value")
        checkEffect()
        dolbyEffect.setDapParameter(DsParam.BASS_ENHANCER_ENABLE, value, profile)
    }

    fun getVolumeLevelerEnabled(profile: Int = this.profile) =
        dolbyEffect.getDapParameterBool(DsParam.VOLUME_LEVELER_ENABLE, profile).also {
            dlog(TAG, "getVolumeLevelerEnabled: $it")
        }

    fun setVolumeLevelerEnabled(value: Boolean, profile: Int = this.profile) {
        dlog(TAG, "setVolumeLevelerEnabled: $value")
        checkEffect()
        dolbyEffect.setDapParameter(DsParam.VOLUME_LEVELER_ENABLE, value, profile)
    }

    fun getStereoWideningAmount(profile: Int = this.profile) =
        if (!stereoWideningSupported) {
            0
        } else {
            dolbyEffect.getDapParameterInt(DsParam.STEREO_WIDENING_AMOUNT, profile).also {
                dlog(TAG, "getStereoWideningAmount: $it")
            }
        }

    fun setStereoWideningAmount(value: Int, profile: Int = this.profile) {
        if (!stereoWideningSupported) return
        dlog(TAG, "setStereoWideningAmount: $value")
        checkEffect()
        dolbyEffect.setDapParameter(DsParam.STEREO_WIDENING_AMOUNT, value, profile)
    }

    fun getDialogueEnhancerAmount(profile: Int = this.profile): Int {
        val enabled = dolbyEffect.getDapParameterBool(DsParam.DIALOGUE_ENHANCER_ENABLE, profile)
        val amount =
            if (enabled) {
                dolbyEffect.getDapParameterInt(DsParam.DIALOGUE_ENHANCER_AMOUNT, profile)
            } else 0
        dlog(TAG, "getDialogueEnhancerAmount: enabled=$enabled amount=$amount")
        return amount
    }

    fun setDialogueEnhancerAmount(value: Int, profile: Int = this.profile) {
        dlog(TAG, "setDialogueEnhancerAmount: $value")
        checkEffect()
        dolbyEffect.setDapParameter(DsParam.DIALOGUE_ENHANCER_ENABLE, (value > 0), profile)
        dolbyEffect.setDapParameter(DsParam.DIALOGUE_ENHANCER_AMOUNT, value, profile)
    }

    fun getIeqPreset(profile: Int = this.profile) =
        dolbyEffect.getDapParameterInt(DsParam.IEQ_PRESET, profile).also {
            dlog(TAG, "getIeqPreset: $it")
        }

    fun setIeqPreset(value: Int, profile: Int = this.profile) {
        dlog(TAG, "setIeqPreset: $value")
        checkEffect()
        dolbyEffect.setDapParameter(DsParam.IEQ_PRESET, value, profile)
    }

    // ---------------------------------------------------------------------------------------------
    // Advanced DAP parameters (ids 107, 109, 112, 114, 115, 116)
    // ---------------------------------------------------------------------------------------------

    fun getIeqAmount(profile: Int = this.profile) =
        dolbyEffect.getDapParameterInt(DsParam.IEQ_AMOUNT, profile).also {
            dlog(TAG, "getIeqAmount: $it")
        }

    fun setIeqAmount(value: Int, profile: Int = this.profile) {
        dlog(TAG, "setIeqAmount: $value")
        checkEffect()
        dolbyEffect.setDapParameter(DsParam.IEQ_AMOUNT, value, profile)
    }

    fun getDialogueDucking(profile: Int = this.profile) =
        dolbyEffect.getDapParameterInt(DsParam.DIALOGUE_ENHANCER_DUCKING, profile).also {
            dlog(TAG, "getDialogueDucking: $it")
        }

    fun setDialogueDucking(value: Int, profile: Int = this.profile) {
        dlog(TAG, "setDialogueDucking: $value")
        checkEffect()
        dolbyEffect.setDapParameter(DsParam.DIALOGUE_ENHANCER_DUCKING, value, profile)
    }

    fun getVolumeLevelerAmount(profile: Int = this.profile) =
        dolbyEffect.getDapParameterInt(DsParam.VOLUME_LEVELER_AMOUNT, profile).also {
            dlog(TAG, "getVolumeLevelerAmount: $it")
        }

    fun setVolumeLevelerAmount(value: Int, profile: Int = this.profile) {
        dlog(TAG, "setVolumeLevelerAmount: $value")
        checkEffect()
        dolbyEffect.setDapParameter(DsParam.VOLUME_LEVELER_AMOUNT, value, profile)
    }

    fun getVirtualBassEnabled(profile: Int = this.profile) =
        dolbyEffect.getDapParameterBool(DsParam.VIRTUAL_BASS_ENABLE, profile).also {
            dlog(TAG, "getVirtualBassEnabled: $it")
        }

    fun setVirtualBassEnabled(value: Boolean, profile: Int = this.profile) {
        dlog(TAG, "setVirtualBassEnabled: $value")
        checkEffect()
        dolbyEffect.setDapParameter(DsParam.VIRTUAL_BASS_ENABLE, value, profile)
    }

    fun getReverbSuppressionEnabled(profile: Int = this.profile) =
        dolbyEffect.getDapParameterBool(DsParam.REVERB_SUPPRESSION_ENABLE, profile).also {
            dlog(TAG, "getReverbSuppressionEnabled: $it")
        }

    fun setReverbSuppressionEnabled(value: Boolean, profile: Int = this.profile) {
        dlog(TAG, "setReverbSuppressionEnabled: $value")
        checkEffect()
        dolbyEffect.setDapParameter(DsParam.REVERB_SUPPRESSION_ENABLE, value, profile)
    }

    fun getReverbSuppressionAmount(profile: Int = this.profile) =
        dolbyEffect.getDapParameterInt(DsParam.REVERB_SUPPRESSION_AMOUNT, profile).also {
            dlog(TAG, "getReverbSuppressionAmount: $it")
        }

    fun setReverbSuppressionAmount(value: Int, profile: Int = this.profile) {
        dlog(TAG, "setReverbSuppressionAmount: $value")
        checkEffect()
        dolbyEffect.setDapParameter(DsParam.REVERB_SUPPRESSION_AMOUNT, value, profile)
    }

    // ---------------------------------------------------------------------------------------------
    // Tone shelves (bass / mid / treble) implemented as weighted GEQ gains, like the 17 branch
    // ---------------------------------------------------------------------------------------------

    fun getBassLevel(profile: Int = this.profile) = prefsInt(profile, DolbyConstants.PREF_BASS_LEVEL, 0)

    fun setBassLevel(value: Int, profile: Int = this.profile) {
        val level = value.coerceIn(0, 100)
        dlog(TAG, "setBassLevel: $level")
        profilePrefs(profile)
            .edit()
            .putString(DolbyConstants.PREF_BASS_LEVEL, level.toString())
            .putBoolean(DolbyConstants.PREF_BASS, level > 0)
            .apply()
        checkEffect()
        applyToneGains(profile)
        // The 17 branch keeps the dedicated bass enhancer in step with the shelf slider.
        setBassEnhancerEnabled(level > 0, profile)
    }

    fun getBassCurve(profile: Int = this.profile) =
        prefsInt(profile, DolbyConstants.PREF_BASS_CURVE, 0)

    fun setBassCurve(value: Int, profile: Int = this.profile) {
        val curve = value.coerceIn(0, BASS_CURVES.lastIndex)
        dlog(TAG, "setBassCurve: $curve")
        profilePrefs(profile)
            .edit()
            .putString(DolbyConstants.PREF_BASS_CURVE, curve.toString())
            .apply()
        checkEffect()
        applyToneGains(profile)
    }

    fun getMidLevel(profile: Int = this.profile) = prefsInt(profile, DolbyConstants.PREF_MID_LEVEL, 0)

    fun setMidLevel(value: Int, profile: Int = this.profile) {
        val level = value.coerceIn(0, 100)
        dlog(TAG, "setMidLevel: $level")
        profilePrefs(profile)
            .edit()
            .putString(DolbyConstants.PREF_MID_LEVEL, level.toString())
            .apply()
        checkEffect()
        applyToneGains(profile)
    }

    fun getTrebleLevel(profile: Int = this.profile) =
        prefsInt(profile, DolbyConstants.PREF_TREBLE_LEVEL, 0)

    fun setTrebleLevel(value: Int, profile: Int = this.profile) {
        val level = value.coerceIn(0, 100)
        dlog(TAG, "setTrebleLevel: $level")
        profilePrefs(profile)
            .edit()
            .putString(DolbyConstants.PREF_TREBLE_LEVEL, level.toString())
            .apply()
        checkEffect()
        applyToneGains(profile)
    }

    /** Recomputes the effective GEQ gains from the stored base preset plus the tone shelves. */
    private fun applyToneGains(profile: Int = this.profile) {
        checkEffect()
        val prefs = profilePrefs(profile)
        val stored = prefs.getString(DolbyConstants.PREF_PRESET, null)
        val base =
            if (!stored.isNullOrEmpty()) {
                parseGains(stored)
            } else {
                // Nothing stored yet: adopt the effect's current curve as the base and persist it,
                // otherwise the next tone change would stack on top of the already-adjusted gains.
                val current = dolbyEffect.getDapParameter(DsParam.GEQ_BAND_GAINS, profile)
                prefs
                    .edit()
                    .putString(DolbyConstants.PREF_PRESET, current.joinToString(","))
                    .apply()
                current
            }
        applyToneGains(base, profile)
    }

    private fun applyToneGains(base: IntArray, profile: Int) {
        if (base.isEmpty()) return
        val tone = toneGains(base.size, profile)
        val effective =
            IntArray(base.size) { index ->
                (base[index] + tone.getOrElse(index) { 0 }).coerceIn(GAIN_MIN, GAIN_MAX)
            }
        dolbyEffect.setDapParameter(DsParam.GEQ_BAND_GAINS, effective, profile)
    }

    private fun toneGains(size: Int, profile: Int): IntArray {
        val gains = IntArray(size)
        val prefs = profilePrefs(profile)

        val bassLevel = prefsIntOrNull(prefs, DolbyConstants.PREF_BASS_LEVEL) ?: 0
        if (bassLevel > 0) {
            val curve = prefsIntOrNull(prefs, DolbyConstants.PREF_BASS_CURVE) ?: 0
            val weights = BASS_CURVES.getOrElse(curve) { BASS_CURVES[0] }
            val base = bassLevel * BASS_GAIN_MULTIPLIER
            for (index in weights.indices) {
                if (index >= size) break
                gains[index] += (base * weights[index]).toInt()
            }
        }

        val midLevel = prefsIntOrNull(prefs, DolbyConstants.PREF_MID_LEVEL) ?: 0
        if (midLevel > 0) {
            val gain = (midLevel * MID_GAIN_MULTIPLIER).toInt()
            for (index in MID_BAND_START..MID_BAND_END) {
                if (index >= size) break
                gains[index] += gain
            }
        }

        val trebleLevel = prefsIntOrNull(prefs, DolbyConstants.PREF_TREBLE_LEVEL) ?: 0
        if (trebleLevel > 0) {
            val gain = (trebleLevel * TREBLE_GAIN_MULTIPLIER).toInt()
            for (index in TREBLE_BAND_START until size) {
                gains[index] += gain
            }
        }

        return gains
    }

    // ---------------------------------------------------------------------------------------------
    // Tuning Lab
    // ---------------------------------------------------------------------------------------------

    fun getLabParams(profile: Int = this.profile): Map<Int, Int> {
        val result = mutableMapOf<Int, Int>()
        val ids = (DolbyConstants.LAB_DAP_PARAM_IDS + storedLabIds(profile)).distinct()
        for (paramId in ids) {
            readLabParam(paramId, profile)?.let { result[paramId] = it }
        }
        if (result.isEmpty()) {
            // The curated list answered nothing on this HAL revision; sweep the known window.
            for (paramId in DolbyConstants.LAB_SWEEP_RANGE) {
                if (paramId in DolbyConstants.LAB_DAP_PARAM_IDS) continue
                if (paramId in DolbyConstants.LAB_SWEEP_EXCLUDE) continue
                readLabParam(paramId, profile)?.let {
                    result[paramId] = it
                    synchronized(labLock) { labDiscoveredIds.add(paramId) }
                }
            }
            if (result.isNotEmpty()) {
                dlog(TAG, "Lab sweep found params: ${result.keys.sorted()}")
            }
        }
        return result
    }

    fun setLabParam(profile: Int, paramId: Int, value: Int) {
        if (!isLabWritable(paramId, profile)) {
            throw IllegalArgumentException("Unknown lab param $paramId")
        }
        if (value !in DolbyConstants.LAB_PARAM_MIN..DolbyConstants.LAB_PARAM_MAX) {
            throw IllegalArgumentException("Lab param value out of range")
        }
        checkEffect()
        dolbyEffect.setRawDapParameter(paramId, value, profile)
        profilePrefs(profile)
            .edit()
            .putInt(DolbyConstants.labParamPref(paramId), value)
            .apply()
    }

    fun resetLabParams(profile: Int = this.profile) {
        val prefs = profilePrefs(profile)
        val editor = prefs.edit()
        allLabIds(profile).forEach { editor.remove(DolbyConstants.labParamPref(it)) }
        editor.apply()
        synchronized(labLock) {
            labSupportCache.clear()
            labDiscoveredIds.clear()
        }
    }

    private fun restoreLabParams(profile: Int) {
        val prefs = profilePrefs(profile)
        for (paramId in allLabIds(profile)) {
            if (!prefs.contains(DolbyConstants.labParamPref(paramId))) continue
            val value = prefs.getInt(DolbyConstants.labParamPref(paramId), 0)
            runCatching {
                    checkEffect()
                    dolbyEffect.setRawDapParameter(paramId, value, profile)
                }
                .onFailure { dlog(TAG, "Lab param $paramId restore failed: ${it.message}") }
        }
    }

    private fun isLabSupported(paramId: Int, profile: Int): Boolean {
        synchronized(labLock) { labSupportCache[paramId]?.let { return it } }
        val supported =
            runCatching {
                    checkEffect()
                    dolbyEffect.getRawDapParameter(paramId, profile)
                }
                .isSuccess
        synchronized(labLock) { labSupportCache[paramId] = supported }
        if (!supported) dlog(TAG, "Lab param $paramId unsupported on this HAL")
        return supported
    }

    private fun readLabParam(paramId: Int, profile: Int): Int? {
        if (!isLabSupported(paramId, profile)) return null
        return runCatching {
                checkEffect()
                dolbyEffect.getRawDapParameter(paramId, profile)
            }
            .onFailure {
                dlog(TAG, "Error reading lab param $paramId: ${it.message}")
                synchronized(labLock) { labSupportCache[paramId] = false }
            }
            .getOrNull()
    }

    private fun isLabWritable(paramId: Int, profile: Int): Boolean {
        if (paramId in DolbyConstants.LAB_DAP_PARAM_IDS) return true
        if (paramId in storedLabIds(profile)) return true
        synchronized(labLock) { return paramId in labDiscoveredIds }
    }

    private fun allLabIds(profile: Int = this.profile): List<Int> {
        val discovered = synchronized(labLock) { labDiscoveredIds.toList() }
        return (DolbyConstants.LAB_DAP_PARAM_IDS + discovered + storedLabIds(profile))
            .distinct()
            .sorted()
    }

    /** Lab ids that already have a persisted value, so they survive a reboot even after a sweep. */
    private fun storedLabIds(profile: Int): List<Int> =
        profilePrefs(profile).all.keys.mapNotNull { key ->
            if (!key.startsWith(DolbyConstants.LAB_PREF_PREFIX)) {
                null
            } else {
                key.removePrefix(DolbyConstants.LAB_PREF_PREFIX).toIntOrNull()
            }
        }

    // ---------------------------------------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------------------------------------

    private fun profilePrefs(profile: Int): SharedPreferences =
        context.getSharedPreferences("profile_$profile", Context.MODE_PRIVATE)

    private fun prefsInt(profile: Int, key: String, defaultValue: Int): Int =
        prefsIntOrNull(profilePrefs(profile), key) ?: defaultValue

    private fun prefsIntOrNull(prefs: SharedPreferences, key: String): Int? =
        prefs.getString(key, null)?.toIntOrNull()

    private fun parseGains(value: String): IntArray =
        value.split(",").mapNotNull { it.trim().toIntOrNull() }.toIntArray()

    companion object {
        private const val TAG = "DolbyController"
        private const val EFFECT_PRIORITY = 100

        private const val GAIN_MIN = -150
        private const val GAIN_MAX = 150

        private const val BASS_GAIN_MULTIPLIER = 1.4f
        private const val MID_GAIN_MULTIPLIER = 1.3f
        private const val TREBLE_GAIN_MULTIPLIER = 1.5f

        private const val MID_BAND_START = 5
        private const val MID_BAND_END = 13
        private const val TREBLE_BAND_START = 14

        private val BASS_CURVES =
            listOf(
                floatArrayOf(
                    1.00f,
                    1.00f,
                    0.95f,
                    0.90f,
                    0.80f,
                    0.70f,
                    0.55f,
                    0.40f,
                    0.25f,
                    0.15f,
                    0.00f,
                    0.00f,
                    0.00f,
                    0.00f,
                    0.00f,
                    0.00f,
                    0.00f,
                    0.00f,
                    0.00f,
                    0.00f,
                ),
                floatArrayOf(
                    1.20f,
                    1.15f,
                    1.05f,
                    0.90f,
                    0.70f,
                    0.55f,
                    0.40f,
                    0.25f,
                    0.10f,
                    0.05f,
                    0.00f,
                    0.00f,
                    0.00f,
                    0.00f,
                    0.00f,
                    0.00f,
                    0.00f,
                    0.00f,
                    0.00f,
                    0.00f,
                ),
                floatArrayOf(
                    0.90f,
                    0.95f,
                    1.00f,
                    1.00f,
                    0.90f,
                    0.75f,
                    0.60f,
                    0.45f,
                    0.30f,
                    0.20f,
                    0.10f,
                    0.05f,
                    0.00f,
                    0.00f,
                    0.00f,
                    0.00f,
                    0.00f,
                    0.00f,
                    0.00f,
                    0.00f,
                ),
            )

        @Volatile private var instance: DolbyController? = null

        fun getInstance(context: Context) =
            instance
                ?: synchronized(this) {
                    instance ?: DolbyController(context).also { instance = it }
                }
    }
}
