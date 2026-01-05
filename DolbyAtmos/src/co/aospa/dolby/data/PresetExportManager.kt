/*
 * Copyright (C) 2026 samakshkambxj
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.dolby.data

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import co.aospa.dolby.R
import co.aospa.dolby.geq.data.BandGain
import co.aospa.dolby.geq.data.BandMode
import co.aospa.dolby.geq.data.Preset
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class PresetExportManager(private val context: Context) {
    suspend fun exportPresetToJson(preset: Preset): String =
        withContext(Dispatchers.IO) {
            JSONObject()
                .apply {
                    put("version", PRESET_FILE_VERSION)
                    put("name", preset.name)
                    put("bandMode", preset.bandMode.value)
                    put("timestamp", System.currentTimeMillis())
                    put("createdBy", "Dolby Atmos")
                    put(
                        "bandGains",
                        JSONArray().apply {
                            preset.bandGains.forEach { bandGain ->
                                put(
                                    JSONObject().apply {
                                        put("frequency", bandGain.frequency)
                                        put("gain", bandGain.gain)
                                    }
                                )
                            }
                        },
                    )
                }
                .toString(2)
        }

    suspend fun importPresetFromJson(jsonString: String): Preset =
        withContext(Dispatchers.IO) {
            val json = JSONObject(jsonString)
            val version = json.optInt("version", 1)
            require(version in 1..PRESET_FILE_VERSION) { "Preset version not supported" }
            val name = json.getString("name").trim()
            require(name.isNotEmpty() && name.length <= 50) { "Invalid preset name" }
            val gainsArray = json.getJSONArray("bandGains")
            require(gainsArray.length() in SUPPORTED_BAND_COUNTS) {
                "Preset must contain 10, 15 or 20 bands"
            }
            val importedGains =
                List(gainsArray.length()) { index ->
                    val gain = gainsArray.getJSONObject(index)
                    val frequency = gain.getInt("frequency")
                    val value = gain.getInt("gain")
                    require(frequency > 0) { "Invalid band frequency" }
                    require(value in BandMode.GAIN_MIN..BandMode.GAIN_MAX) {
                        "Gain is outside the supported range"
                    }
                    BandGain(band = frequency, gain = value)
                }
            val declaredMode = json.optString("bandMode").ifBlank { null }
            val bandMode =
                declaredMode?.let(BandMode::fromString)
                    ?: BandMode.fromValue(gainsArray.length())
            Preset(
                name = name,
                bandGains = importedGains.toTwentyBandGains(),
                isUserDefined = true,
                bandMode = bandMode,
            )
        }

    suspend fun exportPresetToFile(preset: Preset, uri: Uri): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val json = exportPresetToJson(preset)
                val output =
                    context.contentResolver.openOutputStream(uri)
                        ?: throw IOException("Cannot open destination")
                output.bufferedWriter(Charsets.UTF_8).use { it.write(json) }
            }
        }

    suspend fun importPresetFromFile(uri: Uri): Result<Preset> =
        withContext(Dispatchers.IO) {
            runCatching {
                val json =
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        input.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    } ?: throw IOException("Cannot open preset file")
                importPresetFromJson(json)
            }
        }

    suspend fun exportMultiplePresets(presets: List<Preset>, uri: Uri): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val json =
                    JSONObject().apply {
                        put("version", PRESET_FILE_VERSION)
                        put("count", presets.size)
                        put("timestamp", System.currentTimeMillis())
                        put(
                            "presets",
                            JSONArray().apply {
                                presets.forEach { preset ->
                                    put(JSONObject(exportPresetToJson(preset)))
                                }
                            },
                        )
                    }
                val output =
                    context.contentResolver.openOutputStream(uri)
                        ?: throw IOException("Cannot open destination")
                output.bufferedWriter(Charsets.UTF_8).use { it.write(json.toString(2)) }
            }
        }

    suspend fun importMultiplePresets(uri: Uri): Result<List<Preset>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val json =
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        input.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    } ?: throw IOException("Cannot open preset file")
                val presetsArray = JSONObject(json).getJSONArray("presets")
                List(presetsArray.length()) { index ->
                    importPresetFromJson(presetsArray.getJSONObject(index).toString())
                }
            }
        }

    suspend fun createShareIntent(preset: Preset): Result<Intent> =
        withContext(Dispatchers.IO) {
            runCatching {
                val json = exportPresetToJson(preset)
                val safeName =
                    preset.name.replace(Regex("[^A-Za-z0-9._-]+"), "_").take(40).ifBlank {
                        "dolby_preset"
                    }
                val cacheDir = File(context.cacheDir, "shared_presets").apply { mkdirs() }
                val file = File(cacheDir, "$safeName$FILE_EXTENSION")
                FileOutputStream(file).bufferedWriter(Charsets.UTF_8).use { it.write(json) }
                val uri =
                    FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        file,
                    )
                val send =
                    Intent(Intent.ACTION_SEND).apply {
                        type = MIME_TYPE
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, "Dolby preset: ${preset.name}")
                        putExtra(Intent.EXTRA_TEXT, json)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                Intent.createChooser(send, context.getString(R.string.preset_share))
            }
        }

    suspend fun copyPresetToClipboard(preset: Preset): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val clipboard =
                    context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(
                    ClipData.newPlainText(
                        "Dolby preset: ${preset.name}",
                        exportPresetToJson(preset),
                    )
                )
            }
        }

    suspend fun importPresetFromClipboard(): Result<Preset> =
        withContext(Dispatchers.IO) {
            runCatching {
                val clipboard =
                    context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val clip = clipboard.primaryClip
                if (clip == null || clip.itemCount == 0) {
                    throw IOException("No preset in clipboard")
                }
                importPresetFromJson(clip.getItemAt(0).text.toString())
            }
        }

    private fun List<BandGain>.toTwentyBandGains(): List<BandGain> {
        if (size == BandMode.TWENTY_BAND.bandCount) return this
        val sorted = sortedBy { it.frequency }
        return BandMode.TWENTY_BAND.frequencies.map { target ->
            sorted.firstOrNull { it.frequency == target }?.let {
                return@map BandGain(band = target, gain = it.gain)
            }
            val lower = sorted.lastOrNull { it.frequency < target }
            val upper = sorted.firstOrNull { it.frequency > target }
            val gain =
                when {
                    lower == null -> upper?.gain ?: 0
                    upper == null -> lower.gain
                    else -> {
                        val ratio =
                            (target - lower.frequency).toFloat() /
                                (upper.frequency - lower.frequency)
                        (lower.gain + ratio * (upper.gain - lower.gain)).toInt()
                    }
                }
            BandGain(band = target, gain = gain)
        }
    }

    private companion object {
        const val PRESET_FILE_VERSION = 1
        const val FILE_EXTENSION = ".ldp"
        const val MIME_TYPE = "application/json"
        val SUPPORTED_BAND_COUNTS = setOf(10, 15, 20)
    }
}
