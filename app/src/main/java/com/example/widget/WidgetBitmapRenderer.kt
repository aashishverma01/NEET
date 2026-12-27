package com.example.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.example.analytics.SubjectDailyBar
import kotlin.math.ceil
import kotlin.math.max

/**
 * Renders low-memory Z-black (#000000) glowing outline frames and subject-stacked study graphs
 * onto bounded Bitmaps for RemoteViews, strictly respecting Android's 6 * W * H widget memory limit.
 */
object WidgetBitmapRenderer {

    private const val COLOR_Z_BLACK = 0xFF000000.toInt()
    private const val COLOR_GLOW_GREEN = 0xFF00F08A.toInt()
    private const val COLOR_GLOW_YELLOW = 0xFFFFD60A.toInt()
    private const val COLOR_GLOW_RED = 0xFFFF2E4D.toInt()
    private const val COLOR_GLOW_CYAN = 0xFF26C6F4.toInt()

    private const val COLOR_PHYSICS = 0xFF60A5FA.toInt()
    private const val COLOR_CHEMISTRY = 0xFFFBBF24.toInt()
    private const val COLOR_BOTANY = 0xFF34D399.toInt()
    private const val COLOR_ZOOLOGY = 0xFFC084FC.toInt()

    fun glowColorFor(goalState: StudyGoalGlowState): Int = when (goalState) {
        StudyGoalGlowState.GOAL_MET_GREEN -> COLOR_GLOW_GREEN
        StudyGoalGlowState.MID_PROGRESS_YELLOW -> COLOR_GLOW_YELLOW
        StudyGoalGlowState.NOT_STUDIED_RED -> COLOR_GLOW_RED
    }

    fun leaderboardAccentColor(goalState: StudyGoalGlowState): Int = when (goalState) {
        StudyGoalGlowState.GOAL_MET_GREEN -> COLOR_GLOW_GREEN
        StudyGoalGlowState.MID_PROGRESS_YELLOW -> COLOR_GLOW_CYAN
        StudyGoalGlowState.NOT_STUDIED_RED -> COLOR_GLOW_CYAN
    }

    /**
     * Renders a pure Z-black (#000000) rounded card with a vivid multi-pass neon outer outline glow.
     */
    fun renderZBlackGlowFrame(
        context: Context,
        glowColor: Int,
        targetWidthDp: Float = 320f,
        targetHeightDp: Float = 176f
    ): Bitmap {
        val dm = context.resources.displayMetrics
        val maxScreenCapBytes = (dm.widthPixels * dm.heightPixels * 6L).coerceAtLeast(1_500_000L)
        val scale = computeSafeScale(
            widthDp = targetWidthDp,
            heightDp = targetHeightDp,
            density = dm.density.coerceIn(1f, 2.0f),
            maxBytes = (maxScreenCapBytes / 8L).coerceAtMost(700_000L),
            bytesPerPixel = 4
        )
        val w = (targetWidthDp * scale).toInt().coerceIn(200, 640)
        val h = (targetHeightDp * scale).toInt().coerceIn(110, 460)

        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val inset = (7.5f * scale).coerceAtLeast(6f)
        val radius = (18f * scale).coerceAtLeast(12f)
        val rect = RectF(inset, inset, w - inset, h - inset)

        // Pass 1: Wide outer neon halo
        val outerHaloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = glowColor
            alpha = 150
            strokeWidth = (6.5f * scale).coerceAtLeast(4f)
            maskFilter = BlurMaskFilter((7.0f * scale).coerceAtLeast(5f), BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawRoundRect(rect, radius, radius, outerHaloPaint)

        // Pass 2: Tight intense corona
        val innerHaloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = glowColor
            alpha = 225
            strokeWidth = (3.2f * scale).coerceAtLeast(2.2f)
            maskFilter = BlurMaskFilter((2.8f * scale).coerceAtLeast(2f), BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawRoundRect(rect, radius, radius, innerHaloPaint)

        // Pass 3: Absolute Z-black (#000000) interior fill
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = COLOR_Z_BLACK
        }
        canvas.drawRoundRect(rect, radius, radius, fillPaint)

        // Pass 4: Razor-sharp glowing outline
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = glowColor
            alpha = 248
            strokeWidth = (1.7f * scale).coerceAtLeast(1.4f)
        }
        canvas.drawRoundRect(rect, radius, radius, strokePaint)

        return bitmap
    }

