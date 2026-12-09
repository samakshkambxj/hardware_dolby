/*
 * Copyright (C) 2026 samakshkambxj
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.dolby.ui

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/** Observes Android's animation settings so decorative motion can stop immediately. */
@Composable
internal fun rememberReducedMotion(): Boolean {
    val contentResolver = LocalContext.current.contentResolver
    var reducedMotion by
        remember(contentResolver) { mutableStateOf(isReducedMotionEnabled(contentResolver)) }

    DisposableEffect(contentResolver) {
        val observer =
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    reducedMotion = isReducedMotionEnabled(contentResolver)
                }
            }
        MOTION_SETTINGS.forEach { setting ->
            contentResolver.registerContentObserver(
                Settings.Global.getUriFor(setting),
                false,
                observer,
            )
        }
        reducedMotion = isReducedMotionEnabled(contentResolver)
        onDispose { contentResolver.unregisterContentObserver(observer) }
    }

    return reducedMotion
}

private fun isReducedMotionEnabled(contentResolver: android.content.ContentResolver): Boolean =
    MOTION_SETTINGS.any { setting ->
        Settings.Global.getFloat(contentResolver, setting, 1f) <= 0f
    }

private val MOTION_SETTINGS =
    listOf(
        Settings.Global.ANIMATOR_DURATION_SCALE,
        Settings.Global.TRANSITION_ANIMATION_SCALE,
    )
