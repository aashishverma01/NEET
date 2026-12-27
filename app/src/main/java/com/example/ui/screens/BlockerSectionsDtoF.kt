package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.blocker.BlockerActivityCategory
import com.example.blocker.BlockerActivityEntry
import com.example.blocker.BlockerActivityMerger
import com.example.blocker.BlockerDiagnosticSnapshot
import com.example.blocker.BlockerPolicyEvaluator
import com.example.data.AppBlockRule
import com.example.data.AppUsageStat
import com.example.data.InstalledAppInfo
import com.example.device.formatDurationShort
import com.example.ui.components.BlockerDiagnosticsCard
import com.example.ui.components.BlockerPermissionOnboardingCard
import com.example.ui.components.InstalledAppIcon
import com.example.ui.theme.BlockerCard
import com.example.ui.theme.BlockerHairlineDivider
import com.example.ui.theme.BlockerOverline
import com.example.ui.theme.BlockerPalette
import com.example.ui.theme.BlockerPrimaryButton
import com.example.ui.theme.BlockerSecondaryButton
import com.example.ui.theme.BlockerSectionHeader
import com.example.ui.theme.BlockerTag
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.blockerSwitchColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val DAY_SHORT_MAP = listOf(
    1 to "S",
    2 to "M",
    3 to "T",
    4 to "W",
    5 to "T",
    6 to "F",
    7 to "S"
)

private fun formatRepeatDays(csv: String): String {
    val set = csv.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
    if (set.isEmpty() || set.size == 7) return "Every day"
    if (set == setOf(2, 3, 4, 5, 6)) return "Mon–Fri"
    if (set == setOf(1, 7)) return "Sat–Sun"
    val labels = mapOf(1 to "Sun", 2 to "Mon", 3 to "Tue", 4 to "Wed", 5 to "Thu", 6 to "Fri", 7 to "Sat")
    return set.sorted().mapNotNull { labels[it] }.joinToString(", ")
}

/**
 * SECTION D — SCHEDULES AND LIMITS
 */
