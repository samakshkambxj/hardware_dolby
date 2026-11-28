/*
 * Copyright (C) 2023-24 Paranoid Android
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.dolby

import android.util.Log

class DolbyConstants {

    enum class DsParam(val id: Int, val length: Int = 1) {
        HEADPHONE_VIRTUALIZER(101),
        SPEAKER_VIRTUALIZER(102),
        VOLUME_LEVELER_ENABLE(103),
        IEQ_PRESET(104),
        DIALOGUE_ENHANCER_ENABLE(105),
        IEQ_AMOUNT(107),
        DIALOGUE_ENHANCER_AMOUNT(108),
        DIALOGUE_ENHANCER_DUCKING(109),
        GEQ_BAND_GAINS(110, 20),
        BASS_ENHANCER_ENABLE(111),
        VIRTUAL_BASS_ENABLE(112),
        STEREO_WIDENING_AMOUNT(113),
        REVERB_SUPPRESSION_ENABLE(114),
        REVERB_SUPPRESSION_AMOUNT(115),
        VOLUME_LEVELER_AMOUNT(116);

        override fun toString(): String {
            return "${name}(${id})"
        }
    }

    companion object {
        const val TAG = "DolbyAtmos"
        const val PREF_ENABLE = "dolby_enable"
        const val PREF_PROFILE = "dolby_profile"
        const val PREF_PRESET = "dolby_preset"
        const val PREF_IEQ = "dolby_ieq"
        const val PREF_HP_VIRTUALIZER = "dolby_virtualizer"
        const val PREF_SPK_VIRTUALIZER = "dolby_spk_virtualizer"
        const val PREF_STEREO = "dolby_stereo"
        const val PREF_DIALOGUE = "dolby_dialogue"
        const val PREF_BASS = "dolby_bass"
        const val PREF_VOLUME = "dolby_volume"
        const val PREF_RESET = "dolby_reset"

        // Advanced controls. Numeric values are stored as strings to match the existing keys.
        const val PREF_IEQ_AMOUNT = "dolby_ieq_amount"
        const val PREF_DIALOGUE_DUCKING = "dolby_dialogue_ducking"
        const val PREF_VOLUME_AMOUNT = "dolby_volume_amount"
        const val PREF_VIRTUAL_BASS = "dolby_virtual_bass"
        const val PREF_REVERB = "dolby_reverb"
        const val PREF_REVERB_AMOUNT = "dolby_reverb_amount"
        const val PREF_BASS_LEVEL = "dolby_bass_level"
        const val PREF_BASS_CURVE = "dolby_bass_curve"
        const val PREF_MID_LEVEL = "dolby_mid_level"
        const val PREF_TREBLE_LEVEL = "dolby_treble_level"

        val PROFILE_SPECIFIC_PREFS =
            setOf(
                PREF_PRESET,
                PREF_IEQ,
                PREF_HP_VIRTUALIZER,
                PREF_SPK_VIRTUALIZER,
                PREF_STEREO,
                PREF_DIALOGUE,
                PREF_BASS,
                PREF_VOLUME,
                PREF_IEQ_AMOUNT,
                PREF_DIALOGUE_DUCKING,
                PREF_VOLUME_AMOUNT,
                PREF_VIRTUAL_BASS,
                PREF_REVERB,
                PREF_REVERB_AMOUNT,
                PREF_BASS_LEVEL,
                PREF_BASS_CURVE,
                PREF_MID_LEVEL,
                PREF_TREBLE_LEVEL,
            )

        /**
         * Raw DAP ids exposed by the Tuning Lab. The blob only answers to 101..116; the probe in
         * [co.aospa.dolby.DolbyController] hides anything this HAL rejects.
         */
        val LAB_DAP_PARAM_IDS = listOf(106, 107, 109, 112, 114, 115, 117, 118)
        const val LAB_PARAM_MIN = 0
        const val LAB_PARAM_MAX = 16
        const val LAB_PREF_PREFIX = "dolby_lab_"
        fun labParamPref(paramId: Int) = "$LAB_PREF_PREFIX$paramId"

        /** Fallback sweep when none of [LAB_DAP_PARAM_IDS] answers. */
        val LAB_SWEEP_RANGE = 100..130
        val LAB_SWEEP_EXCLUDE: Set<Int> by lazy {
            DsParam.values().map { it.id }.toSet() + 100
        }

        fun dlog(tag: String, msg: String) {
            if (Log.isLoggable(TAG, Log.DEBUG) || Log.isLoggable(tag, Log.DEBUG)) {
                Log.d("$TAG-$tag", msg)
            }
        }
    }
}
