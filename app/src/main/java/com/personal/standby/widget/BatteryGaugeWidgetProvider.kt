package com.personal.standby.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.BatteryManager
import android.os.Bundle
import android.widget.RemoteViews
import com.personal.standby.R
import com.personal.standby.diagnostics.SessionTrigger
import com.personal.standby.overlay.LumeLaunchRouter
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * True-OLED (#000000) radial battery SOC / wattage / temperature gauge widget.
 * Reads sticky Intent.ACTION_BATTERY_CHANGED synchronously (zero permission, zero WakeLock)
 * and renders an RGB_565 bitmap bounded by WindowMetrics RemoteViews memory cap.
 */
class BatteryGaugeWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            refreshAll(context)
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val prefs = readWidgetPrefs(context)
        val snapshot = readBatterySnapshot(context)
        val effectiveAccent = LiveClockWidgetProvider.readEffectiveAccentArgb(context, prefs.accentColorArgb)
        val bgRes = LiveClockWidgetProvider.resolveBgDrawableRes(LiveClockWidgetProvider.readBgName(context))
        val showLabels = LiveClockWidgetProvider.readShowLabels(context)
        val ringColor = BatteryGaugePolicy.ringColorArgb(snapshot.tempC, effectiveAccent).toInt()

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

        val refreshPending = buildRefreshPendingIntent(context)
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

                val bitmap = renderGaugeBitmap(
                    context = context,
                    sizePx = sidePx,
                    snapshot = snapshot,
                    ringColor = ringColor
                )

                val views = RemoteViews(context.packageName, R.layout.widget_battery_gauge)
                views.setInt(R.id.widget_battery_root, "setBackgroundResource", bgRes)
                if (bitmap != null) {
                    views.setImageViewBitmap(R.id.widget_battery_image, bitmap)
                }
                views.setViewVisibility(
                    R.id.widget_battery_status_label,
                    if (showLabels) android.view.View.VISIBLE else android.view.View.GONE
                )
                views.setViewVisibility(
                    R.id.widget_battery_refresh_btn,
                    if (showLabels) android.view.View.VISIBLE else android.view.View.GONE
                )
                views.setTextViewText(
                    R.id.widget_battery_status_label,
                    snapshot.chargingLabel
                )
                views.setTextColor(R.id.widget_battery_status_label, ringColor)

                if (launchPending != null) {
                    views.setOnClickPendingIntent(R.id.widget_battery_root, launchPending)
                }
                views.setOnClickPendingIntent(R.id.widget_battery_image, refreshPending)
                views.setOnClickPendingIntent(R.id.widget_battery_refresh_btn, refreshPending)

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

    private fun buildRefreshPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, BatteryGaugeWidgetProvider::class.java).apply {
            action = ACTION_REFRESH
            setPackage(context.packageName)
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_REFRESH,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun renderGaugeBitmap(
        context: Context,
        sizePx: Int,
        snapshot: BatterySnapshot,
        ringColor: Int
    ): Bitmap? {
        val bitmap = createSafeOledBitmap(context, sizePx, sizePx) ?: return null
        val canvas = Canvas(bitmap)
        val cx = bitmap.width * 0.5f
        val cy = bitmap.height * 0.52f
        val r = min(bitmap.width, bitmap.height) * 0.415f
        val strokeW = maxOf(6f, r * 0.125f)

        val primaryColor = 0xFFF5F5F7.toInt()
        val secondaryColor = 0xFFA6A6B4.toInt()
        val mutedColor = 0xFF8E8E9E.toInt()
        val trackColor = 0xFF1F1F27.toInt()
        val tickColor = 0xFF343440.toInt()

        val arcRect = RectF(cx - r, cy - r, cx + r, cy + r)
        val startAngle = 135f
        val sweepTotal = 270f
        val clampedPct = BatteryGaugePolicy.clampPercent(snapshot.percent)
        val activeSweep = sweepTotal * (clampedPct / 100f)

        val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = strokeW
        }

        // Background track arc
        arcPaint.color = trackColor
        canvas.drawArc(arcRect, startAngle, sweepTotal, false, arcPaint)

        // Subtle outer halo for thermal ring color (RGB_565-friendly low-alpha stroke)
        if (activeSweep > 0.5f) {
            val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeWidth = strokeW * 1.55f
                color = (ringColor and 0x00FFFFFF) or 0x26000000
            }
            canvas.drawArc(arcRect, startAngle, activeSweep, false, haloPaint)

            arcPaint.color = ringColor
            canvas.drawArc(arcRect, startAngle, activeSweep, false, arcPaint)

            // End-cap pip
            val endRad = (startAngle + activeSweep) * PI / 180.0
            val capX = cx + r * cos(endRad).toFloat()
            val capY = cy + r * sin(endRad).toFloat()
            val capPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = primaryColor
            }
            canvas.drawCircle(capX, capY, strokeW * 0.24f, capPaint)
        }

        // 11 subtle scale ticks inside the ring (0%..100%)
        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = maxOf(1.2f, r * 0.018f)
        }
        for (step in 0..10) {
            val deg = startAngle + (sweepTotal * step / 10f)
            val rad = deg * PI / 180.0
            val inner = r - strokeW * 0.92f
            val outer = r - strokeW * 0.68f
            val isActive = step * 10 <= clampedPct
            tickPaint.color = if (isActive) ringColor else tickColor
            canvas.drawLine(
                cx + inner * cos(rad).toFloat(),
                cy + inner * sin(rad).toFloat(),
                cx + outer * cos(rad).toFloat(),
                cy + outer * sin(rad).toFloat(),
                tickPaint
            )
        }

        // Centered SOC percentage
        val pctPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            color = primaryColor
            fontFeatureSettings = "tnum"
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            textSize = r * 0.56f
        }
        val pctText = "$clampedPct%"
        val pctBaseline = cy - (pctPaint.descent() + pctPaint.ascent()) * 0.5f - r * 0.06f
        canvas.drawText(pctText, cx, pctBaseline, pctPaint)

        // Watts readout directly beneath percentage
        val wattsPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            color = if (snapshot.plugged > 0) ringColor else secondaryColor
            fontFeatureSettings = "tnum"
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            textSize = r * 0.21f
        }
        val powerLabel = BatteryGaugePolicy.formatWatts(snapshot.watts)
        canvas.drawText(powerLabel, cx, cy + r * 0.30f, wattsPaint)

        // Temperature readout seated cleanly in the bottom gauge opening
        val tempPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            color = when (BatteryGaugePolicy.thermalTier(snapshot.tempC)) {
                BatteryThermalTier.NORMAL -> mutedColor
                BatteryThermalTier.WARM, BatteryThermalTier.HOT -> ringColor
            }
            fontFeatureSettings = "tnum"
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            textSize = r * 0.19f
        }
        canvas.drawText(BatteryGaugePolicy.formatTempC(snapshot.tempC), cx, cy + r * 0.80f, tempPaint)

        return bitmap
    }

    private data class BatterySnapshot(
        val percent: Int,
        val plugged: Int,
        val chargingLabel: String,
        val watts: Float,
        val tempC: Float
    )

    private fun readBatterySnapshot(context: Context): BatterySnapshot {
        return try {
            val batteryIntent = context.applicationContext.registerReceiver(
                null,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED)
            )
            val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            val percent = if (level >= 0 && scale > 0) {
                BatteryGaugePolicy.clampPercent(level * 100 / scale)
            } else {
                0
            }
            val plugged = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
            val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 250) ?: 250
            val tempC = tempTenths / 10f
            val voltageMv = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
            val voltageV = voltageMv / 1000f

            val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            val rawCurrent = try {
                bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: 0
            } catch (_: Exception) {
                0
            }
            // Match BatteryMonitor.kt: kernels report microamps (or occasionally milliamps)
            val currentMa = if (abs(rawCurrent) > 10_000) rawCurrent / 1000f else rawCurrent.toFloat()
            val watts = (abs(currentMa) / 1000f) * voltageV

            val label = when {
                (plugged and BatteryManager.BATTERY_PLUGGED_WIRELESS) != 0 -> "WIRELESS"
                (plugged and BatteryManager.BATTERY_PLUGGED_AC) != 0 -> "WIRED AC"
                (plugged and BatteryManager.BATTERY_PLUGGED_USB) != 0 -> "WIRED USB"
                (plugged and BatteryManager.BATTERY_PLUGGED_DOCK) != 0 -> "DOCK"
                else -> "BATTERY"
            }

            BatterySnapshot(
                percent = percent,
                plugged = plugged,
                chargingLabel = label,
                watts = watts,
                tempC = tempC
            )
        } catch (_: Exception) {
            BatterySnapshot(
                percent = 0,
                plugged = 0,
                chargingLabel = "BATTERY",
                watts = 0f,
                tempC = 25f
            )
        }
    }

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

    companion object {
        const val ACTION_REFRESH: String = "com.personal.standby.widget.ACTION_BATTERY_REFRESH"
        private const val REQUEST_CODE_LAUNCH: Int = 50
        private const val REQUEST_CODE_REFRESH: Int = 51
        private const val DEFAULT_SIZE_DP: Int = 180
        private const val MIN_BITMAP_PX: Int = 160
        private const val MAX_BITMAP_PX: Int = 720

        fun refreshAll(context: Context) {
            try {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(
                    ComponentName(context, BatteryGaugeWidgetProvider::class.java)
                )
                if (ids.isNotEmpty()) {
                    BatteryGaugeWidgetProvider().onUpdate(context, manager, ids)
                }
            } catch (_: Exception) {}
        }
    }
}
