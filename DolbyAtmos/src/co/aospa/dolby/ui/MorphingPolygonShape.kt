/*
 * Copyright (C) 2026 samakshkambxj
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.dolby.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * A continuous outline between a circle and a soft polygon.
 *
 * Material 3 Expressive uses slowly morphing shapes for emphasis, but the stock
 * `androidx.graphics.shapes` morph needs a separate dependency. This shape draws the same idea
 * with a radial modulation: at [morph] 0 the radius is constant, and as [morph] approaches 1 the
 * outline grows a gentle [sides]-lobed edge. It is cheap enough to redraw for a small icon.
 */
class MorphingPolygonShape(
    private val sides: Int = 9,
    private val morph: Float = 1f,
    private val amplitude: Float = 0.06f,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val center = Offset(size.width / 2f, size.height / 2f)
        val baseRadius = min(size.width, size.height) / 2f
        val progress = morph.coerceIn(0f, 1f)
        val steps = sides * 24
        val path = Path()

        for (i in 0..steps) {
            val angle = (i.toFloat() / steps) * 2f * PI.toFloat()
            val radius =
                baseRadius * (1f + amplitude * progress * cos(sides.toFloat() * angle))
            val x = center.x + radius * cos(angle)
            val y = center.y + radius * sin(angle)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()

        return Outline.Generic(path)
    }
}

/**
 * Remembers a slow morph between the circle and the lobed outline, used for the hero logo and the
 * selected profile badge.
 */
@Composable
fun rememberMorphingShape(
    sides: Int = 9,
    durationMillis: Int = 6000,
): Shape {
    if (rememberReducedMotion()) {
        return MorphingPolygonShape(sides = sides, morph = 0.65f)
    }

    val transition = rememberInfiniteTransition(label = "morphing_shape")
    val morph by
        transition.animateFloat(
            initialValue = 0.15f,
            targetValue = 1f,
            animationSpec =
                infiniteRepeatable(
                    animation = tween(durationMillis, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
            label = "morphing_shape_progress",
        )
    return MorphingPolygonShape(sides = sides, morph = morph)
}