    /**
     * Renders a compact, high-contrast 7-day stacked subject study graph over pure Z-black (#000000).
     */
    fun renderStudyGraphBitmap(
        context: Context,
        bars7Days: List<SubjectDailyBar>,
        dailyTargetMinutes: Long,
        goalState: StudyGoalGlowState,
        targetWidthDp: Float = 296f,
        targetHeightDp: Float = 108f
    ): Bitmap {
        val dm = context.resources.displayMetrics
        val maxScreenCapBytes = (dm.widthPixels * dm.heightPixels * 6L).coerceAtLeast(1_500_000L)
        val scale = computeSafeScale(
            widthDp = targetWidthDp,
            heightDp = targetHeightDp,
            density = dm.density.coerceIn(1f, 2.0f),
            maxBytes = (maxScreenCapBytes / 12L).coerceAtMost(350_000L),
            bytesPerPixel = 2
        )
        val w = (targetWidthDp * scale).toInt().coerceIn(220, 620)
        val h = (targetHeightDp * scale).toInt().coerceIn(88, 260)

        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565)
        val canvas = Canvas(bitmap)
        canvas.drawColor(COLOR_Z_BLACK)

        val bars = if (bars7Days.size == 7) bars7Days else List(7) { idx ->
            bars7Days.getOrNull(idx) ?: SubjectDailyBar(
                dateIso = "",
                dayLabel = listOf("M", "T", "W", "T", "F", "S", "S")[idx],
                shortDateLabel = ""
            )
        }

        val targetHours = (dailyTargetMinutes.coerceAtLeast(15L) / 60f)
        val maxBarHours = bars.maxOfOrNull { it.totalHours } ?: 0f
        val maxHoursScale = max(ceil(max(maxBarHours, targetHours) * 2f) / 2f, 2f)

        val glowColor = glowColorFor(goalState)
        val padLeft = 28f * scale
        val padRight = 8f * scale
        val padTop = 8f * scale
        val padBottom = 20f * scale

        val chartLeft = padLeft
        val chartRight = w - padRight
        val chartTop = padTop
        val chartBottom = h - padBottom
        val chartHeight = (chartBottom - chartTop).coerceAtLeast(24f)
        val chartWidth = (chartRight - chartLeft).coerceAtLeast(60f)

