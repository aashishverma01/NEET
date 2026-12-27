package com.example.data

import android.content.Context
import com.example.R
import com.example.data.syllabus.NeetOfficialSyllabus
import com.example.data.syllabus.OfficialSyllabusChapter
import com.example.data.syllabus.SyllabusStatus
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class RegenerationRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun todayIso(): String =
        com.example.analytics.StudyDayClock.todayStudyIso()

    // --- User Profile ---

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    handleStreamError(error, OperationType.GET, path, userId)
                }
        )
    }

    suspend fun ensureUserProfile(displayName: String): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not authenticated"))
        val docPath = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val safeName = displayName.trim().take(80).ifBlank { "Scholar" }
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "dailyScreenLimitMinutes" to 120L,
                    "dailyFocusTargetMinutes" to 240L,
                    "neetTargetScore" to 680L,
                    "neetExamDateIso" to "2027-05-03",
                    "defaultCooldownSeconds" to 30L,
                    "currentStreakDays" to 0L,
                    "bestStreakDays" to 0L,
                    "lastFocusDateIso" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProfileTargets(
        displayName: String,
        dailyScreenLimitMinutes: Long,
        dailyFocusTargetMinutes: Long,
        neetTargetScore: Long,
        neetExamDateIso: String,
        defaultCooldownSeconds: Long
    ): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            val payload = mapOf(
                "displayName" to displayName.trim().take(80).ifBlank { "Scholar" },
                "dailyScreenLimitMinutes" to dailyScreenLimitMinutes.coerceIn(15L, 720L),
                "dailyFocusTargetMinutes" to dailyFocusTargetMinutes.coerceIn(15L, 720L),
                "neetTargetScore" to neetTargetScore.coerceIn(100L, 720L),
                "neetExamDateIso" to neetExamDateIso.trim().take(20).ifBlank { "2027-05-03" },
                "defaultCooldownSeconds" to defaultCooldownSeconds.coerceIn(5L, 300L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateFocusStreak(
        currentStreak: Long,
        bestStreak: Long,
        lastFocusDateIso: String
    ): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            val payload = mapOf(
                "currentStreakDays" to currentStreak.coerceIn(0L, 3650L),
                "bestStreakDays" to bestStreak.coerceIn(0L, 3650L),
                "lastFocusDateIso" to lastFocusDateIso.take(20),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- Focus Sessions ---

    fun observeFocusSessions(userId: String): Flow<List<FocusSession>> = flow {
        val path = "users/$userId/focus_sessions"
        emitAll(
            db.collection("users").document(userId).collection("focus_sessions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FocusSession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, path, userId)
                }
        )
    }

    suspend fun createFocusSession(
        taskTitle: String,
        presetType: String,
        subjectTag: String,
        plannedMinutes: Long,
        breakMinutes: Long,
        sessionId: String? = null,
        chapterId: String = "",
        chapterName: String = "",
        startedAtMillis: Long = System.currentTimeMillis(),
        dateIso: String = todayIso()
    ): Result<String> {
        var docPath = "users/unauthenticated/focus_sessions"
        return try {
            val uid = requireUserId()
            val resolvedSubject = StudySubject.fromKeyOrNull(subjectTag)
                ?: return Result.failure(
                    IllegalArgumentException("Please select Physics, Chemistry, Botany, or Zoology before starting.")
                )
            val col = db.collection("users").document(uid).collection("focus_sessions")
            val docRef = if (!sessionId.isNullOrBlank()) col.document(sessionId) else col.document()
            docPath = docRef.path
            val safePreset = if (presetType in listOf("POMODORO_25", "FOCUS_50", "DEEP_90", "CUSTOM")) {
                presetType
            } else "CUSTOM"
            val safeDateIso = if (Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(dateIso)) {
                dateIso
            } else todayIso()
            val payload = mapOf(
                "userId" to uid,
                "taskTitle" to taskTitle.trim().take(120).ifBlank { "${resolvedSubject.displayName} Study Session" },
                "presetType" to safePreset,
                "subjectTag" to resolvedSubject.key,
                "chapterId" to chapterId.trim().take(64),
                "chapterName" to chapterName.trim().take(140),
                "plannedMinutes" to plannedMinutes.coerceIn(1L, 360L),
                "actualMinutes" to 0L,
                "breakMinutes" to breakMinutes.coerceIn(0L, 60L),
                "interruptionsCount" to 0L,
                "startedAtMillis" to startedAtMillis.coerceAtLeast(0L),
                "endedAtMillis" to 0L,
                "activeDurationSeconds" to 0L,
                "pauseDurationSeconds" to 0L,
                "completedEarly" to false,
                "pauseResumeIntervalsJson" to "[]",
                "needsRecovery" to false,
                "status" to FocusSession.STATUS_ACTIVE,
                "dateIso" to safeDateIso,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateFocusSessionCheckpoint(
        sessionId: String,
        status: String,
        actualMinutes: Long,
        activeDurationSeconds: Long,
        pauseDurationSeconds: Long,
        interruptionsCount: Long,
        pauseResumeIntervalsJson: String = "[]"
    ): Result<Unit> {
        var docPath = "users/unauthenticated/focus_sessions/$sessionId"
        return try {
            val uid = requireUserId()
            require(sessionId.isNotBlank()) { "Session ID required" }
            val safeStatus = if (status in listOf(FocusSession.STATUS_ACTIVE, FocusSession.STATUS_PAUSED)) {
                status
            } else FocusSession.STATUS_ACTIVE
            val docRef = db.collection("users").document(uid)
                .collection("focus_sessions").document(sessionId)
            docPath = docRef.path
            val payload = mapOf(
                "status" to safeStatus,
                "actualMinutes" to actualMinutes.coerceIn(0L, 720L),
                "activeDurationSeconds" to activeDurationSeconds.coerceIn(0L, 86_400L),
                "pauseDurationSeconds" to pauseDurationSeconds.coerceIn(0L, 86_400L),
                "interruptionsCount" to interruptionsCount.coerceIn(0L, 500L),
                "pauseResumeIntervalsJson" to pauseResumeIntervalsJson.take(2000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun finishFocusSession(
        sessionId: String,
        completed: Boolean,
        actualMinutes: Long,
        interruptionsCount: Long,
        activeDurationSeconds: Long = actualMinutes * 60L,
        pauseDurationSeconds: Long = 0L,
        endedAtMillis: Long = System.currentTimeMillis(),
        terminalStatusOverride: String? = null,
        completedEarly: Boolean = false,
        pauseResumeIntervalsJson: String = "[]",
        needsRecovery: Boolean = false,
        fallbackSession: FocusSession? = null
    ): Result<Unit> {
        var docPath = "users/unauthenticated/focus_sessions/$sessionId"
        return try {
            val uid = requireUserId()
            require(sessionId.isNotBlank()) { "Session ID required" }
            val docRef = db.collection("users").document(uid)
                .collection("focus_sessions").document(sessionId)
            docPath = docRef.path
            val validTerminalStatuses = setOf(
                FocusSession.STATUS_COMPLETED,
                FocusSession.STATUS_COMPLETED_EARLY,
                FocusSession.STATUS_INTERRUPTED,
                FocusSession.STATUS_ABANDONED
            )
            val terminalStatus = when {
                terminalStatusOverride != null && terminalStatusOverride in validTerminalStatuses -> terminalStatusOverride
                completed && completedEarly -> FocusSession.STATUS_COMPLETED_EARLY
                completed -> FocusSession.STATUS_COMPLETED
                needsRecovery -> FocusSession.STATUS_INTERRUPTED
                else -> FocusSession.STATUS_ABANDONED
            }
            val safeActualMin = actualMinutes.coerceIn(0L, 720L)
            val safeActiveSec = activeDurationSeconds.coerceIn(0L, 86_400L)
            val safePauseSec = pauseDurationSeconds.coerceIn(0L, 86_400L)
            val safeEndedMs = endedAtMillis.coerceAtLeast(0L)
            val safeInterruptions = interruptionsCount.coerceIn(0L, 500L)
            val safeIntervals = pauseResumeIntervalsJson.take(2000)

            val existing = try {
                docRef.get().await()
            } catch (_: Exception) {
                null
            }
            if (existing != null && existing.exists()) {
                // Idempotency guard: if Firestore doc is already terminal, do not double-write or fail rules
                val existingStatus = existing.getString("status").orEmpty()
                if (existingStatus in validTerminalStatuses) {
                    return Result.success(Unit)
                }
                val payload = mapOf(
                    "status" to terminalStatus,
                    "actualMinutes" to safeActualMin,
                    "activeDurationSeconds" to safeActiveSec,
                    "pauseDurationSeconds" to safePauseSec,
                    "endedAtMillis" to safeEndedMs,
                    "interruptionsCount" to safeInterruptions,
                    "completedEarly" to (completedEarly || terminalStatus == FocusSession.STATUS_COMPLETED_EARLY),
                    "pauseResumeIntervalsJson" to safeIntervals,
                    "needsRecovery" to needsRecovery,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(payload).await()
            } else if (fallbackSession != null) {
                val resolvedSubject = StudySubject.fromKeyOrNull(fallbackSession.subjectTag)
                    ?: return Result.failure(IllegalArgumentException("Cannot save unclassified focus session."))
                val safePreset = if (fallbackSession.presetType in listOf("POMODORO_25", "FOCUS_50", "DEEP_90", "CUSTOM")) {
                    fallbackSession.presetType
                } else "CUSTOM"
                val safeDateIso = if (Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(fallbackSession.dateIso)) {
                    fallbackSession.dateIso
                } else todayIso()
                val fullPayload = mapOf(
                    "userId" to uid,
                    "taskTitle" to fallbackSession.taskTitle.trim().take(120).ifBlank { "${resolvedSubject.displayName} Study Session" },
                    "presetType" to safePreset,
                    "subjectTag" to resolvedSubject.key,
                    "chapterId" to fallbackSession.chapterId.trim().take(64),
                    "chapterName" to fallbackSession.chapterName.trim().take(140),
                    "plannedMinutes" to fallbackSession.plannedMinutes.coerceIn(1L, 360L),
                    "actualMinutes" to safeActualMin,
                    "breakMinutes" to fallbackSession.breakMinutes.coerceIn(0L, 60L),
                    "interruptionsCount" to safeInterruptions,
                    "startedAtMillis" to fallbackSession.startedAtMillis.coerceAtLeast(0L),
                    "endedAtMillis" to safeEndedMs,
                    "activeDurationSeconds" to safeActiveSec,
                    "pauseDurationSeconds" to safePauseSec,
                    "completedEarly" to (completedEarly || terminalStatus == FocusSession.STATUS_COMPLETED_EARLY),
                    "pauseResumeIntervalsJson" to safeIntervals,
                    "needsRecovery" to needsRecovery,
                    "status" to terminalStatus,
                    "dateIso" to safeDateIso,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(fullPayload).await()
            } else {
                val payload = mapOf(
                    "status" to terminalStatus,
                    "actualMinutes" to safeActualMin,
                    "activeDurationSeconds" to safeActiveSec,
                    "pauseDurationSeconds" to safePauseSec,
                    "endedAtMillis" to safeEndedMs,
                    "interruptionsCount" to safeInterruptions,
                    "completedEarly" to (completedEarly || terminalStatus == FocusSession.STATUS_COMPLETED_EARLY),
                    "pauseResumeIntervalsJson" to safeIntervals,
                    "needsRecovery" to needsRecovery,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- App Block Rules ---

    fun observeAppRules(userId: String): Flow<List<AppBlockRule>> = flow {
        val path = "users/$userId/app_rules"
        emitAll(
            db.collection("users").document(userId).collection("app_rules")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AppBlockRule::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.appLabel.lowercase() }
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, path, userId)
                }
        )
    }

    suspend fun upsertAppBlockRule(rule: AppBlockRule): Result<Unit> {
        var docPath = "users/unauthenticated/app_rules"
        return try {
            val uid = requireUserId()
            val ruleId = sanitizeRuleId(rule.packageName)
            val docRef = db.collection("users").document(uid)
                .collection("app_rules").document(ruleId)
            docPath = docRef.path
            val existing = docRef.get().await()
            val safeLabel = rule.appLabel.trim().take(100).ifBlank { rule.packageName.take(100) }
            val safePackage = rule.packageName.trim().take(160)
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "appLabel" to safeLabel,
                        "blocked" to rule.blocked,
                        "strictMode" to rule.strictMode,
                        "studySessionBlock" to rule.studySessionBlock,
                        "dailyLimitMinutes" to rule.dailyLimitMinutes.coerceIn(0L, 1440L),
                        "cooldownSeconds" to rule.cooldownSeconds.coerceIn(5L, 300L),
                        "tempBlockUntilMillis" to rule.tempBlockUntilMillis.coerceAtLeast(0L),
                        "scheduleEnabled" to rule.scheduleEnabled,
                        "scheduleStartMinute" to rule.scheduleStartMinute.coerceIn(0L, 1439L),
                        "scheduleEndMinute" to rule.scheduleEndMinute.coerceIn(0L, 1439L),
                        "scheduleDaysCsv" to rule.scheduleDaysCsv.take(30),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "packageName" to safePackage,
                        "appLabel" to safeLabel,
                        "blocked" to rule.blocked,
                        "strictMode" to rule.strictMode,
                        "studySessionBlock" to rule.studySessionBlock,
                        "dailyLimitMinutes" to rule.dailyLimitMinutes.coerceIn(0L, 1440L),
                        "cooldownSeconds" to rule.cooldownSeconds.coerceIn(5L, 300L),
                        "tempBlockUntilMillis" to rule.tempBlockUntilMillis.coerceAtLeast(0L),
                        "scheduleEnabled" to rule.scheduleEnabled,
                        "scheduleStartMinute" to rule.scheduleStartMinute.coerceIn(0L, 1439L),
                        "scheduleEndMinute" to rule.scheduleEndMinute.coerceIn(0L, 1439L),
                        "scheduleDaysCsv" to rule.scheduleDaysCsv.take(30),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAppBlockRule(ruleId: String): Result<Unit> {
        var docPath = "users/unauthenticated/app_rules/$ruleId"
        return try {
            val uid = requireUserId()
            require(ruleId.isNotBlank())
            val docRef = db.collection("users").document(uid).collection("app_rules").document(ruleId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Block & Override Event Audit Log ---

    fun observeBlockEvents(userId: String): Flow<List<BlockEventLog>> = flow {
        val path = "users/$userId/block_events"
        emitAll(
            db.collection("users").document(userId).collection("block_events")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        BlockEventLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, path, userId)
                }
        )
    }

    suspend fun logBlockEvent(
        eventType: String,
        packageName: String,
        appLabel: String,
        reason: String,
        durationMinutes: Long = 0L
    ): Result<Unit> {
        var docPath = "users/unauthenticated/block_events"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("block_events").document()
            docPath = docRef.path
            val safeType = if (eventType in listOf(
                    "BLOCK_TRIGGERED", "DEEP_LOCK_STARTED", "DEEP_LOCK_COMPLETED", "OVERRIDE_USED"
                )
            ) eventType else "BLOCK_TRIGGERED"
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "eventType" to safeType,
                    "packageName" to packageName.take(160),
                    "appLabel" to appLabel.trim().take(100).ifBlank { "System" },
                    "reason" to reason.trim().take(300),
                    "durationMinutes" to durationMinutes.coerceIn(0L, 1440L),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- NEET Chapters ---

    fun observeNeetChapters(userId: String): Flow<List<NeetChapter>> = flow {
        val path = "users/$userId/neet_chapters"
        emitAll(
            db.collection("users").document(userId).collection("neet_chapters")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        NeetChapter::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareBy({ it.subject }, { it.unitName }, { it.chapterName }))
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, path, userId)
                }
        )
    }

    suspend fun addNeetChapter(
        subject: String,
        unitName: String,
        chapterName: String,
        notes: String = ""
    ): Result<Unit> {
        var docPath = "users/unauthenticated/neet_chapters"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("neet_chapters").document()
            docPath = docRef.path
            val safeSubject = if (subject in listOf("PHYSICS", "CHEMISTRY", "BIOLOGY")) subject else "BIOLOGY"
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "subject" to safeSubject,
                    "unitName" to unitName.trim().take(100).ifBlank { "Core NCERT" },
                    "chapterName" to chapterName.trim().take(140).ifBlank { "Untitled Chapter" },
                    "status" to "NOT_STARTED",
                    "revisionCount" to 0L,
                    "confidenceLevel" to 3L,
                    "studyMinutes" to 0L,
                    "notes" to notes.trim().take(1000),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateNeetChapter(
        chapterId: String,
        status: String,
        revisionCount: Long,
        confidenceLevel: Long,
        studyMinutes: Long,
        notes: String
    ): Result<Unit> {
        var docPath = "users/unauthenticated/neet_chapters/$chapterId"
        return try {
            val uid = requireUserId()
            require(chapterId.isNotBlank())
            val docRef = db.collection("users").document(uid)
                .collection("neet_chapters").document(chapterId)
            docPath = docRef.path
            val safeStatus = if (status in listOf("NOT_STARTED", "IN_PROGRESS", "REVISED", "MASTERED")) {
                status
            } else "IN_PROGRESS"
            docRef.update(
                mapOf(
                    "status" to safeStatus,
                    "revisionCount" to revisionCount.coerceIn(0L, 100L),
                    "confidenceLevel" to confidenceLevel.coerceIn(1L, 5L),
                    "studyMinutes" to studyMinutes.coerceIn(0L, 100000L),
                    "notes" to notes.trim().take(1000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteNeetChapter(chapterId: String): Result<Unit> {
        var docPath = "users/unauthenticated/neet_chapters/$chapterId"
        return try {
            val uid = requireUserId()
            require(chapterId.isNotBlank())
            val docRef = db.collection("users").document(uid)
                .collection("neet_chapters").document(chapterId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun seedStarterNeetSyllabus(): Result<Unit> {
        var docPath = "users/unauthenticated/neet_chapters"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid/neet_chapters"
            val batch = db.batch()
            val col = db.collection("users").document(uid).collection("neet_chapters")
            NeetCurriculumTemplates.starterChapters.forEach { seed ->
                val ref = col.document()
                batch.set(
                    ref,
                    mapOf(
                        "userId" to uid,
                        "subject" to seed.subject,
                        "unitName" to seed.unit,
                        "chapterName" to seed.chapter,
                        "status" to "NOT_STARTED",
                        "revisionCount" to 0L,
                        "confidenceLevel" to 3L,
                        "studyMinutes" to 0L,
                        "notes" to "",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- Official NEET UG 2026 Syllabus Database (Non-Destructive Persistence) ---

    fun observeSyllabusProgress(userId: String): Flow<List<NeetSyllabusProgress>> = flow {
        val path = "users/$userId/syllabus_progress"
        emitAll(
            db.collection("users").document(userId).collection("syllabus_progress")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        NeetSyllabusProgress::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, path, userId)
                }
        )
    }

    suspend fun seedMissingOfficialSyllabus(existingChapterIds: Set<String>): Result<Int> {
        var docPath = "users/unauthenticated/syllabus_progress"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid/syllabus_progress"
            val col = db.collection("users").document(uid).collection("syllabus_progress")
            val missing = NeetOfficialSyllabus.allChapters.filter { it.chapterId !in existingChapterIds }
            if (missing.isEmpty()) return Result.success(0)

            var written = 0
            missing.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { chapter ->
                    val ref = col.document(chapter.chapterId)
                    batch.set(
                        ref,
                        buildInitialSyllabusPayload(
                            uid = uid,
                            chapter = chapter,
                            status = SyllabusStatus.UNEXPOSED,
                            completedTopicIds = emptyList(),
                            revisionCount = 0L,
                            notes = ""
                        )
                    )
                    written++
                }
                batch.commit().await()
            }
            Result.success(written)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertOfficialChapterProgress(
        chapter: OfficialSyllabusChapter,
        status: SyllabusStatus,
        completedTopicIds: List<String>,
        revisionCount: Long,
        notes: String
    ): Result<Unit> {
        var docPath = "users/unauthenticated/syllabus_progress/${chapter.chapterId}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("syllabus_progress").document(chapter.chapterId)
            docPath = docRef.path

            val validTopicIds = chapter.topics.map { it.topicId }.toSet()
            val sanitizedTopics = completedTopicIds
                .distinct()
                .filter { it in validTopicIds }
                .take(60)
            val safeRevisions = revisionCount.coerceIn(0L, 100L)
            val safeNotes = notes.trim().take(1000)
            val existing = docRef.get().await()

            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "officialUnit" to chapter.officialUnit.take(120),
                        "chapterName" to chapter.chapterName.take(140),
                        "status" to status.key,
                        "completedTopicIds" to sanitizedTopics,
                        "totalTopicCount" to chapter.totalTopicCount.toLong().coerceIn(1L, 60L),
                        "revisionCount" to safeRevisions,
                        "notes" to safeNotes,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    buildInitialSyllabusPayload(
                        uid = uid,
                        chapter = chapter,
                        status = status,
                        completedTopicIds = sanitizedTopics,
                        revisionCount = safeRevisions,
                        notes = safeNotes
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun bulkUpdateOfficialChapterStatus(
        chapters: List<OfficialSyllabusChapter>,
        existingProgressById: Map<String, NeetSyllabusProgress>,
        newStatus: SyllabusStatus
    ): Result<Int> {
        var docPath = "users/unauthenticated/syllabus_progress"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid/syllabus_progress"
            if (chapters.isEmpty()) return Result.success(0)

            val col = db.collection("users").document(uid).collection("syllabus_progress")
            var updatedCount = 0
            chapters.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { chapter ->
                    val existing = existingProgressById[chapter.chapterId]
                    val validTopicIds = chapter.topics.map { it.topicId }
                    val nextTopics = when (newStatus) {
                        SyllabusStatus.MASTERED -> validTopicIds
                        SyllabusStatus.UNEXPOSED -> emptyList()
                        SyllabusStatus.EXPOSED -> {
                            val current = existing?.completedTopicIds.orEmpty().filter { it in validTopicIds }
                            if (current.size == validTopicIds.size && validTopicIds.size > 1) {
                                current.dropLast(1)
                            } else {
                                current
                            }
                        }
                    }
                    val ref = col.document(chapter.chapterId)
                    if (existing != null) {
                        batch.update(
                            ref,
                            mapOf(
                                "officialUnit" to chapter.officialUnit.take(120),
                                "chapterName" to chapter.chapterName.take(140),
                                "status" to newStatus.key,
                                "completedTopicIds" to nextTopics.take(60),
                                "totalTopicCount" to chapter.totalTopicCount.toLong().coerceIn(1L, 60L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        batch.set(
                            ref,
                            buildInitialSyllabusPayload(
                                uid = uid,
                                chapter = chapter,
                                status = newStatus,
                                completedTopicIds = nextTopics,
                                revisionCount = 0L,
                                notes = ""
                            )
                        )
                    }
                    updatedCount++
                }
                batch.commit().await()
            }
            Result.success(updatedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private fun buildInitialSyllabusPayload(
        uid: String,
        chapter: OfficialSyllabusChapter,
        status: SyllabusStatus,
        completedTopicIds: List<String>,
        revisionCount: Long,
        notes: String
    ): Map<String, Any> = mapOf(
        "userId" to uid,
        "chapterId" to chapter.chapterId.take(64),
        "classLevel" to chapter.classLevel.toLong(),
        "subject" to chapter.subject.key,
        "chemistryBranch" to chapter.chemistryBranch.key,
        "officialUnit" to chapter.officialUnit.take(120),
        "chapterName" to chapter.chapterName.take(140),
        "status" to status.key,
        "completedTopicIds" to completedTopicIds.take(60),
        "totalTopicCount" to chapter.totalTopicCount.toLong().coerceIn(1L, 60L),
        "revisionCount" to revisionCount.coerceIn(0L, 100L),
        "notes" to notes.trim().take(1000),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    // --- NEET Mock Tests ---

    fun observeNeetTests(userId: String): Flow<List<NeetMockTest>> = flow {
        val path = "users/$userId/neet_tests"
        emitAll(
            db.collection("users").document(userId).collection("neet_tests")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        NeetMockTest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, path, userId)
                }
        )
    }

    suspend fun addNeetMockTest(
        testName: String,
        physicsScore: Long,
        chemistryScore: Long,
        biologyScore: Long,
        accuracyPercent: Long,
        reflection: String
    ): Result<Unit> {
        var docPath = "users/unauthenticated/neet_tests"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("neet_tests").document()
            docPath = docRef.path
            val p = physicsScore.coerceIn(-45L, 180L)
            val c = chemistryScore.coerceIn(-45L, 180L)
            val b = biologyScore.coerceIn(-90L, 360L)
            val total = (p + c + b).coerceIn(-180L, 720L)
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "testName" to testName.trim().take(120).ifBlank { "NEET Mock Test" },
                    "physicsScore" to p,
                    "chemistryScore" to c,
                    "biologyScore" to b,
                    "totalScore" to total,
                    "accuracyPercent" to accuracyPercent.coerceIn(0L, 100L),
                    "dateIso" to todayIso(),
                    "reflection" to reflection.trim().take(500),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteNeetMockTest(testId: String): Result<Unit> {
        var docPath = "users/unauthenticated/neet_tests/$testId"
        return try {
            val uid = requireUserId()
            require(testId.isNotBlank())
            val docRef = db.collection("users").document(uid).collection("neet_tests").document(testId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Manual Usage Logs (Clearly separated from live device UsageStatsManager data) ---

    fun observeManualUsageLogs(userId: String): Flow<List<ManualUsageLog>> = flow {
        val path = "users/$userId/manual_usage_logs"
        emitAll(
            db.collection("users").document(userId).collection("manual_usage_logs")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ManualUsageLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, path, userId)
                }
        )
    }

    suspend fun addManualUsageLog(
        appLabel: String,
        minutesSpent: Long,
        note: String
    ): Result<Unit> {
        var docPath = "users/unauthenticated/manual_usage_logs"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("manual_usage_logs").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "appLabel" to appLabel.trim().take(100).ifBlank { "Manual Entry" },
                    "minutesSpent" to minutesSpent.coerceIn(1L, 1440L),
                    "dateIso" to todayIso(),
                    "note" to note.trim().take(200),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- Synchronized Device Daily Telemetry (Deterministic YYYY-MM-DD doc ID) ---

    fun observeDeviceDailyTelemetry(userId: String): Flow<List<DeviceDailyTelemetry>> = flow {
        val path = "users/$userId/device_daily_telemetry"
        emitAll(
            db.collection("users").document(userId).collection("device_daily_telemetry")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DeviceDailyTelemetry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.dateIso }
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, path, userId)
                }
        )
    }

    suspend fun upsertDeviceDailyTelemetry(
        dateIso: String,
        timeZoneId: String,
        totalScreenTimeMs: Long,
        unlockCount: Long,
        screenOnCount: Long,
        screenOffCount: Long,
        pickupEstimateCount: Long,
        appLaunchCount: Long,
        totalNotificationCount: Long,
        topAppsSummary: String,
        topNotifAppsSummary: String
    ): Result<Unit> {
        var docPath = "users/unauthenticated/device_daily_telemetry/$dateIso"
        return try {
            val uid = requireUserId()
            require(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(dateIso)) {
                "Invalid dateIso format: $dateIso"
            }
            val docRef = db.collection("users").document(uid)
                .collection("device_daily_telemetry").document(dateIso)
            docPath = docRef.path

            val safeTz = timeZoneId.trim().take(80).ifBlank { "UTC" }
            val safeScreenMs = totalScreenTimeMs.coerceIn(0L, 86_400_000L)
            val safeUnlocks = unlockCount.coerceIn(0L, 50_000L)
            val safeScreenOn = screenOnCount.coerceIn(0L, 50_000L)
            val safeScreenOff = screenOffCount.coerceIn(0L, 50_000L)
            val safePickups = pickupEstimateCount.coerceIn(0L, 50_000L)
            val safeLaunches = appLaunchCount.coerceIn(0L, 100_000L)
            val safeNotifs = totalNotificationCount.coerceIn(0L, 100_000L)
            val safeTopApps = topAppsSummary.trim().take(500)
            val safeTopNotifs = topNotifAppsSummary.trim().take(500)

            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "timeZoneId" to safeTz,
                        "totalScreenTimeMs" to safeScreenMs,
                        "unlockCount" to safeUnlocks,
                        "screenOnCount" to safeScreenOn,
                        "screenOffCount" to safeScreenOff,
                        "pickupEstimateCount" to safePickups,
                        "appLaunchCount" to safeLaunches,
                        "totalNotificationCount" to safeNotifs,
                        "topAppsSummary" to safeTopApps,
                        "topNotifAppsSummary" to safeTopNotifs,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "dateIso" to dateIso,
                        "timeZoneId" to safeTz,
                        "totalScreenTimeMs" to safeScreenMs,
                        "unlockCount" to safeUnlocks,
                        "screenOnCount" to safeScreenOn,
                        "screenOffCount" to safeScreenOff,
                        "pickupEstimateCount" to safePickups,
                        "appLaunchCount" to safeLaunches,
                        "totalNotificationCount" to safeNotifs,
                        "topAppsSummary" to safeTopApps,
                        "topNotifAppsSummary" to safeTopNotifs,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private fun handleStreamError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        uid: String
    ): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }
}
