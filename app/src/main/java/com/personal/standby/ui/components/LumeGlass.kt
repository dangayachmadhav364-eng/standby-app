package com.personal.standby.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.standby.ui.theme.LumeColors
import com.personal.standby.ui.theme.LumeRadius
import com.personal.standby.ui.theme.LumeSpace
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlin.math.abs

private val SmokedGlassBase = Color(0xA6121218)

/**
 * Pure-Compose Liquid-Glass-inspired surface with zero native shader dependencies.
 * Falls back to true OLED `#000000` with a crisp hairline border when [reducedTransparency] is true.
 */
@Composable
fun LumeGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(LumeRadius.Card),
    accentColor: Color = LumeColors.TextPrimary,
    reducedTransparency: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    if (reducedTransparency) {
        Box(
            modifier = modifier
                .clip(shape)
                .background(LumeColors.Background)
                .border(1.dp, LumeColors.CardBorder, shape),
            contentAlignment = Alignment.Center,
            content = content
        )
    } else {
        val rimBrush = remember(accentColor) {
            Brush.linearGradient(
                0.0f to Color.White.copy(alpha = 0.24f),
                0.28f to Color.White.copy(alpha = 0.10f),
                0.62f to accentColor.copy(alpha = 0.14f),
                1.0f to Color.White.copy(alpha = 0.05f)
            )
        }
        val sheenBrush = remember {
            Brush.verticalGradient(
                0.0f to Color.White.copy(alpha = 0.11f),
                0.22f to Color.White.copy(alpha = 0.04f),
                0.55f to Color.Transparent
            )
        }
        val causticBrush = remember(accentColor) {
            Brush.linearGradient(
                0.0f to Color.Transparent,
                0.65f to Color.Transparent,
                1.0f to accentColor.copy(alpha = 0.08f)
            )
        }
        val topRimHighlight = remember {
            Brush.horizontalGradient(
                0.0f to Color.Transparent,
                0.22f to Color.White.copy(alpha = 0.20f),
                0.50f to Color.White.copy(alpha = 0.28f),
                0.78f to Color.White.copy(alpha = 0.16f),
                1.0f to Color.Transparent
            )
        }

        Box(
            modifier = modifier
                .clip(shape)
                .background(SmokedGlassBase)
                .drawWithContent {
                    drawRect(brush = sheenBrush)
                    drawRect(brush = causticBrush)
                    drawContent()
                    val strokePx = 1.dp.toPx()
                    drawLine(
                        brush = topRimHighlight,
                        start = Offset(x = size.width * 0.10f, y = strokePx),
                        end = Offset(x = size.width * 0.90f, y = strokePx),
                        strokeWidth = strokePx
                    )
                }
                .border(width = 1.dp, brush = rimBrush, shape = shape),
            contentAlignment = Alignment.Center,
            content = content
        )
    }
}

/**
 * Smooth vertical snapping wheel picker for alarm hours/minutes and timer durations.
 * Uses pure Compose `LazyColumn` + `rememberSnapFlingBehavior`, tabular numerals,
 * off-center alpha/scale attenuation, and haptic tick feedback on detent changes.
 */
