package com.personal.standby.dream

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints

/**
 * Pure-Compose landscape wrapper for Android DreamService.
 * When Android gives the Screen Saver a portrait window (e.g. Auto-Rotate is OFF),
 * swaps width/height constraints and rotates the layer 90 degrees clockwise around center
 * so both drawing and Compose touch/swipe hit-testing map pixel-for-pixel to landscape.
 */
@Composable
fun LandscapeDreamWrapper(
    forceLandscape: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val shouldRotate = forceLandscape && maxHeight > maxWidth
        if (!shouldRotate) {
            content()
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layout { measurable, constraints ->
                        val swapped = Constraints(
                            minWidth = constraints.minHeight,
                            maxWidth = constraints.maxHeight,
                            minHeight = constraints.minWidth,
                            maxHeight = constraints.maxWidth
                        )
                        val placeable = measurable.measure(swapped)
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            val x = (constraints.maxWidth - placeable.width) / 2
                            val y = (constraints.maxHeight - placeable.height) / 2
                            placeable.placeWithLayer(x, y) {
                                rotationZ = 90f
                            }
                        }
                    }
            ) {
                content()
            }
        }
    }
}