fun LazyListScope.schedulesAndLimitsItems(
    rules: List<AppBlockRule>,
    installedApps: List<InstalledAppInfo>,
    usageByPkg: Map<String, AppUsageStat>,
    focusSessionActive: Boolean,
    nowMs: Long,
    onOpenScheduleCreator: () -> Unit,
    onOpenTempBlockCreator: () -> Unit,
    onEditRule: (AppBlockRule) -> Unit,
    onToggleSchedule: (AppBlockRule, Boolean) -> Unit,
    onOpenAppsSection: () -> Unit
) {
    val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
    val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
    val minuteOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

    val scheduledRules = rules.filter { it.scheduleEnabled }
    val limitRules = rules.filter { it.dailyLimitMinutes > 0L }
    val activeTempRules = rules.filter { it.tempBlockUntilMillis > nowMs }
    val studyShieldRules = rules.filter { it.studySessionBlock }

    item(key = "schedules_header") {
        BlockerSectionHeader(
            title = "Schedules & Limits",
            subtitle = "Recurring time windows, daily usage caps, and session-based shields"
        )
    }

    // D1. Recurring Scheduled Blocking
    item(key = "schedules_recurring_card") {
        BlockerCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = "Scheduled blocking",
                        tint = BlockerPalette.CrimsonAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    BlockerOverline(text = "Scheduled Blocking (${scheduledRules.size})", color = BlockerPalette.TextPrimary)
                }
                BlockerSecondaryButton(
                    text = "Add Schedule",
                    onClick = onOpenScheduleCreator,
                    enabled = installedApps.isNotEmpty(),
                    leadingIcon = { Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("schedules_add_button")
                )
            }

            Spacer(Modifier.height(10.dp))

            if (scheduledRules.isEmpty()) {
                Text(
                    text = "No recurring schedules configured yet. Create a schedule with custom start/end times and repeat days to block apps automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = BlockerPalette.TextSecondary
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    scheduledRules.forEach { rule ->
                        val activeNow = BlockerPolicyEvaluator.isWithinScheduleWindow(rule, dayOfWeek, minuteOfDay)
                        val remainingMs = if (activeNow) {
                            BlockerPolicyEvaluator.computeRemainingScheduleMillis(rule, minuteOfDay)
                        } else 0L
                        Surface(
                            color = if (activeNow) BlockerPalette.CrimsonSurface else BlockerPalette.SurfaceElevated,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.dp,
                                if (activeNow) BlockerPalette.CrimsonDark.copy(alpha = 0.7f) else BlockerPalette.BorderSubtle
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onEditRule(rule) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                InstalledAppIcon(
                                    packageName = rule.packageName,
                                    appLabel = rule.appLabel,
                                    size = 36.dp
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = rule.appLabel,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = BlockerPalette.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        BlockerTag(
                                            label = if (activeNow) "Active Now" else "Armed",
                                            accentColor = if (activeNow) BlockerPalette.CrimsonAccent else BlockerPalette.StatusCaution
                                        )
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "${BlockerPolicyEvaluator.formatScheduleWindow(rule)} · ${formatRepeatDays(rule.scheduleDaysCsv)}",
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BlockerPalette.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (activeNow && remainingMs > 0L) {
                                        Text(
                                            text = "${formatDurationShort(remainingMs)} remaining in window",
                                            fontFamily = MonoFontFamily,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = BlockerPalette.CrimsonAccent
                                        )
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                Switch(
                                    checked = rule.scheduleEnabled,
                                    colors = blockerSwitchColors(),
                                    onCheckedChange = { enabled -> onToggleSchedule(rule, enabled) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // D2. Daily Usage Limits
    item(key = "schedules_limits_card") {
        BlockerCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BlockerOverline(text = "Daily Usage Limits (${limitRules.size})", color = BlockerPalette.TextPrimary)
                TextButton(onClick = onOpenAppsSection) {
                    Text("Configure App", style = MaterialTheme.typography.labelMedium, color = BlockerPalette.CrimsonAccent)
                }
            }
            if (limitRules.isEmpty()) {
                Text(
                    text = "No daily time caps active. Tap any application in the Apps section to set a daily usage allowance (5m–240m).",
                    style = MaterialTheme.typography.bodySmall,
                    color = BlockerPalette.TextSecondary
                )
            } else {
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    limitRules.forEach { rule ->
                        val usedMin = ((usageByPkg[rule.packageName]?.totalTimeMs ?: 0L) / 60_000L)
                        val limitMin = rule.dailyLimitMinutes.coerceAtLeast(1L)
                        val reached = usedMin >= limitMin
                        val progress = (usedMin.toFloat() / limitMin.toFloat()).coerceIn(0f, 1f)
                        Surface(
                            color = BlockerPalette.SurfaceElevated,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.dp,
                                if (reached) BlockerPalette.CrimsonDark else BlockerPalette.BorderSubtle
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onEditRule(rule) }
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    InstalledAppIcon(
                                        packageName = rule.packageName,
                                        appLabel = rule.appLabel,
                                        size = 32.dp
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = rule.appLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = BlockerPalette.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "${usedMin}m / ${limitMin}m",
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (reached) BlockerPalette.CrimsonAccent else BlockerPalette.TextSecondary
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp),
                                    color = if (reached) BlockerPalette.CrimsonAccent else BlockerPalette.CrimsonDark,
                                    trackColor = BlockerPalette.SurfaceTrack,
                                    strokeCap = StrokeCap.Round
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // D3. Session-Based Blocking (Focus Study Shield + Temporary Timed Blocks)
    item(key = "schedules_session_card") {
        BlockerCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.School,
                        contentDescription = "Session blocking",
                        tint = BlockerPalette.TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    BlockerOverline(text = "Session-Based Blocking", color = BlockerPalette.TextPrimary)
                }
                BlockerTag(
                    label = if (focusSessionActive) "Focus Active" else "Standby",
                    accentColor = if (focusSessionActive) BlockerPalette.CrimsonAccent else BlockerPalette.TextMuted,
                    showDot = focusSessionActive
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "${studyShieldRules.size} application(s) are assigned to auto-block whenever a Focus Mode study session is running.",
                style = MaterialTheme.typography.bodySmall,
                color = BlockerPalette.TextSecondary
            )

            BlockerHairlineDivider(modifier = Modifier.padding(vertical = 12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Temporary Timed Blocks (${activeTempRules.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = BlockerPalette.TextPrimary
                    )
                    Text(
                        text = if (activeTempRules.isEmpty()) {
                            "Start a one-off countdown block without changing permanent rules."
                        } else {
                            activeTempRules.take(3).joinToString { r ->
                                "${r.appLabel} (${formatDurationShort((r.tempBlockUntilMillis - nowMs).coerceAtLeast(0L))})"
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (activeTempRules.isNotEmpty()) BlockerPalette.CrimsonAccent else BlockerPalette.TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(10.dp))
                BlockerSecondaryButton(
                    text = "Timed Block",
                    onClick = onOpenTempBlockCreator,
                    enabled = installedApps.isNotEmpty(),
                    leadingIcon = { Icon(Icons.Outlined.Timer, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("schedules_temp_block_button")
                )
            }
        }
    }
}

/**
 * SECTION E — ACTIVITY AND HISTORY
 */
fun LazyListScope.activityAndHistoryItems(
    allEntries: List<BlockerActivityEntry>,
    selectedCategory: BlockerActivityCategory,
    onSelectCategory: (BlockerActivityCategory) -> Unit
) {
    val filtered = BlockerActivityMerger.filterByCategory(allEntries, selectedCategory)

    item(key = "activity_header") {
        BlockerSectionHeader(
            title = "Activity & History",
            subtitle = "${allEntries.size} real enforcement, schedule, and alert events recorded"
        )
    }

    item(key = "activity_filters") {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(BlockerActivityCategory.entries, key = { it.name }) { cat ->
                val active = selectedCategory == cat
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (active) BlockerPalette.CrimsonSurface else BlockerPalette.SurfaceBase,
                    border = BorderStroke(
                        1.dp,
                        if (active) BlockerPalette.CrimsonAccent.copy(alpha = 0.7f) else BlockerPalette.BorderSubtle
                    ),
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .clickable { onSelectCategory(cat) }
                        .testTag("activity_filter_${cat.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = cat.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) BlockerPalette.TextPrimary else BlockerPalette.TextSecondary
                        )
                    }
                }
            }
        }
    }

    if (filtered.isEmpty()) {
        item(key = "activity_empty") {
            BlockerCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.History,
                        contentDescription = "No events",
                        tint = BlockerPalette.TextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = if (selectedCategory == BlockerActivityCategory.ALL) {
                            "No blocking events logged yet. Real blocked launch attempts, activations, schedules, permission alerts, and overrides will appear here automatically."
                        } else {
                            "No ${selectedCategory.label.lowercase()} events recorded yet."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = BlockerPalette.TextSecondary
                    )
                }
            }
        }
    } else {
        items(filtered, key = { it.id }) { entry ->
            ActivityEntryCard(entry = entry)
        }
    }
}

@Composable
private fun ActivityEntryCard(entry: BlockerActivityEntry) {
    val timeText = if (entry.timestampMs > 0L) {
        SimpleDateFormat("HH:mm · dd MMM", Locale.getDefault()).format(Date(entry.timestampMs))
    } else {
        "Recorded"
    }
    val (accent, icon) = when {
        entry.eventType == "PERMISSION_REVOKED" || entry.eventType == "SERVICE_DISCONNECTED" ->
            BlockerPalette.StatusCaution to Icons.Outlined.WarningAmber
        entry.isInterrupted || entry.eventType == "OVERRIDE_USED" || entry.eventType == "OVERRIDE_ATTEMPT" ->
            BlockerPalette.CrimsonAccent to Icons.Outlined.ErrorOutline
        entry.eventType == "BLOCK_TRIGGERED" ->
            BlockerPalette.CrimsonAccent to Icons.Outlined.Block
        entry.category == BlockerActivityCategory.SCHEDULES ->
            BlockerPalette.StatusCaution to Icons.Outlined.Schedule
        entry.eventType == "DEEP_LOCK_COMPLETED" ->
            BlockerPalette.StatusVerified to Icons.Outlined.History
        else ->
            BlockerPalette.TextSecondary to Icons.Outlined.History
    }

    BlockerCard(
        modifier = Modifier.fillMaxWidth(),
        highlighted = entry.isInterrupted || entry.eventType == "OVERRIDE_USED",
        contentPadding = 12.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = entry.eventType,
                    tint = accent,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(18.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = BlockerPalette.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = entry.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = BlockerPalette.TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = buildString {
                            append(timeText)
                            if (entry.durationMinutes > 0L) append(" · ${entry.durationMinutes}m")
                        },
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = BlockerPalette.TextMuted
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            BlockerTag(
                label = when (entry.eventType) {
                    "BLOCK_TRIGGERED" -> "Blocked"
                    "DEEP_LOCK_STARTED" -> "Deep Lock"
                    "DEEP_LOCK_COMPLETED" -> "Completed"
                    "OVERRIDE_USED" -> "Override"
                    "OVERRIDE_ATTEMPT" -> "Attempt"
                    "PERMISSION_REVOKED" -> "Permission"
                    "SERVICE_DISCONNECTED" -> "Service Off"
                    "SESSION_INTERRUPTED" -> "Interrupted"
                    "RULE_ENABLED" -> "Enabled"
                    "RULE_DISABLED" -> "Disabled"
                    "STRICT_MODE_ENABLED" -> "Strict On"
                    "STRICT_MODE_DISABLED" -> "Strict Off"
                    "SCHEDULE_UPDATED" -> "Schedule"
                    "TEMP_BLOCK_STARTED", "TEMP_BLOCK_SESSION" -> "Timed"
                    else -> entry.category.label
                },
                accentColor = accent
            )
        }
    }
}

/**
 * SECTION F — PERMISSIONS AND DIAGNOSTICS
 */
fun LazyListScope.permissionsAndDiagnosticsItems(
    diagnostics: BlockerDiagnosticSnapshot,
    isVerifying: Boolean,
    onOpenAccessibilityDisclosure: () -> Unit,
    onVerifyNow: () -> Unit
) {
    item(key = "diag_header") {
        BlockerSectionHeader(
            title = "Permissions & Diagnostics",
            subtitle = "Live Android OS enforcement health and recovery tools"
        )
    }

    item(key = "diag_verify_button") {
        BlockerPrimaryButton(
            text = if (isVerifying) "Verifying Android Services..." else "Verify Native Status Now",
            onClick = onVerifyNow,
            loading = isVerifying,
            crimson = false,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("diagnostics_verify_now_button")
        )
    }

    item(key = "diag_metrics_card") {
        BlockerDiagnosticsCard(diagnostics = diagnostics)
    }

    item(key = "diag_onboarding_card") {
        BlockerPermissionOnboardingCard(
            diagnostics = diagnostics,
            onOpenAccessibilityDisclosure = onOpenAccessibilityDisclosure,
            onPermissionsRechecked = onVerifyNow
        )
    }
}

/**
 * Multi-app recurring schedule creator dialog for Section D.
 */
@Composable
fun CreateScheduleDialog(
    installedApps: List<InstalledAppInfo>,
    onDismiss: () -> Unit,
    onSaveSchedule: (List<Pair<String, String>>, Long, Long, String) -> Unit
) {
    val selectedPkgs = remember { mutableStateListOf<String>() }
    val selectedDays = remember { mutableStateListOf(1, 2, 3, 4, 5, 6, 7) }
    var startHour by remember { mutableFloatStateOf(22f) }
    var startMin by remember { mutableFloatStateOf(0f) }
    var endHour by remember { mutableFloatStateOf(6f) }
    var endMin by remember { mutableFloatStateOf(0f) }

    val startTotal = startHour.toLong() * 60L + startMin.toLong()
    val endTotal = endHour.toLong() * 60L + endMin.toLong()
    val isOvernight = startTotal > endTotal

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BlockerPalette.SurfaceElevated,
        shape = RoundedCornerShape(14.dp),
        title = {
            Text(
                text = "Create Blocking Schedule",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = BlockerPalette.TextPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BlockerOverline(text = "Repeat Days", color = BlockerPalette.TextSecondary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    DAY_SHORT_MAP.forEach { (dayInt, lbl) ->
                        val active = dayInt in selectedDays
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) BlockerPalette.CrimsonDark else BlockerPalette.SurfaceBase,
                            border = BorderStroke(
                                1.dp,
                                if (active) BlockerPalette.CrimsonAccent else BlockerPalette.BorderSubtle
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .clickable {
                                    if (active && selectedDays.size > 1) selectedDays.remove(dayInt)
                                    else if (!active) selectedDays.add(dayInt)
                                }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = lbl,
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) BlockerPalette.TextPrimary else BlockerPalette.TextMuted
                                )
                            }
                        }
                    }
                }

                BlockerOverline(
                    text = "Window: ${String.format(Locale.US, "%02d:%02d – %02d:%02d", startHour.toInt(), startMin.toInt(), endHour.toInt(), endMin.toInt())}" +
                        if (isOvernight) " (Overnight)" else "",
                    color = BlockerPalette.CrimsonAccent
                )

                Text(
                    text = "Start: ${String.format(Locale.US, "%02d:%02d", startHour.toInt(), startMin.toInt())}",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = BlockerPalette.TextSecondary
                )
                Slider(
                    value = startHour,
                    onValueChange = { startHour = it },
                    valueRange = 0f..23f,
                    steps = 22,
                    colors = SliderDefaults.colors(
                        thumbColor = BlockerPalette.CrimsonAccent,
                        activeTrackColor = BlockerPalette.CrimsonDark,
                        inactiveTrackColor = BlockerPalette.SurfaceTrack
                    )
                )
                Slider(
                    value = startMin,
                    onValueChange = { startMin = it },
                    valueRange = 0f..59f,
                    steps = 58,
                    colors = SliderDefaults.colors(
                        thumbColor = BlockerPalette.CrimsonAccent,
                        activeTrackColor = BlockerPalette.CrimsonDark,
                        inactiveTrackColor = BlockerPalette.SurfaceTrack
                    )
                )

                Text(
                    text = "End: ${String.format(Locale.US, "%02d:%02d", endHour.toInt(), endMin.toInt())}",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = BlockerPalette.TextSecondary
                )
                Slider(
                    value = endHour,
                    onValueChange = { endHour = it },
                    valueRange = 0f..23f,
                    steps = 22,
                    colors = SliderDefaults.colors(
                        thumbColor = BlockerPalette.CrimsonAccent,
                        activeTrackColor = BlockerPalette.CrimsonDark,
                        inactiveTrackColor = BlockerPalette.SurfaceTrack
                    )
                )
                Slider(
                    value = endMin,
                    onValueChange = { endMin = it },
                    valueRange = 0f..59f,
                    steps = 58,
                    colors = SliderDefaults.colors(
                        thumbColor = BlockerPalette.CrimsonAccent,
                        activeTrackColor = BlockerPalette.CrimsonDark,
                        inactiveTrackColor = BlockerPalette.SurfaceTrack
                    )
                )

                BlockerHairlineDivider()
                BlockerOverline(text = "Select Applications (${selectedPkgs.size})", color = BlockerPalette.TextSecondary)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    installedApps.take(25).forEach { app ->
                        val checked = app.packageName in selectedPkgs
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (checked) selectedPkgs.remove(app.packageName) else selectedPkgs.add(app.packageName)
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    if (it && app.packageName !in selectedPkgs) selectedPkgs.add(app.packageName)
                                    else if (!it) selectedPkgs.remove(app.packageName)
                                },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = BlockerPalette.CrimsonDark,
                                    checkmarkColor = BlockerPalette.TextPrimary,
                                    uncheckedColor = BlockerPalette.TextMuted
                                )
                            )
                            Spacer(Modifier.width(6.dp))
                            InstalledAppIcon(packageName = app.packageName, appLabel = app.appLabel, size = 28.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = app.appLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = BlockerPalette.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            BlockerPrimaryButton(
                text = "Save Schedule",
                enabled = selectedPkgs.isNotEmpty() && selectedDays.isNotEmpty(),
                onClick = {
                    val pairs = installedApps
                        .filter { it.packageName in selectedPkgs }
                        .map { it.packageName to it.appLabel }
                    onSaveSchedule(
                        pairs,
                        startTotal,
                        endTotal,
                        selectedDays.sorted().joinToString(",")
                    )
                },
                modifier = Modifier.testTag("create_schedule_save_button")
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = BlockerPalette.TextSecondary)
            }
        }
    )
}

/**
 * Multi-app temporary timed block creator dialog for Section D.
 */
@Composable
fun CreateTimedBlockDialog(
    installedApps: List<InstalledAppInfo>,
    onDismiss: () -> Unit,
    onStartTimedBlock: (List<Pair<String, String>>, Int) -> Unit
) {
    val selectedPkgs = remember { mutableStateListOf<String>() }
    var minutes by remember { mutableStateOf(60) }
    val presets = listOf(15 to "15m", 30 to "30m", 60 to "1h", 120 to "2h", 240 to "4h")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BlockerPalette.SurfaceElevated,
        shape = RoundedCornerShape(14.dp),
        title = {
            Text(
                text = "Start Timed Block",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = BlockerPalette.TextPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BlockerOverline(text = "Duration", color = BlockerPalette.TextSecondary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presets.forEach { (m, lbl) ->
                        val chosen = minutes == m
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (chosen) BlockerPalette.CrimsonDark else BlockerPalette.SurfaceBase,
                            border = BorderStroke(1.dp, if (chosen) BlockerPalette.CrimsonAccent else BlockerPalette.BorderSubtle),
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .clickable { minutes = m }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = lbl,
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (chosen) BlockerPalette.TextPrimary else BlockerPalette.TextSecondary
                                )
                            }
                        }
                    }
                }
                BlockerHairlineDivider()
                BlockerOverline(text = "Select Applications (${selectedPkgs.size})", color = BlockerPalette.TextSecondary)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    installedApps.take(25).forEach { app ->
                        val checked = app.packageName in selectedPkgs
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (checked) selectedPkgs.remove(app.packageName) else selectedPkgs.add(app.packageName)
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    if (it && app.packageName !in selectedPkgs) selectedPkgs.add(app.packageName)
                                    else if (!it) selectedPkgs.remove(app.packageName)
                                },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = BlockerPalette.CrimsonDark,
                                    checkmarkColor = BlockerPalette.TextPrimary,
                                    uncheckedColor = BlockerPalette.TextMuted
                                )
                            )
                            Spacer(Modifier.width(6.dp))
                            InstalledAppIcon(packageName = app.packageName, appLabel = app.appLabel, size = 28.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = app.appLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = BlockerPalette.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            BlockerPrimaryButton(
                text = "Block (${selectedPkgs.size})",
                enabled = selectedPkgs.isNotEmpty(),
                onClick = {
                    val pairs = installedApps
                        .filter { it.packageName in selectedPkgs }
                        .map { it.packageName to it.appLabel }
                    onStartTimedBlock(pairs, minutes)
                },
                modifier = Modifier.testTag("create_timed_block_confirm")
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = BlockerPalette.TextSecondary)
            }
        }
    )
}
