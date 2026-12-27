package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class AppUsageCategory(val key: String, val label: String) {
    PRODUCTIVE("PRODUCTIVE", "Productive"),
    NEUTRAL("NEUTRAL", "Neutral"),
    DISTRACTING("DISTRACTING", "Distracting");

    fun next(): AppUsageCategory = when (this) {
        PRODUCTIVE -> NEUTRAL
        NEUTRAL -> DISTRACTING
        DISTRACTING -> PRODUCTIVE
    }

    companion object {
        fun fromKey(raw: String?): AppUsageCategory? =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) }
    }
}

data class DailyHabit(
    val id: String,
    val title: String,
    val category: String = "Discipline",
    val completedDatesIso: Set<String> = emptySet()
) {
    fun isCompletedOn(dateIso: String): Boolean = dateIso in completedDatesIso
}

data class ScheduledStudySession(
    val id: String,
    val title: String,
    val subjectTag: String = "BIOLOGY",
    val startMinuteOfDay: Int = 18 * 60, // 18:00
    val durationMinutes: Int = 50,
    val daysCsv: String = "1,2,3,4,5,6,7", // Calendar.SUNDAY=1 .. SATURDAY=7
    val autoBlockApps: Boolean = true
) {
    fun formattedStartTime(): String {
        val h24 = (startMinuteOfDay / 60).coerceIn(0, 23)
        val m = (startMinuteOfDay % 60).coerceIn(0, 59)
        val amPm = if (h24 < 12) "AM" else "PM"
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        return String.format(Locale.US, "%d:%02d %s", h12, m, amPm)
    }
}

data class NextScheduledSessionInfo(
    val session: ScheduledStudySession,
    val startsInLabel: String,
    val isToday: Boolean
)

/**
 * Pure JVM helper for auto-classifying apps into Productive / Neutral / Distracting
 * with explicit 1-tap manual override precedence.
 */
object AppCategoryClassifier {
    private val PRODUCTIVE_KEYWORDS = listOf(
        "ncert", "physicswallah", "pw.live", "unacademy", "allen", "aakash", "byjus", "vedantu",
        "khanacademy", "anki", "quizlet", "duolingo", "coursera", "udemy", "edx", "toppr",
        "doubtnut", "embibe", "darwin", "neetprep", "notion", "obsidian", "evernote", "onenote",
        "docs", "sheets", "slides", "classroom", "keep", "calendar", "calculator", "forest",
        "kindle", "adobe.reader", "pdf", "dictionary", "wikipedia", "scholar", "wolfram",
        "desmos", "geogebra", "clock", "notes", "study", "learn", "education", "neet", "flashcard"
    )

    private val DISTRACTING_KEYWORDS = listOf(
        "instagram", "youtube", "facebook", "katana", "twitter", "x.android", "reddit",
        "snapchat", "tiktok", "musically", "netflix", "primevideo", "hotstar", "jiocinema",
        "twitch", "discord", "telegram", "whatsapp", "threads", "pinterest", "spotify",
        "moj", "josh", "sharechat", "pubg", "bgmi", "freefire", "clash", "codm", "roblox",
        "minecraft", "candycrush", "ludo", "chess", "games", "gaming", "reels", "shorts"
    )

    fun classify(
        packageName: String,
        appLabel: String,
        blockRule: AppBlockRule? = null,
        manualOverrides: Map<String, AppUsageCategory> = emptyMap()
    ): Pair<AppUsageCategory, Boolean> {
        manualOverrides[packageName]?.let { return it to true }

        val hay = "${packageName.lowercase(Locale.US)} ${appLabel.lowercase(Locale.US)}"
        if (PRODUCTIVE_KEYWORDS.any { it in hay }) {
            return AppUsageCategory.PRODUCTIVE to false
        }
        if (blockRule != null && (blockRule.blocked || blockRule.studySessionBlock || blockRule.dailyLimitMinutes > 0L)) {
            return AppUsageCategory.DISTRACTING to false
        }
        if (DISTRACTING_KEYWORDS.any { it in hay }) {
            return AppUsageCategory.DISTRACTING to false
        }
        return AppUsageCategory.NEUTRAL to false
    }
}

