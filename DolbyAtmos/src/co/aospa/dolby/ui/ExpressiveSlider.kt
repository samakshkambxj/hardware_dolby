/*
 * Copyright (C) 2026 samakshkambxj
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.dolby.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.min

/**
 * A Material 3 slider whose active track is a travelling wave.
 *
 * Material 3 Expressive renders the slider as a shape that reacts while it is dragged. The stock
 * [Slider] track is still a plain rounded bar, so this wrapper keeps every behaviour of the
 * component (steps, semantics, haptics, thumb) and only replaces the track drawing. The hoisted
 * [value] is mirrored into the slider state so a preset reload or a reset still moves the thumb.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    colors: SliderColors = SliderDefaults.colors(),
) {
    val state = rememberSliderState(value = value, steps = steps, trackRange = valueRange)

    LaunchedEffect(value) {
        if (state.value != value) {
            state.value = value
        }
    }

    Slider(
        state = state,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        onValueChangeFinished = onValueChangeFinished,
        colors = colors,
        track = { sliderState ->
            WavySliderTrack(
                sliderState = sliderState,
                colors = colors,
                enabled = enabled,
            )
        },
    )
}

@Composable
private fun WavySliderTrack(
    sliderState: SliderState,
    colors: SliderColors,
    enabled: Boolean,
) {
    val inactiveColor =
        if (enabled) colors.inactiveTrackColor else colors.disabledInactiveTrackColor
    val activeColor = if (enabled) colors.activeTrackColor else colors.disabledActiveTrackColor
    val range = sliderState.trackRange
    val fraction =
        if (range.endInclusive > range.start) {
            ((sliderState.value - range.start) / (range.endInclusive - range.start))
                .coerceIn(0f, 1f)
        } else {
            0f
        }

    Canvas(Modifier.fillMaxWidth().height(24.dp)) {
        val centerY = size.height / 2f
        val strokeWidth = 6.dp.toPx()
        val halfWavelength = 12.dp.toPx()
        val amplitude = 2.5.dp.toPx()

        drawLine(
            color = inactiveColor,
            start = Offset(0f, centerY),
            end = Offset(size.width, centerY),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )

        val activeWidth = size.width * fraction
        if (activeWidth <= 0f) return@Canvas

        val wave = Path()
        wave.moveTo(0f, centerY)
        var x = 0f
        var upwards = true
        while (x < activeWidth) {
            val next = min(x + halfWavelength, activeWidth)
            val controlY = centerY + if (upwards) -amplitude else amplitude
            wave.quadraticBezierTo((x + next) / 2f, controlY, next, centerY)
            x = next
            upwards = !upwards
        }

        drawPath(
            path = wave,
            color = activeColor,
            style =
                Stroke(
                    width = strokeWidth,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
        )
    }
}
