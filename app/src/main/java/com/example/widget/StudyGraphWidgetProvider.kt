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

private const val TAG = "StudyGraphWidget"

/**
 * Home-screen Study Graph & Streak widget:
 * - Z-black (#000000) surface with dynamic glowing outline:
 *   Green = Daily Goal Fulfilled | Yellow = Mid Progress | Red = Not Studied Today
 * - 7-day stacked subject study graph + live streak
 * - Small top-right Study Clock icon button redirecting directly to Focus Timer
 */
class StudyGraphWidgetProvider : AppWidgetProvider() {

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetRefreshCoordinator.ensureHourlyFeedScheduled(context)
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
                Log.w(TAG, "Failed updating study graph widget", err)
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
            val data = WidgetDataEngine.buildStudyGraphWidgetData(
                sessions = inputs.sessions,
                dailyTargetMinutes = inputs.dailyTargetMinutes,
                profileStreakFloor = inputs.profileStreakDays
            )
            val glowColor = WidgetBitmapRenderer.glowColorFor(data.goalState)

            val clockPendingIntent = WidgetRefreshCoordinator.createDestinationPendingIntent(
                context = context,
                destination = WidgetRefreshCoordinator.DEST_STUDY_CLOCK,
                requestCode = 4101
            )
            val analyticsPendingIntent = WidgetRefreshCoordinator.createDestinationPendingIntent(
                context = context,
                destination = WidgetRefreshCoordinator.DEST_ANALYTICS,
                requestCode = 4102
            )

            for (appWidgetId in appWidgetIds) {
                val options = runCatching { appWidgetManager.getAppWidgetOptions(appWidgetId) }.getOrNull()
                val minWidthDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 260)
                    ?.coerceIn(180, 440)?.toFloat() ?: 300f
                val minHeightDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 130)
                    ?.coerceIn(100, 320)?.toFloat() ?: 160f

                val glowFrameBitmap = WidgetBitmapRenderer.renderZBlackGlowFrame(
                    context = context,
                    glowColor = glowColor,
                    targetWidthDp = minWidthDp,
                    targetHeightDp = minHeightDp
                )
                val graphWidthDp = (minWidthDp - 28f).coerceAtLeast(160f)
                val graphHeightDp = (minHeightDp - 64f).coerceAtLeast(72f)
                val graphBitmap = WidgetBitmapRenderer.renderStudyGraphBitmap(
                    context = context,
                    bars7Days = data.bars7Days,
                    dailyTargetMinutes = data.dailyTargetMinutes,
                    goalState = data.goalState,
                    targetWidthDp = graphWidthDp,
                    targetHeightDp = graphHeightDp
                )

                val views = RemoteViews(context.packageName, R.layout.widget_study_graph)
                views.setImageViewBitmap(R.id.widget_study_glow_bg, glowFrameBitmap)
                views.setImageViewBitmap(R.id.widget_study_graph_image, graphBitmap)

                views.setTextViewText(R.id.widget_study_streak_text, "${data.streakDays}d Streak")
                views.setTextColor(R.id.widget_study_streak_text, glowColor)

                val todayStr = formatMinutesShort(data.todayFocusMinutes)
                val targetStr = formatMinutesShort(data.dailyTargetMinutes)
                views.setTextViewText(R.id.widget_study_goal_text, "$todayStr / $targetStr")

                views.setOnClickPendingIntent(R.id.widget_study_clock_button, clockPendingIntent)
                views.setOnClickPendingIntent(R.id.widget_study_header_area, analyticsPendingIntent)
                views.setOnClickPendingIntent(R.id.widget_study_graph_image, analyticsPendingIntent)

                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}
