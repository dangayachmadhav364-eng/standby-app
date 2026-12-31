package com.personal.standby.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Build
import android.view.WindowManager
import com.personal.standby.media.SleepSoundType
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Pure JVM RemoteViews bitmap budget calculator matching Android system_server's
 * 6 * width * height byte ceiling per appWidgetId (zero Android imports).
 */
object WidgetBudgetMath {
    const val MIN_WIDGET_DP: Int = 120
    const val MAX_WIDGET_DP: Int = 280
    const val RGB_565_BYTES_PER_PIXEL: Long = 2L
    const val BYTES_PER_SCREEN_PIXEL_CAP: Long = 6L

    fun capBytesForPixels(widthPx: Int, heightPx: Int): Long {
        val w = widthPx.coerceAtLeast(1).toLong()
        val h = heightPx.coerceAtLeast(1).toLong()
        return BYTES_PER_SCREEN_PIXEL_CAP * w * h
    }

    fun estimateBitmapBytes(
        widthPx: Int,
        heightPx: Int,
        bytesPerPixel: Long = RGB_565_BYTES_PER_PIXEL
    ): Long {
        val w = widthPx.coerceAtLeast(1).toLong()
        val h = heightPx.coerceAtLeast(1).toLong()
        val bpp = bytesPerPixel.coerceAtLeast(1L)
        return w * h * bpp
    }

    fun clampedTargetPx(
        minDp: Int,
        density: Float,
        minPx: Int = 120,
        maxPx: Int = 840,
        budgetBytes: Long,
        bytesPerPixel: Long = RGB_565_BYTES_PER_PIXEL
    ): Int {
        val safeMinPx = minPx.coerceAtLeast(1)
        val safeMaxPx = maxPx.coerceAtLeast(safeMinPx)
        val safeDensity = if (density.isFinite() && density > 0f) density else 1f
        val safeDp = minDp.coerceIn(MIN_WIDGET_DP, MAX_WIDGET_DP)
        var target = (safeDp * safeDensity).toInt().coerceIn(safeMinPx, safeMaxPx)

        val safeBpp = bytesPerPixel.coerceAtLeast(1L)
        if (budgetBytes > 0L) {
            val maxSquareSide = sqrt((budgetBytes / safeBpp).toDouble()).toInt()
            if (maxSquareSide in 1 until target) {
                target = maxSquareSide
            } else if (maxSquareSide <= 0) {
                target = 1
            }
        }
        return target.coerceAtLeast(1)
    }

    fun clampDimensionsToBudget(
        widthPx: Int,
        heightPx: Int,
        budgetBytes: Long,
        bytesPerPixel: Long = RGB_565_BYTES_PER_PIXEL
    ): Pair<Int, Int> {
        var w = widthPx.coerceAtLeast(1)
        var h = heightPx.coerceAtLeast(1)
        val safeBpp = bytesPerPixel.coerceAtLeast(1L)
        if (budgetBytes <= 0L) return 1 to 1

        val currentBytes = w.toLong() * h.toLong() * safeBpp
        if (currentBytes > budgetBytes) {
            val scale = sqrt(budgetBytes.toDouble() / currentBytes.toDouble())
            w = (w * scale).toInt().coerceAtLeast(1)
            h = (h * scale).toInt().coerceAtLeast(1)
            while (w.toLong() * h.toLong() * safeBpp > budgetBytes && (w > 1 || h > 1)) {
                if (w >= h && w > 1) {
                    w--
                } else if (h > 1) {
                    h--
                }
            }
        }
        return w to h
    }

    fun clampedTargetSizePx(
        minWidthDp: Int,
        minHeightDp: Int,
        density: Float,
        budgetBytes: Long,
        bytesPerPixel: Long = RGB_565_BYTES_PER_PIXEL,
        distinctImageCount: Int = 1
    ): Pair<Int, Int> {
        val perImageBudget = (budgetBytes / distinctImageCount.coerceAtLeast(1))
            .coerceAtLeast(bytesPerPixel.coerceAtLeast(1L))
        val targetW = clampedTargetPx(
            minDp = minWidthDp,
            density = density,
            budgetBytes = perImageBudget,
            bytesPerPixel = bytesPerPixel
        )
        val targetH = clampedTargetPx(
            minDp = minHeightDp,
            density = density,
            budgetBytes = perImageBudget,
            bytesPerPixel = bytesPerPixel
        )
        return clampDimensionsToBudget(targetW, targetH, perImageBudget, bytesPerPixel)
    }
}

/**
 * Pure JVM horological style catalog for [AnalogDialWidgetProvider].
 */
enum class AnalogDialStyle(val label: String) {
    CLASSIC("Classic"),
    MINIMAL("Minimal"),
    CHRONOGRAPH("Chrono"),
    RAILWAY("Railway"),
    ROMAN("Roman");

    fun next(): AnalogDialStyle {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }

    companion object {
        fun fromStorage(raw: String?): AnalogDialStyle {
            if (raw.isNullOrBlank()) return CLASSIC
            val normalized = raw.trim().uppercase(Locale.US)
            return entries.firstOrNull { it.name == normalized } ?: CLASSIC
        }
    }
}

/**
 * Pure JVM thermal tier for [BatteryGaugeWidgetProvider].
 */
