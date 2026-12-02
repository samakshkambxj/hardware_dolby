/*
 * Copyright (C) 2026 samakshkambxj
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.dolby.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize

/** Shared, visible overshoot for discrete selection changes throughout Dolby. */
internal val DolbyBouncySpring: SpringSpec<Float> =
    spring(dampingRatio = 0.58f, stiffness = 420f)

internal val DolbyBouncyDp: SpringSpec<Dp> =
    spring(dampingRatio = 0.58f, stiffness = 420f)

internal val DolbyBouncyIntSize: SpringSpec<IntSize> =
    spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow)

/** Adds a small spring pop without changing the control's layout size or accessibility actions. */
@Composable
internal fun Modifier.dolbyBouncySelection(
    selected: Boolean,
    selectedScale: Float = 1.06f,
    unselectedScale: Float = 0.96f,
): Modifier {
    val scale by
        animateFloatAsState(
            targetValue = if (selected) selectedScale else unselectedScale,
            animationSpec = DolbyBouncySpring,
            label = "dolby_selection_scale",
        )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
