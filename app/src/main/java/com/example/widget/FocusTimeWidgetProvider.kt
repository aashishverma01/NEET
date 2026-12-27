package com.example.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle
import android.util.Log
import android.widget.RemoteViews
import com.example.R
import com.example.device.formatMinutesShort
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Locale

private const val TAG = "FocusTimeWidget"

/**
 * Compact Z-black Focus Time home-screen widget:
 * - Displays today's cumulative Focus Time (and active timer countdown when running)
 * - Outline glows Green when daily goal fulfilled, Yellow when mid progress, Red when 0m studied
 * - Resets automatically at 03:00 AM and opens the Study Clock directly on tap
 */
class FocusTimeWidgetProvider : AppWidgetProvider() {

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetRefreshCoordinator.ensureThreeAmDailyResetScheduled(context)
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        if (appWidgetIds.isEmpty()) return
        val appCtx = context.applicationContext
        WidgetRefreshCoordinator.ensureThreeAmDailyResetScheduled(appCtx)
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val inputs = WidgetSnapshotStore(appCtx).loadWidgetInputs()
                updateWidgetsWithInputs(appCtx, appWidgetManager, appWidgetIds, inputs)
            } catch (err: Exception) {
                Log.w(TAG, "Failed updating small focus time widget", err)
            } finally {
                pendingResult.finish()
            }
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

    companion object {
        fun updateWidgetsWithInputs(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray,
            inputs: WidgetResolvedInputs
        ) {
            val data = WidgetDataEngine.buildFocusTimeWidgetData(
                sessions = inputs.sessions,
                dailyTargetMinutes = inputs.dailyTargetMinutes,
                profileStreakFloor = inputs.profileStreakDays,
                isTimerRunning = inputs.isTimerRunning,
                isTimerPaused = inputs.isTimerPaused,
                activeSubjectLabel = inputs.activeSubjectLabel,
                activeRemainingSeconds = inputs.activeRemainingSeconds
            )
            val glowColor = WidgetBitmapRenderer.glowColorFor(data.goalState)

            val studyClockPendingIntent = WidgetRefreshCoordinator.createDestinationPendingIntent(
                context = context,
                destination = WidgetRefreshCoordinator.DEST_STUDY_CLOCK,
                requestCode = 4301
            )

            for (appWidgetId in appWidgetIds) {
                val options = runCatching { appWidgetManager.getAppWidgetOptions(appWidgetId) }.getOrNull()
                val minWidthDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 140)
                    ?.coerceIn(100, 320)?.toFloat() ?: 150f
                val minHeightDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 76)
                    ?.coerceIn(56, 200)?.toFloat() ?: 84f

                val glowBitmap = WidgetBitmapRenderer.renderZBlackGlowFrame(
                    context = context,
                    glowColor = glowColor,
                    targetWidthDp = minWidthDp,
                    targetHeightDp = minHeightDp
                )

                val views = RemoteViews(context.packageName, R.layout.widget_focus_time)
                views.setImageViewBitmap(R.id.widget_focus_glow_bg, glowBitmap)

                val statusLabel = when {
                    data.isTimerRunning && data.isTimerPaused -> "PAUSED"
                    data.isTimerRunning -> "LIVE • ${data.activeSubjectLabel.uppercase(Locale.US).take(6)}"
                    else -> "FOCUS"
                }
                views.setTextViewText(R.id.widget_focus_label, statusLabel)
                views.setTextColor(
                    R.id.widget_focus_label,
                    if (data.isTimerRunning) 0xFF26C6F4.toInt() else glowColor
                )

                val mainTimeText = if (data.isTimerRunning) {
                    val m = data.activeRemainingSeconds / 60
                    val s = data.activeRemainingSeconds % 60
                    String.format(Locale.US, "%02d:%02d", m, s)
                } else {
                    formatMinutesShort(data.todayFocusMinutes)
                }
                views.setTextViewText(R.id.widget_focus_value, mainTimeText)
                views.setTextColor(R.id.widget_focus_value, 0xFFF5F7FA.toInt())

                val subText = if (data.isTimerRunning) {
                    "${formatMinutesShort(data.todayFocusMinutes)} today"
                } else {
                    "Goal ${formatMinutesShort(data.dailyTargetMinutes)} • ${data.streakDays}d"
                }
                views.setTextViewText(R.id.widget_focus_subtext, subText)

                views.setOnClickPendingIntent(R.id.widget_focus_root, studyClockPendingIntent)
                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}
