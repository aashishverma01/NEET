package com.example.blocker

import com.example.data.BlockEventLog
import com.example.device.local.LocalBlockAuditEntity
import com.example.device.local.LocalBlockingSessionEntity

enum class BlockerActivityCategory(val label: String) {
    ALL("All"),
    BLOCKED("Blocked"),
    SESSIONS("Activations"),
    SCHEDULES("Schedules"),
    ALERTS("Alerts")
}

data class BlockerActivityEntry(
    val id: String,
    val eventType: String,
    val title: String,
    val detail: String,
    val packageName: String,
    val timestampMs: Long,
    val durationMinutes: Long,
    val category: BlockerActivityCategory,
    val isWarning: Boolean = false,
    val isInterrupted: Boolean = false
)

/**
 * Merges real local Room audit events, local blocking sessions, and cloud Firestore block logs
 * into a single deduplicated, reverse-chronological activity timeline for the Block menu.
 */
object BlockerActivityMerger {

    fun merge(
        localAuditEvents: List<LocalBlockAuditEntity>,
        localSessions: List<LocalBlockingSessionEntity>,
        cloudEvents: List<BlockEventLog>,
        maxItems: Int = 80
    ): List<BlockerActivityEntry> {
        val merged = mutableListOf<BlockerActivityEntry>()
        val seenFingerprints = HashSet<String>()

        fun fingerprint(type: String, pkg: String, tsMs: Long): String {
            // 15-second bucket avoids showing duplicate local+cloud copies of the exact same event
            val bucket = tsMs / 15_000L
            return "$type|${pkg.lowercase()}|$bucket"
        }

        // 1. Local Room audit events (most complete & offline-first)
        for (ev in localAuditEvents) {
            val fp = fingerprint(ev.eventType, ev.packageName, ev.timestampMs)
            if (seenFingerprints.add(fp)) {
                merged += BlockerActivityEntry(
                    id = "local_${ev.id}",
                    eventType = ev.eventType,
                    title = formatTitle(ev.eventType, ev.appLabel),
                    detail = ev.reason.ifBlank { defaultDetail(ev.eventType) },
                    packageName = ev.packageName,
                    timestampMs = ev.timestampMs,
                    durationMinutes = ev.durationMinutes,
                    category = categorizeEvent(ev.eventType, ev.reason),
                    isWarning = isWarningEvent(ev.eventType),
                    isInterrupted = isInterruptedEvent(ev.eventType, ev.reason)
                )
            }
        }

        // 2. Cloud Firestore block logs (restores history after reinstall or cross-device sync)
        for (ev in cloudEvents) {
            val tsMs = (ev.createdAt?.seconds ?: 0L) * 1000L
            val fp = fingerprint(ev.eventType, ev.packageName, tsMs)
            if (seenFingerprints.add(fp)) {
                merged += BlockerActivityEntry(
                    id = "cloud_${ev.id.ifBlank { "${ev.eventType}_$tsMs" }}",
                    eventType = ev.eventType,
                    title = formatTitle(ev.eventType, ev.appLabel),
                    detail = ev.reason.ifBlank { defaultDetail(ev.eventType) },
                    packageName = ev.packageName,
                    timestampMs = tsMs,
                    durationMinutes = ev.durationMinutes,
                    category = categorizeEvent(ev.eventType, ev.reason),
                    isWarning = isWarningEvent(ev.eventType),
                    isInterrupted = isInterruptedEvent(ev.eventType, ev.reason)
                )
            }
        }

        // 3. Interrupted or completed local blocking sessions (e.g., overridden Deep Lock, temp blocks)
        for (sess in localSessions) {
            val eventType = if (!sess.completedCleanly) {
                "SESSION_INTERRUPTED"
            } else if (sess.sessionType == "TEMP_BLOCK") {
                "TEMP_BLOCK_SESSION"
            } else {
                continue // Deep Lock completed/overridden already covered by audit events unless interrupted
            }
            val fp = fingerprint(eventType, sess.label, sess.endedAtMs)
            if (seenFingerprints.add(fp)) {
                merged += BlockerActivityEntry(
                    id = "sess_${sess.id}",
                    eventType = eventType,
                    title = sess.label.ifBlank { sess.sessionType.replace('_', ' ') },
                    detail = if (!sess.completedCleanly) {
                        "Interrupted after ${sess.durationMinutes}m • ${sess.interruptionsBlocked} blocked attempts"
                    } else {
                        "${sess.targetAppsCount} app(s) • ${sess.durationMinutes}m timed session"
                    },
                    packageName = "",
                    timestampMs = sess.endedAtMs,
                    durationMinutes = sess.durationMinutes,
                    category = if (!sess.completedCleanly) BlockerActivityCategory.ALERTS else BlockerActivityCategory.SESSIONS,
                    isWarning = !sess.completedCleanly,
                    isInterrupted = !sess.completedCleanly
                )
            }
        }

        return merged
            .sortedByDescending { it.timestampMs }
            .take(maxItems)
    }