enum class BatteryThermalTier(val label: String) {
    NORMAL("Normal"),
    WARM("Warm"),
    HOT("Hot")
}

/**
 * Pure JVM policy for [BatteryGaugeWidgetProvider] ring color, thermal classification, and formatting.
 */
object BatteryGaugePolicy {
    const val WARM_TEMP_C: Float = 40.0f
    const val DANGER_TEMP_C: Float = 45.0f
    const val COLOR_DANGER_RED_ARGB: Long = 0xFFFF5A5FL
    const val COLOR_WARM_AMBER_ARGB: Long = 0xFFFF9F0AL
    const val DEFAULT_ACCENT_ARGB: Long = 0xFFFF5500L

    fun clampPercent(percent: Int): Int = percent.coerceIn(0, 100)

    fun thermalTier(tempC: Float): BatteryThermalTier {
        if (!tempC.isFinite()) return BatteryThermalTier.NORMAL
        return when {
            tempC >= DANGER_TEMP_C -> BatteryThermalTier.HOT
            tempC >= WARM_TEMP_C -> BatteryThermalTier.WARM
            else -> BatteryThermalTier.NORMAL
        }
    }

    fun ringColorArgb(tempC: Float, accentColorArgb: Long): Long {
        val opaqueAccent = accentColorArgb or 0xFF000000L
        return when (thermalTier(tempC)) {
            BatteryThermalTier.HOT -> COLOR_DANGER_RED_ARGB
            BatteryThermalTier.WARM -> COLOR_WARM_AMBER_ARGB
            BatteryThermalTier.NORMAL -> opaqueAccent
        }
    }

    fun formatTempC(tempC: Float): String {
        val safe = if (tempC.isFinite() && tempC in -40f..120f) tempC else 25f
        return String.format(Locale.US, "%.1f\u00B0C", safe)
    }

    fun formatWatts(watts: Float): String {
        val safe = if (watts.isFinite()) abs(watts).coerceAtMost(300f) else 0f
        return String.format(Locale.US, "%.1fW", safe)
    }
}

/**
 * Pure JVM sound cycle helper for [QuickDockWidgetProvider].
 */
object QuickDockSoundPolicy {
    private val cycleOrder = listOf(
        SleepSoundType.OFF,
        SleepSoundType.BROWN_NOISE,
        SleepSoundType.PINK_NOISE,
        SleepSoundType.SOFT_RAIN
    )

    fun nextSound(current: SleepSoundType): SleepSoundType {
        val index = cycleOrder.indexOf(current)
        if (index < 0) return SleepSoundType.BROWN_NOISE
        return cycleOrder[(index + 1) % cycleOrder.size]
    }

    fun shortLabel(type: SleepSoundType): String = when (type) {
        SleepSoundType.OFF -> "Sound"
        SleepSoundType.BROWN_NOISE -> "Brown"
        SleepSoundType.PINK_NOISE -> "Pink"
        SleepSoundType.SOFT_RAIN -> "Rain"
    }

    fun isPlaying(type: SleepSoundType): Boolean = type != SleepSoundType.OFF
}

/**
 * Estimates the RemoteViews bitmap memory cap (6 * width * height bytes) from WindowManager
 * currentWindowMetrics on API 30+ with resources.displayMetrics fallback.
 */
fun calculateWidgetMemoryCapBytes(context: Context): Long {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val bounds = try {
            context.getSystemService(WindowManager::class.java)?.currentWindowMetrics?.bounds
        } catch (_: Exception) {
            null
        }
        if (bounds != null && bounds.width() > 0 && bounds.height() > 0) {
            return WidgetBudgetMath.capBytesForPixels(bounds.width(), bounds.height())
        }
    }
    val dm = context.resources.displayMetrics
    return WidgetBudgetMath.capBytesForPixels(dm.widthPixels, dm.heightPixels)
}

/**
 * Allocates an opaque RGB_565 bitmap cleared to true OLED #000000, strictly bounded by
 * [calculateWidgetMemoryCapBytes] divided by [distinctImageCount].
 * Returns null if allocation fails or exceeds budget.
 */
fun createSafeOledBitmap(
    context: Context,
    targetWidthPx: Int,
    targetHeightPx: Int,
    distinctImageCount: Int = 1
): Bitmap? {
    val capBytes = calculateWidgetMemoryCapBytes(context)
    val perImageCap = (capBytes / distinctImageCount.coerceAtLeast(1))
        .coerceAtLeast(WidgetBudgetMath.RGB_565_BYTES_PER_PIXEL)
    val (w, h) = WidgetBudgetMath.clampDimensionsToBudget(
        widthPx = targetWidthPx,
        heightPx = targetHeightPx,
        budgetBytes = perImageCap,
        bytesPerPixel = WidgetBudgetMath.RGB_565_BYTES_PER_PIXEL
    )
    if (WidgetBudgetMath.estimateBitmapBytes(w, h, WidgetBudgetMath.RGB_565_BYTES_PER_PIXEL) > perImageCap) {
        return null
    }
    return try {
        Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565).apply {
            eraseColor(Color.BLACK)
        }
    } catch (_: OutOfMemoryError) {
        null
    } catch (_: Exception) {
        null
    }
}
