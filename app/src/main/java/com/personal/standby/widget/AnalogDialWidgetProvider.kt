package com.personal.standby.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.os.Bundle
import android.widget.RemoteViews
import com.personal.standby.R
import com.personal.standby.diagnostics.SessionTrigger
import com.personal.standby.overlay.LumeLaunchRouter
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * True-OLED (#000000) horological analog clock dial widget with 5 interactive dial styles
 * (Classic, Minimal, Chronograph, Railway, Roman) rendered into an RGB_565 in-memory bitmap.
 * Passes bitmaps directly in memory, avoids DataStore blocking, and uses full updateAppWidget calls on every image swap.
 */
class AnalogDialWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_CYCLE_DIAL) {
            val current = readDialStyle(context)
            val next = current.next()
            writeDialStyle(context, next)
            refreshAll(context)
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val prefs = readWidgetPrefs(context)
        val accentInt = (LiveClockWidgetProvider.readEffectiveAccentArgb(context, prefs.accentColorArgb) or 0xFF000000L).toInt()
        val bgRes = LiveClockWidgetProvider.resolveBgDrawableRes(LiveClockWidgetProvider.readBgName(context))
        val showLabels = LiveClockWidgetProvider.readShowLabels(context)
        val style = readDialStyle(context)
        val cal = Calendar.getInstance(TimeZone.getDefault())

        val launchPending = try {
            LumeLaunchRouter.buildLaunchPendingIntent(
                context = context,
                requestCode = REQUEST_CODE_LAUNCH,
                overlayEnabled = prefs.overlayLaunchEnabled,
                fromChargingPrompt = false,
                trigger = SessionTrigger.WIDGET
            )
        } catch (_: Exception) {
            null
        }

        val cyclePending = buildCyclePendingIntent(context)
        val density = context.resources.displayMetrics.density
        val budgetBytes = calculateWidgetMemoryCapBytes(context)

        for (id in appWidgetIds) {
            try {
                val options = try {
                    appWidgetManager.getAppWidgetOptions(id)
                } catch (_: Exception) {
                    null
                }
                val minW = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, DEFAULT_SIZE_DP)
                    ?.takeIf { it > 0 } ?: DEFAULT_SIZE_DP
                val minH = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, DEFAULT_SIZE_DP)
                    ?.takeIf { it > 0 } ?: DEFAULT_SIZE_DP
                val targetDp = min(minW, minH)
                val sidePx = WidgetBudgetMath.clampedTargetPx(
                    minDp = targetDp,
                    density = density,
                    minPx = MIN_BITMAP_PX,
                    maxPx = MAX_BITMAP_PX,
                    budgetBytes = budgetBytes,
                    bytesPerPixel = WidgetBudgetMath.RGB_565_BYTES_PER_PIXEL
                )
                val bitmap = renderDialBitmap(
                    context = context,
                    sizePx = sidePx,
                    style = style,
                    accentColor = accentInt,
                    hour = cal.get(Calendar.HOUR),
                    minute = cal.get(Calendar.MINUTE),
                    second = cal.get(Calendar.SECOND)
                )

                val views = RemoteViews(context.packageName, R.layout.widget_analog_dial)
                views.setInt(R.id.widget_analog_root, "setBackgroundResource", bgRes)
                if (bitmap != null) {
                    views.setImageViewBitmap(R.id.widget_analog_image, bitmap)
                }
                views.setViewVisibility(
                    R.id.widget_analog_time_hint,
                    if (showLabels) android.view.View.VISIBLE else android.view.View.GONE
                )
                views.setViewVisibility(
                    R.id.widget_analog_cycle_btn,
                    if (showLabels) android.view.View.VISIBLE else android.view.View.GONE
                )
                views.setTextViewText(R.id.widget_analog_style_label, style.label)
                views.setTextColor(R.id.widget_analog_style_label, accentInt)

                if (launchPending != null) {
                    views.setOnClickPendingIntent(R.id.widget_analog_root, launchPending)
                    views.setOnClickPendingIntent(R.id.widget_analog_image, launchPending)
                }
                views.setOnClickPendingIntent(R.id.widget_analog_cycle_btn, cyclePending)