object StudyScheduleResolver {
    fun findNextUpcoming(
        sessions: List<ScheduledStudySession>,
        nowMillis: Long = System.currentTimeMillis()
    ): NextScheduledSessionInfo? {
        if (sessions.isEmpty()) return null
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val todayDow = cal.get(Calendar.DAY_OF_WEEK) // 1..7
        val currentMinute = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

        var bestSession: ScheduledStudySession? = null
        var bestDeltaMinutes = Int.MAX_VALUE
        var bestIsToday = false

        for (s in sessions) {
            val allowedDays = s.daysCsv.split(",")
                .mapNotNull { it.trim().toIntOrNull() }
                .filter { it in 1..7 }
                .toSet()
                .ifEmpty { setOf(1, 2, 3, 4, 5, 6, 7) }

            for (dayOffset in 0..7) {
                val candidateDow = ((todayDow - 1 + dayOffset) % 7) + 1
                if (candidateDow !in allowedDays) continue
                val delta = dayOffset * 1440 + (s.startMinuteOfDay - currentMinute)
                if (delta >= -10 && delta < bestDeltaMinutes) {
                    bestDeltaMinutes = delta
                    bestSession = s
                    bestIsToday = (dayOffset == 0)
                }
            }
        }

        val chosen = bestSession ?: return null
        val startsInLabel = when {
            bestDeltaMinutes <= 0 -> "Starting now"
            bestDeltaMinutes < 60 -> "In ${bestDeltaMinutes}m"
            bestDeltaMinutes < 1440 -> {
                val h = bestDeltaMinutes / 60
                val m = bestDeltaMinutes % 60
                if (m > 0) "In ${h}h ${m}m" else "In ${h}h"
            }
            else -> "Tomorrow • ${chosen.formattedStartTime()}"
        }
        return NextScheduledSessionInfo(
            session = chosen,
            startsInLabel = startsInLabel,
            isToday = bestIsToday
        )
    }
}

/**
 * Local SharedPreferences JSON store for Daily Habits, Scheduled Study Sessions,
 * and 1-tap App Category overrides — zero Firestore or Room schema migrations required.
 */
class LocalDisciplinePlannerStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _habits = MutableStateFlow(loadHabits())
    val habits: StateFlow<List<DailyHabit>> = _habits.asStateFlow()

    private val _scheduledSessions = MutableStateFlow(loadScheduledSessions())
    val scheduledSessions: StateFlow<List<ScheduledStudySession>> = _scheduledSessions.asStateFlow()

    private val _categoryOverrides = MutableStateFlow(loadCategoryOverrides())
    val categoryOverrides: StateFlow<Map<String, AppUsageCategory>> = _categoryOverrides.asStateFlow()

    fun toggleHabitForDate(habitId: String, dateIso: String = todayIso()) {
        val updated = _habits.value.map { habit ->
            if (habit.id == habitId) {
                val nextDates = habit.completedDatesIso.toMutableSet()
                if (dateIso in nextDates) nextDates.remove(dateIso) else nextDates.add(dateIso)
                habit.copy(completedDatesIso = nextDates)
            } else habit
        }
        saveHabits(updated)
        _habits.value = updated
    }

    fun addHabit(title: String, category: String = "Discipline") {
        val clean = title.trim().take(80)
        if (clean.isBlank()) return
        val next = _habits.value + DailyHabit(
            id = "habit_${UUID.randomUUID().toString().take(8)}",
            title = clean,
            category = category.trim().ifBlank { "Discipline" }
        )
        saveHabits(next)
        _habits.value = next
    }

    fun deleteHabit(habitId: String) {
        val next = _habits.value.filterNot { it.id == habitId }
        saveHabits(next)
        _habits.value = next
    }

    fun addScheduledSession(
        title: String,
        subjectTag: String,
        startMinuteOfDay: Int,
        durationMinutes: Int,
        daysCsv: String = "1,2,3,4,5,6,7",
        autoBlockApps: Boolean = true
    ) {
        val cleanTitle = title.trim().ifBlank { "NEET Protected Study" }.take(80)
        val item = ScheduledStudySession(
            id = "sched_${UUID.randomUUID().toString().take(8)}",
            title = cleanTitle,
            subjectTag = subjectTag,
            startMinuteOfDay = startMinuteOfDay.coerceIn(0, 1439),
            durationMinutes = durationMinutes.coerceIn(15, 180),
            daysCsv = daysCsv.ifBlank { "1,2,3,4,5,6,7" },
            autoBlockApps = autoBlockApps
        )
        val next = (_scheduledSessions.value + item).sortedBy { it.startMinuteOfDay }
        saveScheduledSessions(next)
        _scheduledSessions.value = next
    }

    fun deleteScheduledSession(sessionId: String) {
        val next = _scheduledSessions.value.filterNot { it.id == sessionId }
        saveScheduledSessions(next)
        _scheduledSessions.value = next
    }

    fun setAppCategoryOverride(packageName: String, category: AppUsageCategory) {
        if (packageName.isBlank()) return
        val next = _categoryOverrides.value.toMutableMap()
        next[packageName] = category
        saveCategoryOverrides(next)
        _categoryOverrides.value = next
    }

    private fun loadHabits(): List<DailyHabit> {
        val raw = prefs.getString(KEY_HABITS_JSON, null)
        if (raw.isNullOrBlank()) {
            val defaults = defaultHabits()
            saveHabits(defaults)
            return defaults
        }
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val datesArr = obj.optJSONArray("dates") ?: JSONArray()
                    val dates = buildSet {
                        for (j in 0 until datesArr.length()) {
                            val d = datesArr.optString(j)
                            if (d.isNotBlank()) add(d)
                        }
                    }
                    add(
                        DailyHabit(
                            id = obj.optString("id"),
                            title = obj.optString("title"),
                            category = obj.optString("category", "Discipline"),
                            completedDatesIso = dates
                        )
                    )
                }
            }
        }.getOrElse { defaultHabits() }
    }

    private fun saveHabits(list: List<DailyHabit>) {
        val arr = JSONArray()
        for (h in list) {
            val datesArr = JSONArray()
            h.completedDatesIso.sorted().takeLast(60).forEach { datesArr.put(it) }
            arr.put(
                JSONObject()
                    .put("id", h.id)
                    .put("title", h.title)
                    .put("category", h.category)
                    .put("dates", datesArr)
            )
        }
        prefs.edit().putString(KEY_HABITS_JSON, arr.toString()).apply()
    }

    private fun loadScheduledSessions(): List<ScheduledStudySession> {
        val raw = prefs.getString(KEY_SCHEDULED_SESSIONS_JSON, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        ScheduledStudySession(
                            id = obj.optString("id"),
                            title = obj.optString("title"),
                            subjectTag = obj.optString("subjectTag", "BIOLOGY"),
                            startMinuteOfDay = obj.optInt("startMinuteOfDay", 18 * 60),
                            durationMinutes = obj.optInt("durationMinutes", 50),
                            daysCsv = obj.optString("daysCsv", "1,2,3,4,5,6,7"),
                            autoBlockApps = obj.optBoolean("autoBlockApps", true)
                        )
                    )
                }
            }
        }.getOrElse { emptyList() }
    }

    private fun saveScheduledSessions(list: List<ScheduledStudySession>) {
        val arr = JSONArray()
        for (s in list) {
            arr.put(
                JSONObject()
                    .put("id", s.id)
                    .put("title", s.title)
                    .put("subjectTag", s.subjectTag)
                    .put("startMinuteOfDay", s.startMinuteOfDay)
                    .put("durationMinutes", s.durationMinutes)
                    .put("daysCsv", s.daysCsv)
                    .put("autoBlockApps", s.autoBlockApps)
            )
        }
        prefs.edit().putString(KEY_SCHEDULED_SESSIONS_JSON, arr.toString()).apply()
    }

    private fun loadCategoryOverrides(): Map<String, AppUsageCategory> {
        val raw = prefs.getString(KEY_APP_CATEGORIES_JSON, null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val result = LinkedHashMap<String, AppUsageCategory>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val pkg = keys.next()
                val cat = AppUsageCategory.fromKey(obj.optString(pkg))
                if (cat != null) result[pkg] = cat
            }
            result
        }.getOrElse { emptyMap() }
    }

    private fun saveCategoryOverrides(map: Map<String, AppUsageCategory>) {
        val obj = JSONObject()
        map.forEach { (pkg, cat) -> obj.put(pkg, cat.key) }
        prefs.edit().putString(KEY_APP_CATEGORIES_JSON, obj.toString()).apply()
    }

    private fun defaultHabits(): List<DailyHabit> = listOf(
        DailyHabit("habit_morning_no_phone", "No social apps first 30m after waking", "Digital"),
        DailyHabit("habit_ncert_rev", "Complete daily NCERT high-yield revision", "NEET"),
        DailyHabit("habit_zero_override", "Zero emergency app blocker overrides", "Discipline"),
        DailyHabit("habit_screen_budget", "Stay inside daily screen-time budget", "Digital")
    )

    private fun todayIso(): String =
        com.example.analytics.StudyDayClock.todayStudyIso()

    companion object {
        private const val PREFS_NAME = "regeneration_local_planner_prefs"
        private const val KEY_HABITS_JSON = "daily_habits_json"
        private const val KEY_SCHEDULED_SESSIONS_JSON = "scheduled_sessions_json"
        private const val KEY_APP_CATEGORIES_JSON = "app_category_overrides_json"
    }
}