    fun filterByCategory(
        entries: List<BlockerActivityEntry>,
        category: BlockerActivityCategory
    ): List<BlockerActivityEntry> {
        if (category == BlockerActivityCategory.ALL) return entries
        return entries.filter { entry ->
            when (category) {
                BlockerActivityCategory.ALL -> true
                BlockerActivityCategory.BLOCKED -> entry.eventType == "BLOCK_TRIGGERED"
                BlockerActivityCategory.SESSIONS -> entry.category == BlockerActivityCategory.SESSIONS
                BlockerActivityCategory.SCHEDULES -> entry.category == BlockerActivityCategory.SCHEDULES ||
                    (entry.eventType == "BLOCK_TRIGGERED" && entry.detail.contains("SCHEDULE", ignoreCase = true))
                BlockerActivityCategory.ALERTS -> entry.category == BlockerActivityCategory.ALERTS ||
                    entry.isWarning || entry.isInterrupted
            }
        }
    }

    fun categorizeEvent(eventType: String, reason: String): BlockerActivityCategory {
        val upperReason = reason.uppercase()
        return when (eventType) {
            "BLOCK_TRIGGERED" -> if (upperReason.contains("SCHEDULE")) {
                BlockerActivityCategory.SCHEDULES
            } else {
                BlockerActivityCategory.BLOCKED
            }
            "SCHEDULE_UPDATED", "SCHEDULE_ACTIVATED", "SCHEDULE_DEACTIVATED" ->
                BlockerActivityCategory.SCHEDULES
            "PERMISSION_REVOKED", "SERVICE_DISCONNECTED", "OVERRIDE_ATTEMPT", "OVERRIDE_USED", "SESSION_INTERRUPTED" ->
                BlockerActivityCategory.ALERTS
            "DEEP_LOCK_STARTED", "DEEP_LOCK_COMPLETED", "RULE_ENABLED", "RULE_DISABLED",
            "STRICT_MODE_ENABLED", "STRICT_MODE_DISABLED", "TEMP_BLOCK_STARTED", "TEMP_BLOCK_SESSION" ->
                BlockerActivityCategory.SESSIONS
            else -> BlockerActivityCategory.SESSIONS
        }
    }

    private fun isWarningEvent(eventType: String): Boolean =
        eventType == "PERMISSION_REVOKED" ||
            eventType == "SERVICE_DISCONNECTED" ||
            eventType == "OVERRIDE_USED" ||
            eventType == "OVERRIDE_ATTEMPT" ||
            eventType == "SESSION_INTERRUPTED"

    private fun isInterruptedEvent(eventType: String, reason: String): Boolean =
        eventType == "SESSION_INTERRUPTED" ||
            eventType == "SERVICE_DISCONNECTED" ||
            eventType == "PERMISSION_REVOKED" ||
            (eventType == "OVERRIDE_USED" && reason.contains("Deep Lock", ignoreCase = true))

    private fun formatTitle(eventType: String, appLabel: String): String {
        val cleanLabel = appLabel.trim()
        if (cleanLabel.isNotEmpty()) return cleanLabel
        return when (eventType) {
            "BLOCK_TRIGGERED" -> "Blocked App Attempt"
            "DEEP_LOCK_STARTED" -> "Deep Lock Activated"
            "DEEP_LOCK_COMPLETED" -> "Deep Lock Completed"
            "STRICT_MODE_ENABLED" -> "Strict Mode Enabled"
            "STRICT_MODE_DISABLED" -> "Strict Mode Disabled"
            "RULE_ENABLED" -> "App Protection Enabled"
            "RULE_DISABLED" -> "App Protection Disabled"
            "SCHEDULE_UPDATED" -> "Schedule Updated"
            "TEMP_BLOCK_STARTED" -> "Temporary Block Started"
            "PERMISSION_REVOKED" -> "Accessibility Permission Missing"
            "SERVICE_DISCONNECTED" -> "Native Service Disconnected"
            "OVERRIDE_ATTEMPT" -> "Override Attempted"
            "OVERRIDE_USED" -> "Emergency Override Used"
            else -> eventType.replace('_', ' ')
        }
    }

    private fun defaultDetail(eventType: String): String = when (eventType) {
        "BLOCK_TRIGGERED" -> "Launch intercepted by native Accessibility blocker"
        "DEEP_LOCK_STARTED" -> "Time-locked Deep Lock session activated"
        "DEEP_LOCK_COMPLETED" -> "Deep Lock finished without override"
        "PERMISSION_REVOKED" -> "Android Accessibility permission was revoked or disabled"
        "SERVICE_DISCONNECTED" -> "Native AccessibilityService disconnected by Android OS"
        "OVERRIDE_ATTEMPT" -> "Override friction dialog opened"
        "OVERRIDE_USED" -> "Deliberate emergency override completed"
        else -> eventType.replace('_', ' ')
    }
}