                appWidgetManager.updateAppWidget(id, views)
            } catch (_: Exception) {}
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        onUpdate(context, appWidgetManager, intArrayOf(appWidgetId))
    }

    private fun buildCyclePendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, AnalogDialWidgetProvider::class.java).apply {
            action = ACTION_CYCLE_DIAL
            setPackage(context.packageName)
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_CYCLE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun renderDialBitmap(
        context: Context,
        sizePx: Int,
        style: AnalogDialStyle,
        accentColor: Int,
        hour: Int,
        minute: Int,
        second: Int
    ): Bitmap? {
        val bitmap = createSafeOledBitmap(context, sizePx, sizePx) ?: return null
        val canvas = Canvas(bitmap)
        val cx = bitmap.width * 0.5f
        val cy = bitmap.height * 0.5f
        val r = min(bitmap.width, bitmap.height) * 0.455f

        val primaryColor = 0xFFF5F5F7.toInt()
        val secondaryColor = 0xFFA6A6B4.toInt()
        val mutedColor = 0xFF3A3A46.toInt()
        val trackColor = 0xFF1E1E28.toInt()

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.FILL
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }

        // Subtle outer horological bezel ring
        strokePaint.color = trackColor
        strokePaint.strokeWidth = maxOf(1.5f, r * 0.02f)
        canvas.drawCircle(cx, cy, r, strokePaint)

        when (style) {
            AnalogDialStyle.CLASSIC -> drawClassicDial(
                canvas, cx, cy, r, accentColor, primaryColor, mutedColor, strokePaint, fillPaint
            )
            AnalogDialStyle.MINIMAL -> drawMinimalDial(
                canvas, cx, cy, r, accentColor, primaryColor, secondaryColor, fillPaint
            )
            AnalogDialStyle.CHRONOGRAPH -> drawChronographDial(
                canvas, cx, cy, r, accentColor, primaryColor, secondaryColor, mutedColor, trackColor, strokePaint, fillPaint, textPaint
            )
            AnalogDialStyle.RAILWAY -> drawRailwayDial(
                canvas, cx, cy, r, primaryColor, secondaryColor, strokePaint, textPaint
            )
            AnalogDialStyle.ROMAN -> drawRomanDial(
                canvas, cx, cy, r, accentColor, primaryColor, secondaryColor, mutedColor, strokePaint, textPaint
            )
        }

        val secAngle = second * 6.0
        val minAngle = (minute + second / 60.0) * 6.0
        val hrAngle = ((hour % 12) + minute / 60.0) * 30.0

        // Hour hand
        when (style) {
            AnalogDialStyle.MINIMAL -> {
                strokePaint.color = primaryColor
                strokePaint.strokeWidth = maxOf(2.5f, r * 0.042f)
                drawLineAtAngle(canvas, cx, cy, hrAngle, 0f, r * 0.50f, strokePaint)
            }
            AnalogDialStyle.RAILWAY -> {
                drawTaperedHand(canvas, cx, cy, hrAngle, r * 0.52f, r * 0.055f, r * 0.024f, r * 0.12f, primaryColor, fillPaint)
            }
            else -> {
                drawTaperedHand(canvas, cx, cy, hrAngle, r * 0.50f, r * 0.052f, r * 0.028f, r * 0.10f, primaryColor, fillPaint)
            }
        }

        // Minute hand
        when (style) {
            AnalogDialStyle.MINIMAL -> {
                strokePaint.color = primaryColor
                strokePaint.strokeWidth = maxOf(2f, r * 0.030f)
                drawLineAtAngle(canvas, cx, cy, minAngle, 0f, r * 0.74f, strokePaint)
            }
            else -> {
                drawTaperedHand(canvas, cx, cy, minAngle, r * 0.74f, r * 0.038f, r * 0.018f, r * 0.12f, primaryColor, fillPaint)
            }
        }

        // Accent second hand (sweep indicator)
        if (style != AnalogDialStyle.MINIMAL) {
            strokePaint.color = accentColor
            strokePaint.strokeWidth = maxOf(1.5f, r * 0.016f)
            drawLineAtAngle(canvas, cx, cy, secAngle, -r * 0.18f, r * 0.80f, strokePaint)

            if (style == AnalogDialStyle.CLASSIC || style == AnalogDialStyle.CHRONOGRAPH) {
                val tipRad = degToRad(secAngle)
                val tipX = cx + (r * 0.60f) * sin(tipRad).toFloat()
                val tipY = cy - (r * 0.60f) * cos(tipRad).toFloat()
                fillPaint.color = accentColor
                canvas.drawCircle(tipX, tipY, maxOf(2f, r * 0.032f), fillPaint)
            }
        }

        // Center pinion cap
        fillPaint.color = accentColor
        canvas.drawCircle(cx, cy, maxOf(3f, r * 0.052f), fillPaint)
        fillPaint.color = Color.BLACK
        canvas.drawCircle(cx, cy, maxOf(1.5f, r * 0.022f), fillPaint)

        return bitmap
    }

    private fun drawClassicDial(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        r: Float,
        accentColor: Int,
        primaryColor: Int,
        mutedColor: Int,
        strokePaint: Paint,
        fillPaint: Paint
    ) {
        for (i in 0 until 60) {
            val angle = i * 6.0
            val isHour = i % 5 == 0
            if (isHour) {
                val isTwelve = i == 0
                strokePaint.color = if (isTwelve) accentColor else primaryColor
                strokePaint.strokeWidth = maxOf(2f, r * if (isTwelve) 0.040f else 0.030f)
                drawLineAtAngle(canvas, cx, cy, angle, r * 0.78f, r * 0.92f, strokePaint)
            } else {
                strokePaint.color = mutedColor
                strokePaint.strokeWidth = maxOf(1f, r * 0.012f)
                drawLineAtAngle(canvas, cx, cy, angle, r * 0.86f, r * 0.92f, strokePaint)
            }
        }
        // Subtle 12 o'clock accent pip
        fillPaint.color = accentColor
        canvas.drawCircle(cx, cy - r * 0.70f, maxOf(2f, r * 0.024f), fillPaint)
    }

    private fun drawMinimalDial(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        r: Float,
        accentColor: Int,
        primaryColor: Int,
        secondaryColor: Int,
        fillPaint: Paint
    ) {
        for (i in 0 until 12) {
            val rad = degToRad(i * 30.0)
            val dist = r * 0.84f
            val x = cx + dist * sin(rad).toFloat()
            val y = cy - dist * cos(rad).toFloat()
            val isCardinal = i % 3 == 0
            fillPaint.color = when {
                i == 0 -> accentColor
                isCardinal -> primaryColor
                else -> secondaryColor
            }
            val dotR = maxOf(1.5f, r * if (isCardinal) 0.028f else 0.014f)
            canvas.drawCircle(x, y, dotR, fillPaint)
        }
    }

    private fun drawChronographDial(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        r: Float,
        accentColor: Int,
        primaryColor: Int,
        secondaryColor: Int,
        mutedColor: Int,
        trackColor: Int,
        strokePaint: Paint,
        fillPaint: Paint,
        textPaint: Paint
    ) {
        // Inner tachymeter boundary
        strokePaint.color = trackColor
        strokePaint.strokeWidth = maxOf(1f, r * 0.015f)
        canvas.drawCircle(cx, cy, r * 0.82f, strokePaint)

        for (i in 0 until 60) {
            val angle = i * 6.0
            val isHour = i % 5 == 0
            strokePaint.color = when {
                i == 0 -> accentColor
                isHour -> primaryColor
                else -> mutedColor
            }
            strokePaint.strokeWidth = maxOf(1f, r * if (isHour) 0.032f else 0.011f)
            val inner = if (isHour) r * 0.83f else r * 0.87f
            drawLineAtAngle(canvas, cx, cy, angle, inner, r * 0.94f, strokePaint)
        }

        // Tri-compax sub-dials at 9, 6, and 3 o'clock
        val subRadius = r * 0.19f
        val subOffset = r * 0.42f
        val subCenters = listOf(
            (cx - subOffset) to cy,
            cx to (cy + subOffset),
            (cx + subOffset) to cy
        )
        for ((idx, center) in subCenters.withIndex()) {
            val (sx, sy) = center
            fillPaint.color = 0xFF0A0A0F.toInt()
            canvas.drawCircle(sx, sy, subRadius, fillPaint)
            strokePaint.color = mutedColor
            strokePaint.strokeWidth = maxOf(1f, r * 0.012f)
            canvas.drawCircle(sx, sy, subRadius, strokePaint)

            for (t in 0 until 12) {
                val isMajor = t % 3 == 0
                strokePaint.color = if (isMajor) secondaryColor else mutedColor
                strokePaint.strokeWidth = maxOf(1f, r * if (isMajor) 0.014f else 0.008f)
                drawLineAtAngle(canvas, sx, sy, t * 30.0, subRadius * 0.72f, subRadius * 0.94f, strokePaint)
            }
            // Sub-dial register pointer
            strokePaint.color = if (idx == 0) accentColor else secondaryColor
            strokePaint.strokeWidth = maxOf(1f, r * 0.016f)
            drawLineAtAngle(canvas, sx, sy, (idx * 90.0) + 35.0, 0f, subRadius * 0.65f, strokePaint)
            fillPaint.color = primaryColor
            canvas.drawCircle(sx, sy, maxOf(1.5f, r * 0.016f), fillPaint)
        }

        // Crisp "12" marker at top
        textPaint.color = primaryColor
        textPaint.textSize = r * 0.14f
        val baseline = cy - r * 0.57f - (textPaint.descent() + textPaint.ascent()) * 0.5f
        canvas.drawText("12", cx, baseline, textPaint)
    }

    private fun drawRailwayDial(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        r: Float,
        primaryColor: Int,
        secondaryColor: Int,
        strokePaint: Paint,
        textPaint: Paint
    ) {
        val outerTrack = r * 0.93f
        val innerTrack = r * 0.85f
        strokePaint.color = secondaryColor
        strokePaint.strokeWidth = maxOf(1.2f, r * 0.016f)
        canvas.drawCircle(cx, cy, outerTrack, strokePaint)
        canvas.drawCircle(cx, cy, innerTrack, strokePaint)

        for (i in 0 until 60) {
            val isHour = i % 5 == 0
            strokePaint.color = if (isHour) primaryColor else secondaryColor
            strokePaint.strokeWidth = maxOf(1f, r * if (isHour) 0.028f else 0.012f)
            drawLineAtAngle(canvas, cx, cy, i * 6.0, innerTrack, outerTrack, strokePaint)
        }

        val numerals = listOf("12" to 0.0, "3" to 90.0, "6" to 180.0, "9" to 270.0)
        textPaint.color = primaryColor
        textPaint.textSize = r * 0.19f
        val numDist = r * 0.65f
        val vOffset = -(textPaint.descent() + textPaint.ascent()) * 0.5f
        for ((label, deg) in numerals) {
            val rad = degToRad(deg)
            val x = cx + numDist * sin(rad).toFloat()
            val y = cy - numDist * cos(rad).toFloat() + vOffset
            canvas.drawText(label, x, y, textPaint)
        }
    }

    private fun drawRomanDial(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        r: Float,
        accentColor: Int,
        primaryColor: Int,
        secondaryColor: Int,
        mutedColor: Int,
        strokePaint: Paint,
        textPaint: Paint
    ) {
        strokePaint.color = mutedColor
        strokePaint.strokeWidth = maxOf(1f, r * 0.014f)
        canvas.drawCircle(cx, cy, r * 0.90f, strokePaint)
        canvas.drawCircle(cx, cy, r * 0.60f, strokePaint)

        val romans = listOf("XII", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI")
        textPaint.typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        textPaint.textSize = r * 0.145f
        val vOffset = -(textPaint.descent() + textPaint.ascent()) * 0.5f
        val numDist = r * 0.75f

        for (i in romans.indices) {
            val rad = degToRad(i * 30.0)
            val x = cx + numDist * sin(rad).toFloat()
            val y = cy - numDist * cos(rad).toFloat() + vOffset
            textPaint.color = when {
                i == 0 -> accentColor
                i % 3 == 0 -> primaryColor
                else -> secondaryColor
            }
            canvas.drawText(romans[i], x, y, textPaint)
        }
    }

    private fun drawLineAtAngle(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        angleDeg: Double,
        startRadius: Float,
        endRadius: Float,
        paint: Paint
    ) {
        val rad = degToRad(angleDeg)
        val sx = sin(rad).toFloat()
        val cyCos = cos(rad).toFloat()
        canvas.drawLine(
            cx + startRadius * sx,
            cy - startRadius * cyCos,
            cx + endRadius * sx,
            cy - endRadius * cyCos,
            paint
        )
    }

    private fun drawTaperedHand(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        angleDeg: Double,
        length: Float,
        baseHalfWidth: Float,
        tipHalfWidth: Float,
        tailLength: Float,
        color: Int,
        fillPaint: Paint
    ) {
        val path = Path().apply {
            moveTo(-baseHalfWidth, tailLength)
            lineTo(-tipHalfWidth, -length)
            lineTo(0f, -(length + tipHalfWidth * 0.8f))
            lineTo(tipHalfWidth, -length)
            lineTo(baseHalfWidth, tailLength)
            close()
        }
        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(angleDeg.toFloat())
        fillPaint.color = color
        canvas.drawPath(path, fillPaint)
        canvas.restore()
    }

    private fun degToRad(deg: Double): Double = deg * PI / 180.0

    private data class WidgetPrefs(
        val accentColorArgb: Long,
        val overlayLaunchEnabled: Boolean
    )

    private fun readWidgetPrefs(context: Context): WidgetPrefs {
        return try {
            val sp = context.applicationContext
                .getSharedPreferences(LiveClockWidgetProvider.WIDGET_PREFS_NAME, Context.MODE_PRIVATE)
            WidgetPrefs(
                accentColorArgb = sp.getLong(
                    LiveClockWidgetProvider.KEY_ACCENT_COLOR_ARGB,
                    LiveClockWidgetProvider.DEFAULT_ACCENT_COLOR_ARGB
                ),
                overlayLaunchEnabled = sp.getBoolean(
                    LiveClockWidgetProvider.KEY_OVERLAY_LAUNCH_ENABLED,
                    false
                )
            )
        } catch (_: Exception) {
            WidgetPrefs(
                accentColorArgb = LiveClockWidgetProvider.DEFAULT_ACCENT_COLOR_ARGB,
                overlayLaunchEnabled = false
            )
        }
    }

    private fun readDialStyle(context: Context): AnalogDialStyle {
        return try {
            val sp = context.applicationContext
                .getSharedPreferences(LiveClockWidgetProvider.WIDGET_PREFS_NAME, Context.MODE_PRIVATE)
            AnalogDialStyle.fromStorage(sp.getString(KEY_ANALOG_DIAL_STYLE, null))
        } catch (_: Exception) {
            AnalogDialStyle.CLASSIC
        }
    }

    private fun writeDialStyle(context: Context, style: AnalogDialStyle) {
        try {
            context.applicationContext
                .getSharedPreferences(LiveClockWidgetProvider.WIDGET_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_ANALOG_DIAL_STYLE, style.name)
                .apply()
        } catch (_: Exception) {}
    }

    companion object {
        const val ACTION_CYCLE_DIAL: String = "com.personal.standby.widget.ACTION_CYCLE_DIAL"
        const val KEY_ANALOG_DIAL_STYLE: String = "analog_dial_style"
        private const val REQUEST_CODE_LAUNCH: Int = 40
        private const val REQUEST_CODE_CYCLE: Int = 41
        private const val DEFAULT_SIZE_DP: Int = 180
        private const val MIN_BITMAP_PX: Int = 160
        private const val MAX_BITMAP_PX: Int = 720

        fun readStyle(context: Context): AnalogDialStyle {
            return try {
                val sp = context.applicationContext
                    .getSharedPreferences(LiveClockWidgetProvider.WIDGET_PREFS_NAME, Context.MODE_PRIVATE)
                AnalogDialStyle.fromStorage(sp.getString(KEY_ANALOG_DIAL_STYLE, null))
            } catch (_: Exception) {
                AnalogDialStyle.CLASSIC
            }
        }

        fun setStyle(context: Context, style: AnalogDialStyle) {
            try {
                context.applicationContext
                    .getSharedPreferences(LiveClockWidgetProvider.WIDGET_PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_ANALOG_DIAL_STYLE, style.name)
                    .apply()
            } catch (_: Exception) {}
            refreshAll(context)
        }

        fun refreshAll(context: Context) {
            try {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(
                    ComponentName(context, AnalogDialWidgetProvider::class.java)
                )
                if (ids.isNotEmpty()) {
                    AnalogDialWidgetProvider().onUpdate(context, manager, ids)
                }
            } catch (_: Exception) {}
        }
    }
}
