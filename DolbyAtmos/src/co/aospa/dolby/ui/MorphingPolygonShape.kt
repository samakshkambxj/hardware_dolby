/*
 * Copyright (C) 2026 samakshkambxj
 *
 * SPDX-License-Identifier: Apache-2.0
 */

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package co.aospa.dolby.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon

private data class ExpressiveMorph(
    val start: RoundedPolygon,
    val end: RoundedPolygon,
)

private val EXPRESSIVE_MORPHS =
    listOf(
        ExpressiveMorph(MaterialShapes.Circle, MaterialShapes.Cookie9Sided),
        ExpressiveMorph(MaterialShapes.Circle, MaterialShapes.Clover4Leaf),
        ExpressiveMorph(MaterialShapes.Square, MaterialShapes.Cookie6Sided),
        ExpressiveMorph(MaterialShapes.Circle, MaterialShapes.SoftBurst),
        ExpressiveMorph(MaterialShapes.Diamond, MaterialShapes.Gem),
        ExpressiveMorph(MaterialShapes.Triangle, MaterialShapes.Sunny),
        ExpressiveMorph(MaterialShapes.Square, MaterialShapes.PuffyDiamond),
        ExpressiveMorph(MaterialShapes.Circle, MaterialShapes.Flower),
        ExpressiveMorph(MaterialShapes.Circle, MaterialShapes.Cookie7Sided),
        ExpressiveMorph(MaterialShapes.Circle, MaterialShapes.SoftBoom),
        ExpressiveMorph(MaterialShapes.Oval, MaterialShapes.Bun),
        ExpressiveMorph(MaterialShapes.Circle, MaterialShapes.Ghostish),
        ExpressiveMorph(MaterialShapes.Square, MaterialShapes.Cookie4Sided),
    )

/** Provided per destination so off-screen pages can advance their shapes without animating them. */
val LocalDolbyPageVisibility = staticCompositionLocalOf { true }

private val visibilityShapeIndices = mutableMapOf<Int, Int>()

private fun normalizeShapeVariant(variant: Int): Int =
    ((variant % EXPRESSIVE_MORPHS.size) + EXPRESSIVE_MORPHS.size) % EXPRESSIVE_MORPHS.size

private fun advanceShapeVariant(variant: Int) {
    val current = visibilityShapeIndices[variant] ?: normalizeShapeVariant(variant)
    visibilityShapeIndices[variant] = (current + 1) % EXPRESSIVE_MORPHS.size
}

/** A Material 3 Expressive [Morph] rendered at a specific animation [progress]. */
class MorphingPolygonShape(
    private val morph: Morph,
    private val progress: Float,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val path = morph.toPath(progress.coerceIn(0f, 1f))
        path.transform(Matrix().apply { scale(x = size.width, y = size.height) })
        path.translate(size.center - path.getBounds().center)
        return Outline.Generic(path)
    }
}

/** Remembers a one-shot entrance morph between two real M3E polygons. */
@Composable
fun rememberMorphingShape(
    sides: Int = 9,
    durationMillis: Int = 6000,
    variant: Int? = null,
): Shape {
    val requested =
        variant
            ?: when (sides) {
                4 -> 12
                6 -> 2
                7 -> 8
                9 -> 0
                12 -> 0
                else -> sides
            }
    val definition = EXPRESSIVE_MORPHS[normalizeShapeVariant(requested)]
    val morph = remember(definition) { Morph(definition.start, definition.end) }

    if (rememberReducedMotion()) {
        return MorphingPolygonShape(morph = morph, progress = 0.65f)
    }

    val progress = remember(definition) { Animatable(0f) }
    LaunchedEffect(definition, durationMillis) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis, easing = FastOutSlowInEasing),
        )
    }
    return MorphingPolygonShape(morph = morph, progress = progress.value)
}

/**
 * Keeps one shape while its owner is visible. The next shape is selected only after the owner is
 * toggled off, removed, or its page becomes hidden, so there is no continuous on-screen cycling.
 */
@Composable
fun rememberCyclingMorphingShape(
    variant: Int,
    durationMillis: Int = 2200,
    visible: Boolean = LocalDolbyPageVisibility.current,
): Shape {
    var wasVisible by remember(variant) { mutableStateOf(visible) }

    LaunchedEffect(variant, visible) {
        if (wasVisible && !visible) advanceShapeVariant(variant)
        wasVisible = visible
    }
    DisposableEffect(variant) {
        onDispose {
            if (wasVisible) advanceShapeVariant(variant)
        }
    }

    val selectedVariant = visibilityShapeIndices[variant] ?: normalizeShapeVariant(variant)
    return rememberMorphingShape(
        durationMillis = durationMillis,
        variant = selectedVariant,
    )
}