@Composable
fun LumeWheelPicker(
    values: List<String>,
    selectedIndex: Int,
    onSelectedIndexChanged: (Int) -> Unit,
    accentColor: Color,
    modifier: Modifier = Modifier,
    visibleCount: Int = 3,
    itemHeight: Dp = 44.dp,
    label: String? = null
) {
    val locale = LocalLocale.current.platformLocale
    val effectiveVisibleCount = if (visibleCount % 2 == 0) visibleCount + 1 else visibleCount.coerceAtLeast(3)
    val halfVisible = effectiveVisibleCount / 2
    val wheelHeight = itemHeight * effectiveVisibleCount

    if (values.isEmpty()) {
        Column(
            modifier = modifier,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!label.isNullOrBlank()) {
                Text(
                    text = label.uppercase(locale),
                    color = LumeColors.TextMuted,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                )
                Spacer(modifier = Modifier.height(LumeSpace.Xs))
            }
            Box(modifier = Modifier.height(wheelHeight))
        }
        return
    }

    val safeSelectedIndex = selectedIndex.coerceIn(0, values.lastIndex)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = safeSelectedIndex)
    val snapBehavior = rememberSnapFlingBehavior(lazyListState = listState)
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val currentOnSelectedChanged by rememberUpdatedState(onSelectedIndexChanged)
    val currentSelectedIndex by rememberUpdatedState(safeSelectedIndex)
    var lastEmittedIndex by remember { mutableIntStateOf(safeSelectedIndex) }

    val centeredIndex by remember(values.size, safeSelectedIndex) {
        derivedStateOf {
            findCenteredIndex(listState.layoutInfo) ?: safeSelectedIndex
        }
    }

    // Haptic tick as each detent rolls through the center lens
    LaunchedEffect(listState, values.size) {
        var lastHapticIndex = safeSelectedIndex
        snapshotFlow { findCenteredIndex(listState.layoutInfo) }
            .distinctUntilChanged()
            .collect { centered ->
                if (centered != null && centered in values.indices) {
                    if (listState.isScrollInProgress && centered != lastHapticIndex) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    lastHapticIndex = centered
                }
            }
    }

    // Report settled selection cleanly once scroll/fling completes
    LaunchedEffect(listState, values.size) {
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .filter { !it }
            .collect {
                val settled = findCenteredIndex(listState.layoutInfo)
                if (settled != null && settled in values.indices && settled != currentSelectedIndex) {
                    lastEmittedIndex = settled
                    currentOnSelectedChanged(settled)
                }
            }
    }

    // Sync external selectedIndex changes without feedback loops
    LaunchedEffect(safeSelectedIndex, values.size) {
        if (safeSelectedIndex != lastEmittedIndex) {
            lastEmittedIndex = safeSelectedIndex
            val currentCentered = findCenteredIndex(listState.layoutInfo)
            if (currentCentered != safeSelectedIndex && !listState.isScrollInProgress) {
                listState.animateScrollToItem(safeSelectedIndex)
            }
        }
    }

    val fadeMask = remember {
        Brush.verticalGradient(
            0.0f to Color.White.copy(alpha = 0.25f),
            0.30f to Color.White,
            0.70f to Color.White,
            1.0f to Color.White.copy(alpha = 0.25f)
        )
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label.uppercase(locale),
                color = LumeColors.TextMuted,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(LumeSpace.Xs))
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(wheelHeight),
            contentAlignment = Alignment.Center
        ) {
            // Centered highlight lens pill sitting behind the scrolling numerals
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(itemHeight)
                    .clip(RoundedCornerShape(LumeRadius.Control))
                    .background(LumeColors.SelectedSurface)
                    .border(
                        width = 1.dp,
                        color = accentColor.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(LumeRadius.Control)
                    )
            )

            LazyColumn(
                state = listState,
                flingBehavior = snapBehavior,
                contentPadding = PaddingValues(vertical = itemHeight * halfVisible),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(wheelHeight)
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    .drawWithContent {
                        drawContent()
                        drawRect(brush = fadeMask, blendMode = BlendMode.DstIn)
                    }
            ) {
                itemsIndexed(
                    items = values,
                    key = { idx, value -> "$idx:$value" }
                ) { index, value ->
                    val isSelected = index == centeredIndex
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(itemHeight)
                            .clip(RoundedCornerShape(LumeRadius.Control))
                            .clickable {
                                if (index != centeredIndex) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    scope.launch { listState.animateScrollToItem(index) }
                                }
                            }
                            .graphicsLayer {
                                val info = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
                                if (info != null) {
                                    val viewportCenter =
                                        (listState.layoutInfo.viewportStartOffset + listState.layoutInfo.viewportEndOffset) / 2f
                                    val itemCenter = info.offset + info.size / 2f
                                    val maxDist = (halfVisible.coerceAtLeast(1) * info.size).toFloat().coerceAtLeast(1f)
                                    val normDist = (abs(itemCenter - viewportCenter) / maxDist).coerceIn(0f, 1f)
                                    alpha = 1f - normDist * 0.58f
                                    val scale = 1f - normDist * 0.14f
                                    scaleX = scale
                                    scaleY = scale
                                } else {
                                    alpha = 0.42f
                                    scaleX = 0.86f
                                    scaleY = 0.86f
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = value,
                            color = if (isSelected) LumeColors.TextPrimary else LumeColors.TextSecondary,
                            fontSize = 30.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                    }
                }
            }
        }
    }
}

private fun findCenteredIndex(layoutInfo: LazyListLayoutInfo): Int? {
    val visible = layoutInfo.visibleItemsInfo
    if (visible.isEmpty()) return null
    val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
    return visible.minByOrNull { info ->
        abs((info.offset + info.size / 2) - viewportCenter)
    }?.index
}
