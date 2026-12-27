package com.personal.standby.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Shared motion tokens and zero-recomposition interaction modifiers for Lume.
 *
 * Follows Jetpack Compose phase-deferral rules:
 * - Animated transforms (scale, alpha, translation) run in Layout/Draw via `placeWithLayer`
 *   or `Modifier.graphicsLayer { ... }` so scrolling, pressing, and clock ticking skip Composition.
 * - All custom modifiers use `Modifier.Node` + persistent `Animatable` (no `Modifier.composed`).
 */
@Stable
object LumeMotion {

    /** Crisp expo-out detent easing inspired by watch crowns (remotion-markup timing curve). */
    val CrownEase = CubicBezierEasing(0.16f, 1.0f, 0.30f, 1.0f)

    /** Tactile spring for button / chip / swatch press-and-release feedback. */
    fun pressSpring(): SpringSpec<Float> = spring(
        dampingRatio = 0.62f,
        stiffness = 620f
    )

    /** Smooth critically-damped spring for segmented tab indicator slides. */
    fun tabSpring(): SpringSpec<Float> = spring(
        dampingRatio = 0.86f,
        stiffness = 460f
    )

    /** Calm, zero-bounce spring for bedside sheet / overlay entrances. */
    fun sheetSpring(): SpringSpec<Float> = spring(
        dampingRatio = 0.90f,
        stiffness = 420f
    )

    /** Plush spring for media album artwork play/pause breathing transition. */
    fun artworkSpring(): SpringSpec<Float> = spring(
        dampingRatio = 0.72f,
        stiffness = 280f
    )

    /** Snappy spring for icon/label micro-swaps (Play ↔ Pause, active swatch ring). */
    fun microSpring(): SpringSpec<Float> = spring(
        dampingRatio = 0.68f,
        stiffness = 520f
    )

    /** Standard fade durations for overlays and crossfades. */
    fun sheetFadeIn(): TweenSpec<Float> = tween(durationMillis = 200, easing = CrownEase)
    fun sheetFadeOut(): TweenSpec<Float> = tween(durationMillis = 150, easing = CrownEase)

    /** Power curve draw-reveal tween when opening Charging Telemetry. */
    fun curveRevealSpec(): TweenSpec<Float> = tween(durationMillis = 520, easing = CrownEase)

    /**
     * Pure JVM pager focus factor (`1f` at center, tapering down to `0f` at >= 1 page away).
     * Drives subtle OLED-safe scale/alpha depth while swiping between bedside pages and clock faces.
     */
    fun pagerFocusFactor(pageOffset: Float): Float {
        if (!pageOffset.isFinite()) return 1f
        return (1f - abs(pageOffset).coerceIn(0f, 1f))
    }

    /**
     * Pure JVM scale multiplier derived from [pagerFocusFactor].
     * Subtle range (`minScale..1f`) keeps text razor-sharp and prevents over-zooming.
     */
    fun pagerScale(pageOffset: Float, minScale: Float = 0.93f): Float {
        val focus = pagerFocusFactor(pageOffset)
        return minScale + (1f - minScale) * focus
    }

    /**
     * Pure JVM alpha multiplier derived from [pagerFocusFactor].
     */
    fun pagerAlpha(pageOffset: Float, minAlpha: Float = 0.35f): Float {
        val focus = pagerFocusFactor(pageOffset)
        return minAlpha + (1f - minAlpha) * focus
    }

    /**
     * Pure JVM normalized active width fraction for bottom page indicator dot [index]
     * given continuous pager position (`currentPage + currentPageOffsetFraction`).
     */
    fun dotActiveFraction(index: Int, continuousPosition: Float): Float {
        if (!continuousPosition.isFinite()) return 0f
        return (1f - abs(continuousPosition - index).coerceIn(0f, 1f))
    }

    /**
     * Pure JVM clamp helper ensuring press scale stays subtle and safe.
     */
    fun clampPressScale(pressedScale: Float): Float {
        if (!pressedScale.isFinite()) return 1f
        return pressedScale.coerceIn(0.80f, 1.0f)
    }
}

/**
 * Adds zero-recomposition tactile spring press feedback (`scaleX`/`scaleY` inside `placeWithLayer`)
 * driven by an existing [InteractionSource] without interfering with `clickable`, ripples, or semantics.
 */
fun Modifier.lumePressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.94f,
    enabled: Boolean = true
): Modifier = this then LumePressScaleElement(
    interactionSource = interactionSource,
    pressedScale = LumeMotion.clampPressScale(pressedScale),
    enabled = enabled
)

private data class LumePressScaleElement(
    val interactionSource: InteractionSource,
    val pressedScale: Float,
    val enabled: Boolean
) : ModifierNodeElement<LumePressScaleNode>() {

    override fun create(): LumePressScaleNode =
        LumePressScaleNode(interactionSource, pressedScale, enabled)

    override fun update(node: LumePressScaleNode) {
        val sourceChanged = node.interactionSource !== interactionSource
        node.interactionSource = interactionSource
        node.pressedScale = pressedScale
        node.enabled = enabled
        if (sourceChanged || !enabled) {
            node.restartCollection()
        }
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "lumePressScale"
        properties["pressedScale"] = pressedScale
        properties["enabled"] = enabled
    }
}

private class LumePressScaleNode(
    var interactionSource: InteractionSource,
    var pressedScale: Float,
    var enabled: Boolean
) : Modifier.Node(), LayoutModifierNode {

    private val scaleAnim = Animatable(1f)
    private var collectorJob: Job? = null

    override fun onAttach() {
        restartCollection()
    }

    override fun onDetach() {
        collectorJob?.cancel()
        collectorJob = null
    }

    fun restartCollection() {
        collectorJob?.cancel()
        if (!isAttached) return
        if (!enabled) {
            collectorJob = coroutineScope.launch {
                scaleAnim.snapTo(1f)
            }
            return
        }
        collectorJob = coroutineScope.launch {
            interactionSource.interactions.collectLatest { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> {
                        scaleAnim.animateTo(pressedScale, LumeMotion.pressSpring())
                    }
                    is PressInteraction.Release,
                    is PressInteraction.Cancel -> {
                        scaleAnim.animateTo(1f, LumeMotion.pressSpring())
                    }
                }
            }
        }
    }

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints
    ): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(0, 0) {
                val s = scaleAnim.value
                scaleX = s
                scaleY = s
            }
        }
    }
}