        // Subtle baseline & mid grid lines
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1D2430.toInt()
            strokeWidth = max(1f, 0.8f * scale)
        }
        canvas.drawLine(chartLeft, chartBottom, chartRight, chartBottom, gridPaint)
        val midY = chartTop + chartHeight * 0.5f
        canvas.drawLine(chartLeft, midY, chartRight, midY, gridPaint)

        // Dashed daily target goal line tinted by goal state
        val targetFraction = (targetHours / maxHoursScale).coerceIn(0.05f, 1f)
        val targetY = chartBottom - chartHeight * targetFraction
        val targetLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = glowColor
            alpha = 135
            strokeWidth = max(1.1f, 1.0f * scale)
            pathEffect = DashPathEffect(floatArrayOf(5f * scale, 4f * scale), 0f)
        }
        canvas.drawLine(chartLeft, targetY, chartRight, targetY, targetLinePaint)

        // Y-axis labels (max & 0h)
        val axisTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF7D8B9F.toInt()
            textSize = 9.2f * scale
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.RIGHT
        }
        val maxLabel = if (maxHoursScale % 1f == 0f) "${maxHoursScale.toInt()}h" else String.format(java.util.Locale.US, "%.1fh", maxHoursScale)
        canvas.drawText(maxLabel, chartLeft - 4f * scale, chartTop + 7f * scale, axisTextPaint)
        canvas.drawText("0h", chartLeft - 4f * scale, chartBottom, axisTextPaint)

        val slotWidth = chartWidth / bars.size.toFloat()
        val barWidth = (slotWidth * 0.48f).coerceIn(8f * scale, 22f * scale)

        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val dayTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 9.8f * scale
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
        }
        val emptyTroughPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF141923.toInt()
            style = Paint.Style.FILL
        }

        bars.forEachIndexed { index, bar ->
            val cx = chartLeft + slotWidth * (index + 0.5f)
            val left = cx - barWidth / 2f
            val right = cx + barWidth / 2f
            val isToday = index == bars.lastIndex

            // Subtle dark column trough for empty & partial days
            val troughRect = RectF(left, chartTop, right, chartBottom)
            canvas.drawRoundRect(troughRect, 3f * scale, 3f * scale, emptyTroughPaint)

            val totalHours = bar.totalHours
            if (totalHours > 0f) {
                val totalPx = ((totalHours / maxHoursScale) * chartHeight).coerceIn(3f * scale, chartHeight)
                val barTop = chartBottom - totalPx

                // Clip rounded top/bottom bar container so stacked segments fit seamlessly
                val fullRect = RectF(left, barTop, right, chartBottom)
                val clipPath = Path().apply {
                    addRoundRect(fullRect, 3.5f * scale, 3.5f * scale, Path.Direction.CW)
                }
                canvas.save()
                canvas.clipPath(clipPath)

                val segments = listOf(
                    bar.physicsSeconds to COLOR_PHYSICS,
                    bar.chemistrySeconds to COLOR_CHEMISTRY,
                    bar.botanySeconds to COLOR_BOTANY,
                    bar.zoologySeconds to COLOR_ZOOLOGY
                )
                val totalSec = bar.totalSeconds.coerceAtLeast(1L)
                var cursorBottom = chartBottom
                for ((sec, segColor) in segments) {
                    if (sec <= 0L) continue
                    val segHeight = (sec.toFloat() / totalSec.toFloat()) * totalPx
                    val segTop = (cursorBottom - segHeight).coerceAtLeast(barTop)
                    barPaint.color = segColor
                    canvas.drawRect(left, segTop, right, cursorBottom, barPaint)
                    cursorBottom = segTop
                }
                canvas.restore()

                if (isToday) {
                    val todayBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        color = glowColor
                        strokeWidth = max(1f, 1.1f * scale)
                    }
                    canvas.drawRoundRect(fullRect, 3.5f * scale, 3.5f * scale, todayBorderPaint)
                }
            } else if (isToday) {
                // Highlight today's zero-study marker faintly in glow color (Red if 0m)
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = glowColor
                    alpha = 180
                }
                canvas.drawCircle(cx, chartBottom - 3.5f * scale, 2.2f * scale, dotPaint)
            }

            // Crisp weekday initial + dot on Today
            dayTextPaint.color = if (isToday) glowColor else 0xFF8B9AB0.toInt()
            dayTextPaint.typeface = if (isToday) Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) else Typeface.MONOSPACE
            val shortChar = bar.dayLabel.take(2).ifBlank { "D" }
            canvas.drawText(shortChar, cx, h - 5f * scale, dayTextPaint)
        }

        // Tiny inline 4-subject micro-dot legend at top-left inside chart
        val legendDots = listOf(
            "P" to COLOR_PHYSICS,
            "C" to COLOR_CHEMISTRY,
            "B" to COLOR_BOTANY,
            "Z" to COLOR_ZOOLOGY
        )
        var lx = chartLeft + 2f * scale
        val ly = chartTop + 4f * scale
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF8B9AB0.toInt()
            textSize = 7.8f * scale
            typeface = Typeface.MONOSPACE
        }
        legendDots.forEach { (code, c) ->
            dotPaint.color = c
            canvas.drawCircle(lx + 2.5f * scale, ly, 2.2f * scale, dotPaint)
            canvas.drawText(code, lx + 6.5f * scale, ly + 2.7f * scale, lblPaint)
            lx += 19f * scale
        }

        return bitmap
    }

    private fun computeSafeScale(
        widthDp: Float,
        heightDp: Float,
        density: Float,
        maxBytes: Long,
        bytesPerPixel: Int
    ): Float {
        var scale = density
        val estimated = (widthDp * scale * heightDp * scale * bytesPerPixel).toLong()
        if (estimated > maxBytes && estimated > 0L) {
            val ratio = kotlin.math.sqrt(maxBytes.toDouble() / estimated.toDouble()).toFloat()
            scale = (scale * ratio).coerceAtLeast(1.0f)
        }
        return scale
    }
}
