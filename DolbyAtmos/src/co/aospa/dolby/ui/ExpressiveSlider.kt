/*
 * Copyright (C) 2026 samakshkambxj
 *
 * SPDX-License-Identifier: Apache-2.0
 */

@file:OptIn(ExperimentalMaterial3Api::class)

package co.aospa.dolby.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp

/** Dolby's expressive slider: a slim thumb, separated track, stops, and a bipolar zero marker. */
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
    val interactionSource = remember { MutableInteractionSource() }

    Slider(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        onValueChangeFinished = onValueChangeFinished,
        colors = colors,
        interactionSource = interactionSource,
        steps = steps,
        thumb = {
            SliderDefaults.Thumb(
                interactionSource = interactionSource,
                colors = colors,
                enabled = enabled,
                thumbSize = DpSize(width = 6.dp, height = 36.dp),
            )
        },
        track = { sliderState ->
            ExpressiveSliderTrack(
                sliderState = sliderState,
                enabled = enabled,
                colors = colors,
                steps = steps,
                valueRange = valueRange,
            )
        },
        valueRange = valueRange,
    )
}

@Composable
private fun ExpressiveSliderTrack(
    sliderState: SliderState,
    enabled: Boolean,
    colors: SliderColors,
    steps: Int,
    valueRange: ClosedFloatingPointRange<Float>,
) {
    val hasZero = valueRange.start < 0f && valueRange.endInclusive > 0f
    val zeroColor =
        MaterialTheme.colorScheme.outline.copy(alpha = if (enabled) 0.72f else 0.38f)

    Box(
        modifier = Modifier.fillMaxWidth().height(36.dp),
        contentAlignment = Alignment.Center,
    ) {
        SliderDefaults.Track(
            sliderState = sliderState,
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
            colors = colors,
            thumbTrackGapSize = 6.dp,
            trackInsideCornerSize = 4.dp,
            drawTick = { offset, color ->
                // Dense 0.1 dB controls need a clean track rather than hundreds of merged ticks.
                if (steps in 1..24) {
                    with(SliderDefaults) {
                        drawStopIndicator(offset = offset, size = TickSize, color = color)
                    }
                }
            },
        )

        if (hasZero) {
            Canvas(Modifier.fillMaxSize()) {
                val zeroFraction =
                    (-valueRange.start) / (valueRange.endInclusive - valueRange.start)
                val x = size.width * zeroFraction.coerceIn(0f, 1f)
                drawLine(
                    color = zeroColor,
                    start = Offset(x, 7.dp.toPx()),
                    end = Offset(x, size.height - 7.dp.toPx()),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}
