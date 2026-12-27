package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import com.example.R
import com.example.analytics.StudentArchetypeTier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private const val TAG = "LeaderboardWidget"

/**
 * Home-screen Live Competition Leaderboard Widget:
 * - Ideal + Mixed student cohorts constantly feeding every 1 hour via WorkManager
 * - Automatically escalates to the dedicated Elite cohort once Core is conquered
 * - Resets daily at 03:00 AM with zero rank numbers displayed
 */
class LeaderboardWidgetProvider : AppWidgetProvider() {

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetRefreshCoordinator.ensureHourlyFeedScheduled(context)
        WidgetRefreshCoordinator.ensureThreeAmDailyResetScheduled(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_MANUAL_REFRESH_LEADERBOARD) {
            val appCtx = context.applicationContext
            val manager = AppWidgetManager.getInstance(appCtx)
            val ids = manager.getAppWidgetIds(ComponentName(appCtx, LeaderboardWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                val pendingResult = goAsync()
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    try {
                        val store = WidgetSnapshotStore(appCtx)
                        store.markLeaderboardFeedUpdated()
                        val inputs = store.loadWidgetInputs()
                        updateWidgetsWithInputs(appCtx, manager, ids, inputs)
                    } catch (err: Exception) {
                        Log.w(TAG, "Manual refresh failed", err)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        if (appWidgetIds.isEmpty()) return
        val appCtx = context.applicationContext
        WidgetRefreshCoordinator.ensureHourlyFeedScheduled(appCtx)
        WidgetRefreshCoordinator.ensureThreeAmDailyResetScheduled(appCtx)
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val store = WidgetSnapshotStore(appCtx)
                store.markLeaderboardFeedUpdated()
                val inputs = store.loadWidgetInputs()
                updateWidgetsWithInputs(appCtx, appWidgetManager, appWidgetIds, inputs)
            } catch (err: Exception) {
                Log.w(TAG, "Failed updating leaderboard widget", err)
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
        const val ACTION_MANUAL_REFRESH_LEADERBOARD = "com.example.widget.ACTION_MANUAL_REFRESH_LEADERBOARD"

        private data class RowViewIds(
            val containerId: Int,
            val initialsId: Int,
            val nameId: Int,
            val tierId: Int,
            val deltaId: Int,
            val timeId: Int
        )

        private val ROW_VIEW_IDS = listOf(
            RowViewIds(
                R.id.widget_lb_row_1,
                R.id.widget_lb_row1_rank,
                R.id.widget_lb_row1_name,
                R.id.widget_lb_row1_tier,
                R.id.widget_lb_row1_delta,
                R.id.widget_lb_row1_time
            ),
            RowViewIds(
                R.id.widget_lb_row_2,
                R.id.widget_lb_row2_rank,
                R.id.widget_lb_row2_name,
                R.id.widget_lb_row2_tier,
                R.id.widget_lb_row2_delta,
                R.id.widget_lb_row2_time
            ),
            RowViewIds(
                R.id.widget_lb_row_3,
                R.id.widget_lb_row3_rank,
                R.id.widget_lb_row3_name,
                R.id.widget_lb_row3_tier,
                R.id.widget_lb_row3_delta,
                R.id.widget_lb_row3_time
            ),
            RowViewIds(
                R.id.widget_lb_row_4,
                R.id.widget_lb_row4_rank,
                R.id.widget_lb_row4_name,
                R.id.widget_lb_row4_tier,
                R.id.widget_lb_row4_delta,
                R.id.widget_lb_row4_time
            ),
            RowViewIds(
                R.id.widget_lb_row_5,
                R.id.widget_lb_row5_rank,
                R.id.widget_lb_row5_name,
                R.id.widget_lb_row5_tier,
                R.id.widget_lb_row5_delta,
                R.id.widget_lb_row5_time
            )
        )

        fun updateWidgetsWithInputs(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray,
            inputs: WidgetResolvedInputs
        ) {
            val data = WidgetDataEngine.buildLeaderboardWidgetData(
                userDisplayName = inputs.userDisplayName,
                sessions = inputs.sessions,
                dailyTargetMinutes = inputs.dailyTargetMinutes,
                profileStreakFloor = inputs.profileStreakDays,
                disciplineScore = inputs.disciplineScore
            )
            val outlineColor = if (data.snapshot.coreBoardConquered) {
                0xFFFFB547.toInt()
            } else {
                WidgetBitmapRenderer.leaderboardAccentColor(data.goalState)
            }

            val openBoardPendingIntent = WidgetRefreshCoordinator.createDestinationPendingIntent(
                context = context,
                destination = WidgetRefreshCoordinator.DEST_LEADERBOARD,
                requestCode = 4201
            )
            val refreshIntent = Intent(context, LeaderboardWidgetProvider::class.java).apply {
                action = ACTION_MANUAL_REFRESH_LEADERBOARD
            }
            val refreshFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            val refreshPendingIntent = PendingIntent.getBroadcast(context, 4202, refreshIntent, refreshFlags)

            for (appWidgetId in appWidgetIds) {
                val options = runCatching { appWidgetManager.getAppWidgetOptions(appWidgetId) }.getOrNull()
                val minWidthDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 280)
                    ?.coerceIn(220, 440)?.toFloat() ?: 310f
                val minHeightDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 210)
                    ?.coerceIn(160, 400)?.toFloat() ?: 230f

                val glowBitmap = WidgetBitmapRenderer.renderZBlackGlowFrame(
                    context = context,
                    glowColor = outlineColor,
                    targetWidthDp = minWidthDp,
                    targetHeightDp = minHeightDp
                )

                val views = RemoteViews(context.packageName, R.layout.widget_leaderboard)
                views.setImageViewBitmap(R.id.widget_lb_glow_bg, glowBitmap)
                views.setTextViewText(R.id.widget_lb_feed_badge, data.feedBadgeText)
                views.setTextViewText(R.id.widget_lb_rank_headline, data.paceHeadline)
                views.setTextColor(
                    R.id.widget_lb_rank_headline,
                    if (data.snapshot.coreBoardConquered) 0xFFFFB547.toInt() else 0xFF13D69B.toInt()
                )
                views.setTextViewText(R.id.widget_lb_gap_subtitle, data.gapSubtitle)

                views.setOnClickPendingIntent(R.id.widget_leaderboard_root, openBoardPendingIntent)
                views.setOnClickPendingIntent(R.id.widget_lb_refresh_button, refreshPendingIntent)

                ROW_VIEW_IDS.forEachIndexed { idx, rowIds ->
                    val entry = data.displayRows.getOrNull(idx)
                    if (entry == null) {
                        views.setViewVisibility(rowIds.containerId, View.GONE)
                    } else {
                        views.setViewVisibility(rowIds.containerId, View.VISIBLE)
                        views.setInt(
                            rowIds.containerId,
                            "setBackgroundResource",
                            if (entry.isUser) R.drawable.bg_widget_row_user else R.drawable.bg_widget_row_peer
                        )
                        views.setTextViewText(rowIds.initialsId, entry.initials)
                        views.setTextColor(
                            rowIds.initialsId,
                            when {
                                entry.isUser -> 0xFF13D69B.toInt()
                                entry.tier == StudentArchetypeTier.IDEAL -> 0xFFFFB547.toInt()
                                else -> 0xFF26C6F4.toInt()
                            }
                        )
                        views.setTextViewText(rowIds.nameId, entry.displayName)
                        views.setTextColor(
                            rowIds.nameId,
                            if (entry.isUser) 0xFF13D69B.toInt() else 0xFFF1F6FF.toInt()
                        )

                        views.setTextViewText(rowIds.tierId, entry.tier.badgeLabel)
                        when (entry.tier) {
                            StudentArchetypeTier.IDEAL -> {
                                views.setInt(rowIds.tierId, "setBackgroundResource", R.drawable.bg_widget_tier_ideal)
                                views.setTextColor(rowIds.tierId, 0xFFFFB547.toInt())
                            }
                            StudentArchetypeTier.MIXED -> {
                                views.setInt(rowIds.tierId, "setBackgroundResource", R.drawable.bg_widget_tier_mixed)
                                views.setTextColor(rowIds.tierId, 0xFF18D6C0.toInt())
                            }
                            StudentArchetypeTier.USER -> {
                                views.setInt(rowIds.tierId, "setBackgroundResource", R.drawable.bg_widget_tier_user)
                                views.setTextColor(rowIds.tierId, 0xFF13D69B.toInt())
                            }
                        }

                        if (entry.lastHourDeltaMinutes > 0) {
                            views.setViewVisibility(rowIds.deltaId, View.VISIBLE)
                            views.setTextViewText(rowIds.deltaId, "+${entry.lastHourDeltaMinutes}m/1h")
                            views.setTextColor(
                                rowIds.deltaId,
                                if (entry.isUser) 0xFF13D69B.toInt() else 0xFFFFB547.toInt()
                            )
                        } else {
                            views.setViewVisibility(rowIds.deltaId, View.GONE)
                        }

                        views.setTextViewText(
                            rowIds.timeId,
                            WidgetDataEngine.formatCompactMinutes(entry.focusMinutes)
                        )
                        views.setTextColor(
                            rowIds.timeId,
                            if (entry.isUser) 0xFF13D69B.toInt() else 0xFFF1F6FF.toInt()
                        )
                    }
                }

                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}
