package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.RegenerationAiService
import com.example.analytics.ActiveTimerSession
import com.example.analytics.AdvancedAnalyticsEngine
import com.example.analytics.AdvancedAnalyticsSnapshot
import com.example.analytics.AnalyticsDateRange
import com.example.analytics.CompletedTimerResult
import com.example.analytics.FocusTimerEngine
import com.example.analytics.PauseIntervalCodec
import com.example.analytics.StudyDayClock
import com.example.analytics.SubjectStudyFormatters
import com.example.focus.AndroidFocusClock
import com.example.focus.FocusClock
import com.example.focus.FocusSessionForegroundService
import com.example.blocker.BlockerActivityEntry
import com.example.blocker.BlockerActivityMerger
import com.example.blocker.BlockerDiagnosticSnapshot
import com.example.blocker.BlockerEnforcementStatus
import com.example.blocker.BlockerPolicyEvaluator
import com.example.blocker.BlockerPolicyStore
import com.example.blocker.BlockerRuntimeState
import com.example.blocker.BlockerStatusEvaluator
import com.example.blocker.BlockingAnalyticsCalculator
import com.example.blocker.BlockingAnalyticsSummary
import com.example.data.AiCoachMessage
import com.example.data.AppBlockRule
import com.example.data.AppUsageCategory
import com.example.data.BlockEventLog
import com.example.data.DailyHabit
import com.example.data.DeepLockLocalState
import com.example.data.DeviceUsageSnapshot
import com.example.data.FocusPreset
import com.example.data.FocusSession
import com.example.data.FocusTimerUiState
import com.example.data.LocalDisciplinePlannerStore
import com.example.data.ManualUsageLog
import com.example.data.NeetChapter
import com.example.data.NeetMockTest
import com.example.data.NeetSyllabusProgress
import com.example.data.RegenerationRepository
import com.example.data.ScheduledStudySession
import com.example.data.StudySubject
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.syllabus.NeetOfficialSyllabus
import com.example.data.syllabus.OfficialSyllabusChapter
import com.example.data.syllabus.SyllabusStatus
import com.example.device.DailyDisciplineScoreCalculator
import com.example.device.DailyDisciplineScoreResult
import com.example.device.DeviceConnectionStatus
import com.example.device.DeviceTelemetryManager
import com.example.device.DeviceTelemetryOverview
import com.example.device.UsageStatsEngine
import com.example.device.formatDurationShort
import com.example.device.formatMinutesShort
import com.example.device.local.BlockerLocalDao
import com.example.device.local.FocusLocalDao
import com.example.device.local.LocalAppBlockRuleEntity
import com.example.device.local.LocalBlockAuditEntity
import com.example.device.local.LocalBlockingSessionEntity
import com.example.device.local.LocalFocusSessionEntity
import com.example.device.local.SyncStatusCode
import com.example.device.sync.TelemetryWorkScheduler
import com.example.ui.components.FocusCompletionSigilEvent
import com.example.widget.WidgetRefreshCoordinator
import com.example.widget.WidgetSnapshotStore
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

private const val TAG = "RegenerationVM"
private const val STOP_TIMEOUT_MS = 5000L

sealed interface AiBriefState {
    data object Idle : AiBriefState
    data object Loading : AiBriefState
    data class Streaming(val text: String) : AiBriefState
    data class Success(val text: String) : AiBriefState
    data class Error(val message: String) : AiBriefState
}

class RegenerationViewModel(
    private val appContext: Context,
    private val repository: RegenerationRepository,
    private val aiService: RegenerationAiService,
    private val policyStore: BlockerPolicyStore,
    private val telemetryManager: DeviceTelemetryManager,
    private val blockerDao: BlockerLocalDao,
    private val focusDao: FocusLocalDao,
    private val plannerStore: LocalDisciplinePlannerStore,
    val currentUserId: String,
    val userDisplayName: String,
    val userEmail: String,
    private val focusClock: FocusClock = AndroidFocusClock(appContext)
) : ViewModel() {

    private fun <T> Flow<T>.toUiState(label: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Stream error ($label)", root)
                emit(UiState.Error(root.message ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val profileState: StateFlow<UiState<UserProfile?>> =
        repository.observeProfile(currentUserId).toUiState("profile")

    val focusSessionsState: StateFlow<UiState<List<FocusSession>>> =
        repository.observeFocusSessions(currentUserId).toUiState("focus sessions")

    private val localFocusSessionsState: StateFlow<List<LocalFocusSessionEntity>> =
        focusDao.observeSessionsForUser(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    /**
     * Authoritative offline-first focus session stream merging Room + Firestore without duplicates.
     */
    val effectiveFocusSessions: StateFlow<List<FocusSession>> =
        combine(focusSessionsState, localFocusSessionsState) { cloudUi, localEntities ->
            val cloudList = (cloudUi as? UiState.Success)?.data.orEmpty()
            val localList = localEntities.map { it.toDomainSession() }
            mergeFocusSessions(cloudList, localList)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val appRulesState: StateFlow<UiState<List<AppBlockRule>>> =
        repository.observeAppRules(currentUserId).toUiState("app rules")

    val blockEventsState: StateFlow<UiState<List<BlockEventLog>>> =
        repository.observeBlockEvents(currentUserId).toUiState("block history")

    val neetChaptersState: StateFlow<UiState<List<NeetChapter>>> =
        repository.observeNeetChapters(currentUserId).toUiState("NEET chapters")

    val syllabusProgressState: StateFlow<UiState<List<NeetSyllabusProgress>>> =
        repository.observeSyllabusProgress(currentUserId).toUiState("NEET 2026 syllabus")

    private val _syllabusSyncBusy = MutableStateFlow(false)
    val syllabusSyncBusy: StateFlow<Boolean> = _syllabusSyncBusy.asStateFlow()
    private var officialSyllabusAutoSeeded = false

    val neetTestsState: StateFlow<UiState<List<NeetMockTest>>> =
        repository.observeNeetTests(currentUserId).toUiState("NEET mock tests")

    val manualUsageState: StateFlow<UiState<List<ManualUsageLog>>> =
        repository.observeManualUsageLogs(currentUserId).toUiState("manual logs")

    // Device telemetry (strictly real Android UsageStatsManager + Room + NotificationListenerService)
    private val _deviceUsage = MutableStateFlow(DeviceUsageSnapshot())
    val deviceUsage: StateFlow<DeviceUsageSnapshot> = _deviceUsage.asStateFlow()

    private val _accessibilityEnabled = MutableStateFlow(UsageStatsEngine.isAccessibilityServiceEnabled(appContext))
    val accessibilityEnabled: StateFlow<Boolean> = _accessibilityEnabled.asStateFlow()

    private val _batteryOptimizationIgnored = MutableStateFlow(UsageStatsEngine.isIgnoringBatteryOptimizations(appContext))
    val batteryOptimizationIgnored: StateFlow<Boolean> = _batteryOptimizationIgnored.asStateFlow()

    private val _postNotificationsGranted = MutableStateFlow(UsageStatsEngine.hasPostNotificationsPermission(appContext))
    val postNotificationsGranted: StateFlow<Boolean> = _postNotificationsGranted.asStateFlow()

    private val _blockerClockPulse = MutableStateFlow(System.currentTimeMillis())

    private val _currentStudyDayIso = MutableStateFlow(StudyDayClock.todayStudyIso())
    val currentStudyDayIso: StateFlow<String> = _currentStudyDayIso.asStateFlow()

    private val _notificationAccessEnabled = MutableStateFlow(false)
    val notificationAccessEnabled: StateFlow<Boolean> = _notificationAccessEnabled.asStateFlow()

    private val _telemetrySyncBusy = MutableStateFlow(false)
    val telemetrySyncBusy: StateFlow<Boolean> = _telemetrySyncBusy.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val deviceTelemetryOverview: StateFlow<DeviceTelemetryOverview> =
        _currentStudyDayIso
            .flatMapLatest { dayIso ->
                telemetryManager.observeTodayOverview(
                    todayIso = dayIso,
                    weekStartIso = StudyDayClock.studyDateIsoOffset(-6)
                )
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = DeviceTelemetryOverview()
            )

    private val _deviceConnectionStatus = MutableStateFlow(DeviceConnectionStatus())
    val deviceConnectionStatus: StateFlow<DeviceConnectionStatus> = _deviceConnectionStatus.asStateFlow()

    val dailyDisciplineScore: StateFlow<DailyDisciplineScoreResult> =
        combine(
            combine(profileState, effectiveFocusSessions, blockEventsState) { p, s, e -> Triple(p, s, e) },
            combine(deviceUsage, deviceTelemetryOverview, notificationAccessEnabled) { u, o, n -> Triple(u, o, n) },
            _currentStudyDayIso
        ) { (profUi, sessions, evUi), (usage, overview, hasNotif), today ->
            val profile = (profUi as? UiState.Success)?.data
            val events = (evUi as? UiState.Success)?.data.orEmpty()
            val todayFocusMin = sessions
                .filter { it.dateIso == today && it.isCompletedForAnalytics() }
                .sumOf { it.effectiveActiveMinutes() }
            val todayStartMs = UsageStatsEngine.startOfDayMillis(0)
            val todayOverrides = events.count {
                it.eventType == "OVERRIDE_USED" &&
                    ((it.createdAt?.seconds ?: 0L) * 1000L) >= todayStartMs
            }

            val mergedScreenMs = maxOf(usage.todayTotalMs, overview.totalTodayScreenTimeMs)
            val mergedUnlocks = maxOf(usage.todayUnlockCount, overview.todayUnlockCount)
            val mergedPickups = maxOf(usage.todayPickupEstimateCount, overview.todayPickupEstimateCount)

            DailyDisciplineScoreCalculator.calculate(
                hasUsageAccess = usage.hasPermission,
                hasNotificationAccess = hasNotif,
                todayScreenTimeMs = mergedScreenMs,
                dailyScreenLimitMinutes = profile?.dailyScreenLimitMinutes ?: 120L,
                todayFocusMinutes = todayFocusMin,
                dailyFocusTargetMinutes = profile?.dailyFocusTargetMinutes ?: 240L,
                todayUnlockCount = mergedUnlocks,
                todayPickupCount = mergedPickups,
                todayNotificationCount = overview.totalTodayNotifications,
                todayOverridesCount = todayOverrides
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = DailyDisciplineScoreCalculator.calculate(
                hasUsageAccess = false,
                hasNotificationAccess = false,
                todayScreenTimeMs = 0L,
                dailyScreenLimitMinutes = 120L,
                todayFocusMinutes = 0L,
                dailyFocusTargetMinutes = 240L,
                todayUnlockCount = 0,
                todayPickupCount = 0,
                todayNotificationCount = 0,
                todayOverridesCount = 0
            )
        )

    // Focus Timer (timestamp-backed & Room-persisted)
    private val _focusTimer = MutableStateFlow(FocusTimerUiState())
    val focusTimer: StateFlow<FocusTimerUiState> = _focusTimer.asStateFlow()
    private val _focusCompletionSigil = MutableStateFlow<FocusCompletionSigilEvent?>(null)
    val focusCompletionSigil: StateFlow<FocusCompletionSigilEvent?> = _focusCompletionSigil.asStateFlow()
    private var activeTimerSession: ActiveTimerSession? = null
    private var focusTickerJob: Job? = null
    private var completingSessionId: String? = null

    fun dismissFocusCompletionSigil() {
        _focusCompletionSigil.value = null
    }

    // Deep Lock & Strict Mode
    private val _deepLock = MutableStateFlow(policyStore.readDeepLockState())
    val deepLock: StateFlow<DeepLockLocalState> = _deepLock.asStateFlow()
    private val _deepLockRemainingSec = MutableStateFlow(0L)
    val deepLockRemainingSec: StateFlow<Long> = _deepLockRemainingSec.asStateFlow()
    private var deepLockTickerJob: Job? = null

    private val _globalStrictMode = MutableStateFlow(policyStore.isGlobalStrictMode())
    val globalStrictMode: StateFlow<Boolean> = _globalStrictMode.asStateFlow()

    // Local Room persistence streams for App Blocker (offline-resilient rules, sessions & audit analytics)
    private val localRulesState: StateFlow<List<LocalAppBlockRuleEntity>?> =
        blockerDao.observeAllRules()
            .map<List<LocalAppBlockRuleEntity>, List<LocalAppBlockRuleEntity>?> { it }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val localBlockingSessionsState: StateFlow<List<LocalBlockingSessionEntity>> =
        blockerDao.observeBlockingSessions()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val localBlockAuditEvents: StateFlow<List<LocalBlockAuditEntity>> =
        blockerDao.observeAuditEvents()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val _blockerActionBusy = MutableStateFlow<String?>(null)
    val blockerActionBusy: StateFlow<String?> = _blockerActionBusy.asStateFlow()

    val blockerActivityHistory: StateFlow<List<BlockerActivityEntry>> =
        combine(localBlockAuditEvents, localBlockingSessionsState, blockEventsState) { lAudit, lSess, cUi ->
            val cloud = (cUi as? UiState.Success)?.data.orEmpty()
            BlockerActivityMerger.merge(
                localAuditEvents = lAudit,
                localSessions = lSess,
                cloudEvents = cloud
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private var lastPermissionFailureAuditMs: Long = 0L

    val effectiveAppRules: StateFlow<List<AppBlockRule>> =
        combine(appRulesState, localRulesState) { cloudState, localEntities ->
            if (localEntities == null && cloudState !is UiState.Success) {
                return@combine policyStore.readAppRules()
            }
            val cloudList = (cloudState as? UiState.Success)?.data.orEmpty()
            val cloudByPkg = cloudList.associateBy { it.packageName }
            val localByPkg = localEntities.orEmpty().associateBy { it.packageName }
            val allPkgs = LinkedHashSet<String>().apply {
                addAll(localByPkg.keys)
                addAll(cloudByPkg.keys)
            }
            allPkgs.mapNotNull { pkg ->
                val local = localByPkg[pkg]
                val cloud = cloudByPkg[pkg]
                when {
                    local != null && cloud != null -> {
                        val cloudUpdatedMs = (cloud.updatedAt?.seconds ?: 0L) * 1000L
                        // Prefer newer local Room edit so slow/offline Firestore snapshots never wipe local toggles
                        if (local.updatedAtMs >= cloudUpdatedMs) local.toDomainRule(currentUserId) else cloud
                    }
                    local != null -> local.toDomainRule(currentUserId)
                    else -> cloud
                }
            }.sortedBy { it.appLabel.lowercase() }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), policyStore.readAppRules())

    val blockerDiagnostics: StateFlow<BlockerDiagnosticSnapshot> =
        combine(
            combine(
                accessibilityEnabled,
                batteryOptimizationIgnored,
                postNotificationsGranted,
                BlockerRuntimeState.telemetry
            ) { a11y, batt, notif, live -> Quad(a11y, batt, notif, live) },
            combine(
                effectiveAppRules,
                deepLock,
                focusTimer,
                globalStrictMode
            ) { rules, dl, ft, strict -> Quad(rules, dl, ft, strict) },
            _blockerClockPulse
        ) { (a11y, batt, notif, live), (rules, dl, ft, strict), pulseMs ->
            val nowMs = maxOf(System.currentTimeMillis(), pulseMs)
            val lastCheckMs = maxOf(live.lastEnforcementCheckMs, policyStore.getLastEnforcementCheckMs())
            val lastCheckedPkg = live.lastCheckedPackage.ifBlank { policyStore.getLastCheckedPackage() }
            val lastBlockedPkg = live.lastBlockedPackage.ifBlank { policyStore.getLastBlockedPackage() }
            val lastBlockedAtMs = maxOf(live.lastBlockedAtMs, policyStore.getLastBlockedAtMs())
            BlockerStatusEvaluator.evaluate(
                accessibilityPermissionGranted = a11y,
                nativeServiceConnected = live.serviceConnected,
                batteryOptimizationIgnored = batt,
                notificationPermissionGranted = notif,
                rules = rules,
                deepLock = dl,
                focusSessionActive = ft.running && !ft.paused && !ft.onBreak && ft.blockAppsDuringSession,
                globalStrictMode = strict,
                nowMillis = nowMs,
                lastEnforcementCheckMs = lastCheckMs,
                lastCheckedPackage = lastCheckedPkg,
                lastBlockedPackage = lastBlockedPkg,
                lastBlockedAtMs = lastBlockedAtMs,
                serviceConnectedAtMs = live.connectedAtMs
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = BlockerDiagnosticSnapshot()
        )

    val blockingAnalytics: StateFlow<BlockingAnalyticsSummary> =
        combine(
            combine(effectiveAppRules, deepLock, focusTimer, globalStrictMode) { rules, dl, ft, strict ->
                Quad(rules, dl, ft, strict)
            },
            combine(localBlockingSessionsState, localBlockAuditEvents, blockEventsState, effectiveFocusSessions) { lSess, lAudit, cEvents, fSess ->
                Quad(lSess, lAudit, cEvents, fSess)
            },
            combine(_blockerClockPulse, _currentStudyDayIso) { pulse, dayIso -> pulse to dayIso }
        ) { (rules, dl, ft, strict), (lSess, lAudit, cEventsUi, focusSessions), (_, dayIso) ->
            val cloudEvents = (cEventsUi as? UiState.Success)?.data.orEmpty()
            BlockingAnalyticsCalculator.calculate(
                rules = rules,
                deepLock = dl,
                focusSessionActive = ft.running && !ft.paused && !ft.onBreak,
                focusTaskTitle = ft.taskTitle,
                focusRemainingSeconds = ft.remainingSeconds,
                focusElapsedSeconds = ft.elapsedFocusSeconds,
                focusBlockAppsEnabled = ft.blockAppsDuringSession,
                globalStrictMode = strict,
                localSessions = lSess,
                localAuditEvents = lAudit,
                cloudEvents = cloudEvents,
                focusSessions = focusSessions,
                todayIso = dayIso,
                todayStartMs = UsageStatsEngine.startOfDayMillis(0),
                nowMillis = System.currentTimeMillis(),
                localOverrideAttemptsFloor = policyStore.getLocalOverrideAttemptsCount()
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = BlockingAnalyticsSummary()
        )

    // Local Habits, Study Schedule & App Usage Category Overrides (Zero schema migrations)
    val dailyHabits: StateFlow<List<DailyHabit>> = plannerStore.habits
    val scheduledSessions: StateFlow<List<ScheduledStudySession>> = plannerStore.scheduledSessions
    val appCategoryOverrides: StateFlow<Map<String, AppUsageCategory>> = plannerStore.categoryOverrides

    private val _analyticsDateRange = MutableStateFlow(AnalyticsDateRange.SEVEN_DAYS)
    val analyticsDateRange: StateFlow<AnalyticsDateRange> = _analyticsDateRange.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val roomDailyUsage30d = _currentStudyDayIso
        .flatMapLatest { telemetryManager.observeRecentDailyUsage(daysBack = 30) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val advancedAnalytics: StateFlow<AdvancedAnalyticsSnapshot> =
        combine(
            combine(
                analyticsDateRange,
                profileState,
                deviceUsage,
                deviceTelemetryOverview
            ) { r, p, u, o -> Quad(r, p, u, o) },
            combine(
                roomDailyUsage30d,
                notificationAccessEnabled,
                effectiveFocusSessions,
                syllabusProgressState
            ) { hist, notif, fSess, syl -> Quad(hist, notif, fSess, syl) },
            combine(
                neetTestsState,
                effectiveAppRules,
                blockEventsState,
                blockingAnalytics
            ) { tests, rules, bEv, bAna -> Quad(tests, rules, bEv, bAna) },
            combine(
                dailyDisciplineScore,
                dailyHabits,
                appCategoryOverrides
            ) { score, hab, cat -> Triple(score, hab, cat) }
        ) { q1, q2, q3, t4 ->
            AdvancedAnalyticsEngine.compute(
                range = q1.first,
                profile = (q1.second as? UiState.Success)?.data,
                deviceUsage = q1.third,
                telemetryOverview = q1.fourth,
                roomDailyUsageHistory = q2.first,
                hasNotificationAccess = q2.second,
                focusSessions = q2.third,
                syllabusProgress = (q2.fourth as? UiState.Success)?.data.orEmpty(),
                mockTests = (q3.first as? UiState.Success)?.data.orEmpty(),
                appRules = q3.second,
                blockEvents = (q3.third as? UiState.Success)?.data.orEmpty(),
                blockingAnalytics = q3.fourth,
                dailyDisciplineScore = t4.first,
                habits = t4.second,
                categoryOverrides = t4.third
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = AdvancedAnalyticsEngine.compute(
                range = AnalyticsDateRange.SEVEN_DAYS,
                profile = null,
                deviceUsage = DeviceUsageSnapshot(),
                telemetryOverview = DeviceTelemetryOverview(),
                roomDailyUsageHistory = emptyList(),
                hasNotificationAccess = false,
                focusSessions = emptyList(),
                syllabusProgress = emptyList(),
                mockTests = emptyList(),
                appRules = emptyList(),
                blockEvents = emptyList(),
                blockingAnalytics = BlockingAnalyticsSummary(),
                dailyDisciplineScore = dailyDisciplineScore.value,
                habits = plannerStore.habits.value,
                categoryOverrides = plannerStore.categoryOverrides.value
            )
        )

    // AI Daily Brief & AI NEET Coach
    private val _aiBriefState = MutableStateFlow<AiBriefState>(AiBriefState.Idle)
    val aiBriefState: StateFlow<AiBriefState> = _aiBriefState.asStateFlow()

    private val _coachMessages = MutableStateFlow<List<AiCoachMessage>>(emptyList())
    val coachMessages: StateFlow<List<AiCoachMessage>> = _coachMessages.asStateFlow()

    private val _coachError = MutableStateFlow<String?>(null)
    val coachError: StateFlow<String?> = _coachError.asStateFlow()

    private val _coachBusy = MutableStateFlow(false)
    val coachBusy: StateFlow<Boolean> = _coachBusy.asStateFlow()

    private val chatHistory = mutableListOf<Content>()

    // Global feedback banner
    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(userDisplayName.ifBlank { "Scholar" })
            flushPendingAuditEvents()
        }
        // Keep native PolicyStore synchronized once Room or Cloud rules have actually loaded (never overwrite with initial empty sentinel)
        viewModelScope.launch {
            combine(appRulesState, localRulesState, effectiveAppRules) { cloudState, localEntities, mergedRules ->
                Triple(cloudState, localEntities, mergedRules)
            }.collect { (cloudState, localEntities, mergedRules) ->
                if (localEntities != null || cloudState is UiState.Success) {
                    withContext(Dispatchers.IO) {
                        policyStore.syncAppRules(mergedRules)
                    }
                    BlockerRuntimeState.requestImmediateForegroundCheck()
                }
            }
        }
        // Mirror cloud rules into Room only when cloud has entries missing or newer than local Room
        viewModelScope.launch {
            appRulesState.collect { state ->
                if (state is UiState.Success && state.data.isNotEmpty()) {
                    withContext(Dispatchers.IO) {
                        runCatching {
                            val localByPkg = blockerDao.getAllRules().associateBy { it.packageName }
                            val toUpsert = state.data.filter { cloud ->
                                val local = localByPkg[cloud.packageName]
                                val cloudUpdatedMs = (cloud.updatedAt?.seconds ?: 0L) * 1000L
                                local == null || cloudUpdatedMs > local.updatedAtMs
                            }.map { LocalAppBlockRuleEntity.fromDomainRule(it) }
                            if (toUpsert.isNotEmpty()) {
                                blockerDao.upsertRules(toUpsert)
                            }
                        }
                    }
                }
            }
        }
        // Low-overhead 30s pulse so scheduled block statuses and 03:00 AM study-day rollovers transition cleanly while app is open
        viewModelScope.launch {
            while (true) {
                delay(30_000L)
                val latestStudyDay = StudyDayClock.todayStudyIso()
                if (_currentStudyDayIso.value != latestStudyDay) {
                    _currentStudyDayIso.value = latestStudyDay
                    WidgetRefreshCoordinator.refreshAllWidgetsAsync(appContext)
                }
                _blockerClockPulse.value = System.currentTimeMillis()
                _accessibilityEnabled.value = UsageStatsEngine.isAccessibilityServiceEnabled(appContext)
                _batteryOptimizationIgnored.value = UsageStatsEngine.isIgnoringBatteryOptimizations(appContext)
                _postNotificationsGranted.value = UsageStatsEngine.hasPostNotificationsPermission(appContext)
            }
        }
        // Populate missing official NEET UG 2026 syllabus chapters in Firestore without overwriting existing progress
        viewModelScope.launch {
            syllabusProgressState.collect { state ->
                if (state is UiState.Success && !officialSyllabusAutoSeeded) {
                    officialSyllabusAutoSeeded = true
                    val existingIds = state.data.map { it.chapterId.ifBlank { it.id } }.toSet()
                    val missingCount = NeetOfficialSyllabus.allChapters.count { it.chapterId !in existingIds }
                    if (missingCount > 0) {
                        _syllabusSyncBusy.value = true
                        val res = repository.seedMissingOfficialSyllabus(existingIds)
                        _syllabusSyncBusy.value = false
                        if (res.isSuccess && (res.getOrNull() ?: 0) > 0) {
                            val stats = NeetOfficialSyllabus.stats()
                            _statusMessage.value =
                                "Official NEET UG 2026 database populated (${stats.chapterCount} chapters, ${stats.topicCount} topics, ${stats.subtopicCount} subtopics)."
                        }
                    }
                }
            }
        }
        // Mirror Firestore focus sessions into Room for offline availability & instant charts
        viewModelScope.launch {
            focusSessionsState.collect { state ->
                if (state is UiState.Success && state.data.isNotEmpty()) {
                    withContext(Dispatchers.IO) {
                        runCatching {
                            val existingLocal = focusDao.getSessionsForUser(currentUserId).associateBy { it.id }
                            val toCache = state.data.mapNotNull { cloud ->
                                if (cloud.id.isBlank()) return@mapNotNull null
                                val local = existingLocal[cloud.id]
                                // Never overwrite a locally terminal session with a stale ACTIVE/PAUSED cloud doc
                                if (local != null &&
                                    local.toDomainSession().isTerminalStatus() &&
                                    !cloud.isTerminalStatus()
                                ) {
                                    null
                                } else {
                                    LocalFocusSessionEntity.fromDomainSession(cloud)
                                }
                            }
                            if (toCache.isNotEmpty()) {
                                focusDao.upsertSessions(toCache)
                                WidgetRefreshCoordinator.refreshAllWidgetsAsync(appContext)
                            }
                        }
                    }
                }
            }
        }
        // Keep home-screen widgets synchronized with user profile, discipline score & focus records
        viewModelScope.launch {
            val widgetStore = WidgetSnapshotStore(appContext)
            combine(profileState, dailyDisciplineScore, effectiveFocusSessions) { pUi, disc, _ ->
                Triple(pUi, disc, System.currentTimeMillis())
            }.collect { (pUi, disc, _) ->
                val prof = (pUi as? UiState.Success)?.data
                widgetStore.saveUserMetadata(
                    userId = currentUserId,
                    displayName = prof?.displayName?.ifBlank { null } ?: userDisplayName,
                    dailyFocusTargetMinutes = prof?.dailyFocusTargetMinutes ?: 240L,
                    profileStreakDays = (prof?.currentStreakDays ?: 0L).toInt(),
                    disciplineScore = disc.score ?: 0
                )
                WidgetRefreshCoordinator.refreshAllWidgetsAsync(appContext)
            }
        }
        // Keep DeviceConnectionStatus reactive to local Room sync state updates
        viewModelScope.launch {
            deviceTelemetryOverview.collect { overview ->
                _deviceConnectionStatus.value = telemetryManager.inspectConnectionStatus(overview.syncState)
            }
        }
        // Observe Room active_focus_timer_state so notification actions (Pause/Resume/Finish) or service
        // restarts stay instantaneously synchronized with UI without duplicate timers.
        viewModelScope.launch {
            focusDao.observeActiveTimer().collect { entity ->
                if (entity == null) {
                    val prev = activeTimerSession
                    if (prev != null) {
                        focusTickerJob?.cancel()
                        activeTimerSession = null
                        resetTimerUiPreservingSelection(prev)
                    }
                } else if (entity.userId.isBlank() || entity.userId == currentUserId) {
                    val restored = ActiveTimerSession.fromEntityOrNull(entity)
                    if (restored != null && restored != activeTimerSession) {
                        activeTimerSession = restored
                        reconcileActiveFocusTimer()
                    }
                }
            }
        }
        // Restore any active or paused focus timer accurately from monotonic clock + Room
        viewModelScope.launch {
            restoreActiveFocusTimerFromRoom()
        }
        startDeepLockTickerIfActive()
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    // --- Analytics & Local Habit / Study Schedule Actions ---

    fun setAnalyticsDateRange(range: AnalyticsDateRange) {
        _analyticsDateRange.value = range
    }

    fun toggleHabitToday(habitId: String) {
        plannerStore.toggleHabitForDate(habitId, UsageStatsEngine.todayIso())
    }

    fun addCustomHabit(title: String, category: String = "Discipline") {
        if (title.isBlank()) return
        plannerStore.addHabit(title, category)
        _statusMessage.value = "Habit added to Today's Habits."
    }

    fun deleteHabit(habitId: String) {
        plannerStore.deleteHabit(habitId)
    }

    fun addScheduledSession(
        title: String,
        subjectTag: String,
        startMinuteOfDay: Int,
        durationMinutes: Int,
        autoBlockApps: Boolean = true
    ) {
        plannerStore.addScheduledSession(
            title = title,
            subjectTag = subjectTag,
            startMinuteOfDay = startMinuteOfDay,
            durationMinutes = durationMinutes,
            autoBlockApps = autoBlockApps
        )
        _statusMessage.value = "Study session scheduled."
    }

    fun deleteScheduledSession(sessionId: String) {
        plannerStore.deleteScheduledSession(sessionId)
    }

    fun launchScheduledSession(session: ScheduledStudySession) {
        startProtectedNeetStudySession(
            chapterTitle = session.title,
            subjectTag = session.subjectTag,
            durationMinutes = session.durationMinutes
        )
    }

    fun cycleAppUsageCategory(packageName: String, currentCategory: AppUsageCategory) {
        val next = currentCategory.next()
        plannerStore.setAppCategoryOverride(packageName, next)
        _statusMessage.value = "Classified as ${next.label} for Screen Time Analytics."
    }

    fun refreshDeviceTelemetry(context: Context) {
        viewModelScope.launch {
            val appCtx = context.applicationContext
            val capture = withContext(Dispatchers.IO) {
                telemetryManager.captureLocalTelemetry(daysBack = 7)
            }
            val snapshot = withContext(Dispatchers.IO) {
                UsageStatsEngine.collectSnapshot(appCtx)
            }
            val a11yEnabled = withContext(Dispatchers.IO) {
                UsageStatsEngine.isAccessibilityServiceEnabled(appCtx)
            }
            val batteryUnrestricted = withContext(Dispatchers.IO) {
                UsageStatsEngine.isIgnoringBatteryOptimizations(appCtx)
            }
            val postNotifGranted = withContext(Dispatchers.IO) {
                UsageStatsEngine.hasPostNotificationsPermission(appCtx)
            }
            val notifEnabled = withContext(Dispatchers.IO) {
                UsageStatsEngine.isNotificationListenerEnabled(appCtx)
            }
            _currentStudyDayIso.value = StudyDayClock.todayStudyIso()
            _deviceUsage.value = snapshot
            _accessibilityEnabled.value = a11yEnabled
            _batteryOptimizationIgnored.value = batteryUnrestricted
            _postNotificationsGranted.value = postNotifGranted
            _notificationAccessEnabled.value = notifEnabled
            _blockerClockPulse.value = System.currentTimeMillis()
            _deviceConnectionStatus.value = telemetryManager.inspectConnectionStatus(
                deviceTelemetryOverview.value.syncState
            )
            _deepLock.value = policyStore.readDeepLockState()
            startDeepLockTickerIfActive()
            flushPendingAuditEvents()

            if (capture.pendingDirtyDays > 0) {
                TelemetryWorkScheduler.enqueueCloudSyncWhenConnected(appCtx)
            }
        }
    }

    fun refreshBlockerPermissionsNow(
        context: Context = appContext,
        announceResult: Boolean = false
    ) {
        if (announceResult && _blockerActionBusy.value == "verify_status") return
        val appCtx = context.applicationContext
        viewModelScope.launch {
            if (announceResult) _blockerActionBusy.value = "verify_status"
            try {
                val prevA11y = _accessibilityEnabled.value
                val nextA11y = withContext(Dispatchers.IO) {
                    UsageStatsEngine.isAccessibilityServiceEnabled(appCtx)
                }
                val nextBatt = withContext(Dispatchers.IO) {
                    UsageStatsEngine.isIgnoringBatteryOptimizations(appCtx)
                }
                val nextNotif = withContext(Dispatchers.IO) {
                    UsageStatsEngine.hasPostNotificationsPermission(appCtx)
                }
                _accessibilityEnabled.value = nextA11y
                _batteryOptimizationIgnored.value = nextBatt
                _postNotificationsGranted.value = nextNotif
                _deepLock.value = policyStore.readDeepLockState()
                val now = System.currentTimeMillis()
                _blockerClockPulse.value = now

                val hasConfiguredProtection = _deepLock.value.active || effectiveAppRules.value.any {
                    it.blocked || it.scheduleEnabled || it.dailyLimitMinutes > 0L || it.tempBlockUntilMillis > now
                }
                val serviceConnected = BlockerRuntimeState.isServiceConnected()

                // Record genuine permission revocation or service unavailability in local Room activity log (throttled)
                if (hasConfiguredProtection && (now - lastPermissionFailureAuditMs) > 60_000L) {
                    if (prevA11y && !nextA11y) {
                        lastPermissionFailureAuditMs = now
                        insertLocalAudit(
                            eventType = "PERMISSION_REVOKED",
                            packageName = appCtx.packageName,
                            appLabel = "Accessibility Permission Revoked",
                            reason = "Android Accessibility permission was disabled while protection rules were configured."
                        )
                    } else if (nextA11y && !serviceConnected) {
                        lastPermissionFailureAuditMs = now
                        insertLocalAudit(
                            eventType = "SERVICE_DISCONNECTED",
                            packageName = appCtx.packageName,
                            appLabel = "Native Service Disconnected",
                            reason = "Accessibility permission is ON, but Android stopped the native enforcement service."
                        )
                    }
                }

                if (announceResult) {
                    val diag = blockerDiagnostics.value
                    _statusMessage.value = when (diag.status) {
                        BlockerEnforcementStatus.ACTIVE ->
                            "Verified: Enforcement ACTIVE (${diag.activeRulesCount} active rule(s))."
                        BlockerEnforcementStatus.SCHEDULED ->
                            "Verified: Service connected, ${diag.scheduledRulesCount} schedule/limit rule(s) armed."
                        BlockerEnforcementStatus.INACTIVE ->
                            "Verified: Service connected, no apps currently selected for blocking."
                        BlockerEnforcementStatus.PERMISSION_REQUIRED ->
                            "Permission required: Enable REGENERATION in Android Accessibility Settings to enforce blocking."
                        BlockerEnforcementStatus.SERVICE_UNAVAILABLE ->
                            "Service unavailable: Re-toggle REGENERATION in Accessibility Settings and unrestrict battery."
                    }
                }
            } finally {
                if (announceResult) _blockerActionBusy.value = null
            }
        }
    }

    private fun insertLocalAudit(
        eventType: String,
        packageName: String,
        appLabel: String,
        reason: String,
        durationMinutes: Long = 0L
    ) {
        val now = System.currentTimeMillis()
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                blockerDao.insertAuditEvent(
                    LocalBlockAuditEntity(
                        id = UUID.randomUUID().toString(),
                        eventType = eventType,
                        packageName = packageName,
                        appLabel = appLabel,
                        reason = reason,
                        durationMinutes = durationMinutes,
                        dateIso = UsageStatsEngine.todayIso(),
                        timestampMs = now
                    )
                )
            }
        }
    }

    fun syncDeviceTelemetryNow(context: Context) {
        if (_telemetrySyncBusy.value) return
        viewModelScope.launch {
            val appCtx = context.applicationContext
            _telemetrySyncBusy.value = true
            try {
                val capture = withContext(Dispatchers.IO) {
                    telemetryManager.captureLocalTelemetry(daysBack = 7)
                }
                val snapshot = withContext(Dispatchers.IO) {
                    UsageStatsEngine.collectSnapshot(appCtx)
                }
                _deviceUsage.value = snapshot
                _accessibilityEnabled.value = UsageStatsEngine.isAccessibilityServiceEnabled(appCtx)
                _batteryOptimizationIgnored.value = UsageStatsEngine.isIgnoringBatteryOptimizations(appCtx)
                _postNotificationsGranted.value = UsageStatsEngine.hasPostNotificationsPermission(appCtx)
                _notificationAccessEnabled.value = UsageStatsEngine.isNotificationListenerEnabled(appCtx)
                _blockerClockPulse.value = System.currentTimeMillis()

                if (!capture.hasUsagePermission && capture.pendingDirtyDays == 0) {
                    _statusMessage.value = "Grant Android Usage Access to collect and sync real device telemetry."
                } else {
                    val syncOutcome = withContext(Dispatchers.IO) {
                        telemetryManager.syncPendingDaysToCloud(repository)
                    }
                    _statusMessage.value = when (syncOutcome.statusCode) {
                        SyncStatusCode.SYNCED ->
                            if (syncOutcome.syncedDays > 0) "Synced ${syncOutcome.syncedDays} day(s) of real device telemetry to cloud."
                            else "Device telemetry is up to date."
                        SyncStatusCode.LOCAL_ONLY_OFFLINE -> {
                            TelemetryWorkScheduler.enqueueCloudSyncWhenConnected(appCtx)
                            "Offline — saved locally in Room; will sync automatically when connected."
                        }
                        SyncStatusCode.LOCAL_ONLY_SIGNED_OUT ->
                            "Saved locally in Room. Sign in with Google for cloud sync."
                        else ->
                            syncOutcome.errorMessage.ifBlank { "Saved locally; cloud sync will retry automatically." }
                    }
                }
                _deviceConnectionStatus.value = telemetryManager.inspectConnectionStatus(
                    deviceTelemetryOverview.value.syncState
                )
            } finally {
                _telemetrySyncBusy.value = false
            }
        }
    }

    private suspend fun flushPendingAuditEvents() {
        val pending = policyStore.drainPendingAuditEvents()
        for (ev in pending) {
            repository.logBlockEvent(
                eventType = ev.eventType,
                packageName = ev.packageName,
                appLabel = ev.appLabel,
                reason = ev.reason,
                durationMinutes = ev.durationMinutes
            )
        }
    }

    // --- Timestamp-Accurate Subject-Wise Focus Timer Controls ---

    private fun mergeFocusSessions(
        cloud: List<FocusSession>,
        local: List<FocusSession>
    ): List<FocusSession> {
        val merged = LinkedHashMap<String, FocusSession>()
        fun pickBetter(a: FocusSession, b: FocusSession): FocusSession {
            val aTerm = a.isTerminalStatus()
            val bTerm = b.isTerminalStatus()
            return when {
                aTerm && !bTerm -> a
                bTerm && !aTerm -> b
                b.effectiveActiveSeconds() > a.effectiveActiveSeconds() -> b
                a.effectiveActiveSeconds() > b.effectiveActiveSeconds() -> a
                b.endedAtMillis > a.endedAtMillis -> b
                else -> a
            }
        }
        for (s in local) {
            if (s.id.isNotBlank()) merged[s.id] = s
        }
        for (s in cloud) {
            if (s.id.isBlank()) continue
            val existing = merged[s.id]
            merged[s.id] = if (existing == null) s else pickBetter(existing, s)
        }
        return merged.values.sortedByDescending { s ->
            when {
                s.startedAtMillis > 0L -> s.startedAtMillis
                s.endedAtMillis > 0L -> s.endedAtMillis
                else -> (s.createdAt?.seconds ?: 0L) * 1000L
            }
        }
    }

    private suspend fun restoreActiveFocusTimerFromRoom() {
        val entity = withContext(Dispatchers.IO) {
            runCatching { focusDao.getActiveTimer() }.getOrNull()
        } ?: return
        if (entity.userId.isNotBlank() && entity.userId != currentUserId) return
        val restored = ActiveTimerSession.fromEntityOrNull(entity) ?: return
        activeTimerSession = restored
        reconcileActiveFocusTimer()
    }

    /**
     * Reconciles any active or paused focus timer against SystemClock.elapsedRealtime() + Room.
     * Safe to invoke on ON_RESUME, process restart, or screen switches — never duplicates or resets.
     */
    fun reconcileActiveFocusTimer() {
        val session = activeTimerSession ?: return
        val nowWall = focusClock.wallTimeMs()
        val nowElapsed = focusClock.elapsedRealtimeMs()
        val bootCount = focusClock.bootCount()
        val snap = FocusTimerEngine.snapshot(
            session = session,
            nowWallMs = nowWall,
            nowElapsedMs = nowElapsed,
            currentBootCount = bootCount
        )

        if (snap.rebootDetected) {
            viewModelScope.launch {
                handleRebootInterruptedSession(session, nowWall)
            }
            return
        }

        if (session.onBreak) {
            if (snap.breakFinished) {
                viewModelScope.launch { clearActiveTimerAndResetUi(message = "Break finished. Ready for your next focus block.") }
            } else {
                publishTimerUi(session, snap)
                FocusSessionForegroundService.syncWithActiveState(appContext)
                launchFocusTicker()
            }
            return
        }

        if (!session.paused && snap.targetReached) {
            viewModelScope.launch {
                completeActiveTimerAtTarget(session, nowWall, nowElapsed, bootCount)
            }
            return
        }

        if (session.blockAppsDuringSession && !session.paused) {
            policyStore.setFocusSessionActive(true, session.taskTitle, remainingMillis = snap.remainingMs)
            BlockerRuntimeState.requestImmediateForegroundCheck()
        }
        publishTimerUi(session, snap)
        FocusSessionForegroundService.syncWithActiveState(appContext)
        launchFocusTicker()
    }

    private suspend fun handleRebootInterruptedSession(session: ActiveTimerSession, nowWall: Long) {
        focusTickerJob?.cancel()
        activeTimerSession = null
        policyStore.setFocusSessionActive(false, "")
        FocusSessionForegroundService.stop(appContext)

        if (session.onBreak) {
            withContext(Dispatchers.IO) { runCatching { focusDao.clearActiveTimer() } }
            resetTimerUiPreservingSelection(session)
            return
        }

        val interrupted = FocusTimerEngine.markInterruptedForRecovery(session, nowWall)
        resetTimerUiPreservingSelection(session)
        persistCompletedResult(interrupted, session.blockAppsDuringSession, clearActiveTimer = true)
        val preserved = SubjectStudyFormatters.formatDuration(interrupted.activeDurationSeconds)
        _statusMessage.value =
            "Device rebooted during ${session.subject.displayName} focus. Preserved $preserved as Interrupted for recovery."
    }

    private fun publishTimerUi(session: ActiveTimerSession, snap: com.example.analytics.TimerSnapshot) {
        val preset = FocusPreset.entries.firstOrNull { it.id == session.presetType } ?: FocusPreset.FOCUS_50
        val next = FocusTimerUiState(
            running = true,
            paused = session.paused,
            onBreak = session.onBreak,
            activeSessionId = session.sessionId,
            preset = preset,
            taskTitle = session.taskTitle,
            selectedSubject = session.subject,
            subjectTag = session.subject.key,
            selectedChapterId = session.chapterId.ifBlank { null },
            selectedChapterName = session.chapterName,
            plannedMinutes = session.plannedMinutes,
            breakMinutes = session.breakMinutes,
            remainingSeconds = snap.remainingSeconds,
            elapsedFocusSeconds = snap.activeElapsedSeconds,
            pausedSeconds = snap.pauseElapsedSeconds,
            sessionStartTimestampMs = session.sessionStartTimestampMs,
            interruptions = session.interruptionsCount,
            blockAppsDuringSession = session.blockAppsDuringSession
        )
        if (_focusTimer.value != next) {
            _focusTimer.value = next
        }
    }

    fun selectFocusPreset(preset: FocusPreset) {
        if (_focusTimer.value.running) return
        _focusTimer.update {
            it.copy(
                preset = preset,
                plannedMinutes = preset.focusMin,
                breakMinutes = preset.breakMin,
                remainingSeconds = preset.focusMin * 60,
                onBreak = false
            )
        }
    }

    fun updateCustomFocusConfig(focusMinutes: Int, breakMinutes: Int) {
        if (_focusTimer.value.running) return
        val f = focusMinutes.coerceIn(1, 360)
        val b = breakMinutes.coerceIn(0, 60)
        _focusTimer.update {
            it.copy(
                preset = FocusPreset.CUSTOM,
                plannedMinutes = f,
                breakMinutes = b,
                remainingSeconds = f * 60,
                onBreak = false
            )
        }
    }

    fun selectFocusSubject(subject: StudySubject) {
        if (_focusTimer.value.running) return
        _focusTimer.update { current ->
            val keepChapter = current.selectedChapterId != null && current.selectedSubject == subject
            current.copy(
                selectedSubject = subject,
                subjectTag = subject.key,
                selectedChapterId = if (keepChapter) current.selectedChapterId else null,
                selectedChapterName = if (keepChapter) current.selectedChapterName else ""
            )
        }
    }

    fun selectFocusChapter(chapter: OfficialSyllabusChapter?) {
        if (_focusTimer.value.running) return
        _focusTimer.update { current ->
            if (chapter == null) {
                current.copy(selectedChapterId = null, selectedChapterName = "")
            } else {
                val chapterSubject = StudySubject.fromKeyOrNull(chapter.subject.key) ?: current.selectedSubject
                val nextTitle = if (current.taskTitle.isBlank() || current.taskTitle == current.selectedChapterName) {
                    chapter.chapterName.take(120)
                } else current.taskTitle
                current.copy(
                    selectedSubject = chapterSubject,
                    subjectTag = chapterSubject?.key.orEmpty(),
                    selectedChapterId = chapter.chapterId,
                    selectedChapterName = chapter.chapterName,
                    taskTitle = nextTitle
                )
            }
        }
    }

    fun updateFocusTaskTitle(taskTitle: String) {
        _focusTimer.update { it.copy(taskTitle = taskTitle.take(120)) }
    }

    fun updateFocusTaskAndSubject(taskTitle: String, subjectTag: String) {
        val resolved = StudySubject.fromKeyOrNull(subjectTag)
        _focusTimer.update { current ->
            val changedSubject = resolved != null && resolved != current.selectedSubject
            current.copy(
                taskTitle = taskTitle.take(120),
                selectedSubject = resolved ?: current.selectedSubject,
                subjectTag = resolved?.key ?: current.subjectTag,
                selectedChapterId = if (changedSubject) null else current.selectedChapterId,
                selectedChapterName = if (changedSubject) "" else current.selectedChapterName
            )
        }
    }

    fun toggleBlockDuringFocus(enabled: Boolean) {
        _focusTimer.update { it.copy(blockAppsDuringSession = enabled) }
        val active = activeTimerSession ?: return
        if (active.blockAppsDuringSession == enabled) return
        val nowWall = focusClock.wallTimeMs()
        val nowElapsed = focusClock.elapsedRealtimeMs()
        val updated = active.copy(blockAppsDuringSession = enabled)
        activeTimerSession = updated
        val snap = FocusTimerEngine.snapshot(
            session = updated,
            nowWallMs = nowWall,
            nowElapsedMs = nowElapsed,
            currentBootCount = focusClock.bootCount()
        )
        val shouldShieldNow = enabled && !updated.paused && !updated.onBreak
        policyStore.setFocusSessionActive(
            active = shouldShieldNow,
            taskTitle = if (shouldShieldNow) updated.taskTitle else "",
            remainingMillis = if (shouldShieldNow) snap.remainingMs else 0L
        )
        if (shouldShieldNow) {
            BlockerRuntimeState.requestImmediateForegroundCheck()
        }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { focusDao.upsertActiveTimer(updated.toEntity(nowWallMs = nowWall, nowElapsedMs = nowElapsed)) }
        }
    }

    fun startFocusSession() {
        val current = _focusTimer.value
        if (current.running || activeTimerSession != null) return
        val subject = current.selectedSubject ?: StudySubject.fromKeyOrNull(current.subjectTag)
        if (subject == null) {
            _statusMessage.value = "Select Physics, Chemistry, Botany, or Zoology before starting Focus Mode."
            return
        }

        val nowWall = focusClock.wallTimeMs()
        val nowElapsed = focusClock.elapsedRealtimeMs()
        val bootCount = focusClock.bootCount()
        val sessionId = UUID.randomUUID().toString()
        val today = UsageStatsEngine.todayIso()
        val session = FocusTimerEngine.start(
            sessionId = sessionId,
            userId = currentUserId,
            subject = subject,
            chapterId = current.selectedChapterId.orEmpty(),
            chapterName = current.selectedChapterName,
            taskTitle = current.taskTitle,
            preset = current.preset,
            plannedMinutes = current.plannedMinutes,
            breakMinutes = current.breakMinutes,
            blockAppsDuringSession = current.blockAppsDuringSession,
            dateIso = today,
            nowWallMs = nowWall,
            nowElapsedMs = nowElapsed,
            bootCount = bootCount
        )

        val snap = FocusTimerEngine.snapshot(
            session = session,
            nowWallMs = nowWall,
            nowElapsedMs = nowElapsed,
            currentBootCount = bootCount
        )
        activeTimerSession = session
        if (session.blockAppsDuringSession) {
            policyStore.setFocusSessionActive(
                active = true,
                taskTitle = session.taskTitle,
                remainingMillis = snap.remainingMs,
                resetInterruptions = true
            )
            BlockerRuntimeState.requestImmediateForegroundCheck()
        }
        publishTimerUi(session, snap)
        launchFocusTicker()

        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    focusDao.upsertActiveTimer(session.toEntity(nowWallMs = nowWall, nowElapsedMs = nowElapsed))
                    focusDao.upsertSession(
                        LocalFocusSessionEntity(
                            id = session.sessionId,
                            userId = currentUserId,
                            taskTitle = session.taskTitle,
                            presetType = session.presetType,
                            subjectTag = session.subject.key,
                            chapterId = session.chapterId,
                            chapterName = session.chapterName,
                            plannedMinutes = session.plannedMinutes.toLong(),
                            actualMinutes = 0L,
                            breakMinutes = session.breakMinutes.toLong(),
                            interruptionsCount = 0L,
                            startedAtMillis = session.sessionStartTimestampMs,
                            endedAtMillis = 0L,
                            activeDurationSeconds = 0L,
                            pauseDurationSeconds = 0L,
                            status = FocusSession.STATUS_ACTIVE,
                            dateIso = session.dateIso,
                            updatedAtMillis = nowWall,
                            completedEarly = false,
                            pauseResumeIntervalsJson = "[]",
                            needsRecovery = false
                        )
                    )
                }
            }
            // Start/sync native Foreground Service & home widgets after Room row is committed
            FocusSessionForegroundService.syncWithActiveState(appContext)
            WidgetRefreshCoordinator.refreshAllWidgetsAsync(appContext)

            val createResult = repository.createFocusSession(
                taskTitle = session.taskTitle,
                presetType = session.presetType,
                subjectTag = session.subject.key,
                plannedMinutes = session.plannedMinutes.toLong(),
                breakMinutes = session.breakMinutes.toLong(),
                sessionId = session.sessionId,
                chapterId = session.chapterId,
                chapterName = session.chapterName,
                startedAtMillis = session.sessionStartTimestampMs,
                dateIso = session.dateIso
            )
            if (createResult.isFailure) {
                Log.w(TAG, "Cloud sync deferred for focus session ${session.sessionId}: ${createResult.exceptionOrNull()?.message}")
            }
        }
    }

    /**
     * Launches a NEET study session directly from NEET Library / Study Planner with
     * strict 4-subject classification and automatic study-time app blocking.
     */
    fun startProtectedNeetStudySession(
        chapterTitle: String,
        subjectTag: String,
        durationMinutes: Int = 50,
        chapterId: String? = null,
        chapterName: String? = null
    ) {
        if (_focusTimer.value.running || activeTimerSession != null) {
            _statusMessage.value = "A study focus session is already active."
            return
        }
        val resolvedSubject = StudySubject.fromKeyOrNull(subjectTag)
        if (resolvedSubject == null) {
            _statusMessage.value = "Choose Physics, Chemistry, Botany, or Zoology in Focus Mode to start."
            return
        }
        val safeDuration = durationMinutes.coerceIn(5, 180)
        val safeTitle = chapterTitle.trim().ifBlank { "${resolvedSubject.displayName} Protected Study" }

        val existingRules = effectiveAppRules.value
        val hasAnyStudyBlocked = existingRules.any { it.studySessionBlock }
        val distractors = if (!hasAnyStudyBlocked) {
            _deviceUsage.value.installedApps.filter { it.isCommonDistraction }
        } else {
            emptyList()
        }

        _focusTimer.update {
            it.copy(
                preset = when (safeDuration) {
                    25 -> FocusPreset.POMODORO_25
                    50 -> FocusPreset.FOCUS_50
                    90 -> FocusPreset.DEEP_90
                    else -> FocusPreset.CUSTOM
                },
                taskTitle = safeTitle.take(120),
                selectedSubject = resolvedSubject,
                subjectTag = resolvedSubject.key,
                selectedChapterId = chapterId?.take(64),
                selectedChapterName = chapterName.orEmpty().take(140),
                plannedMinutes = safeDuration,
                breakMinutes = if (safeDuration >= 50) 10 else 5,
                remainingSeconds = safeDuration * 60,
                onBreak = false,
                blockAppsDuringSession = true
            )
        }

        if (distractors.isNotEmpty()) {
            val defaultCooldown = (profileState.value as? UiState.Success)?.data?.defaultCooldownSeconds ?: 30L
            val existingByPkg = existingRules.associateBy { it.packageName }
            val updatedStudyRules = distractors.map { app ->
                val base = existingByPkg[app.packageName] ?: AppBlockRule(
                    packageName = app.packageName,
                    appLabel = app.appLabel,
                    cooldownSeconds = defaultCooldown
                )
                base.copy(appLabel = app.appLabel, studySessionBlock = true)
            }
            // Write into fast PolicyStore immediately so Study Shield covers distractors before launch
            val mergedPreview = existingRules.associateBy { it.packageName }.toMutableMap()
            updatedStudyRules.forEach { mergedPreview[it.packageName] = it }
            policyStore.syncAppRules(mergedPreview.values.sortedBy { it.appLabel.lowercase() })
            viewModelScope.launch {
                applyStudySessionBlockRules(
                    packagesWithLabels = distractors.map { it.packageName to it.appLabel },
                    enabled = true,
                    silent = true
                )
            }
        }

        startFocusSession()
        val studyCount = if (distractors.isNotEmpty()) distractors.size else existingRules.count { it.studySessionBlock }
        _statusMessage.value = "${resolvedSubject.displayName} Focus Shield active (${safeDuration}m) • $studyCount apps restricted."
    }

    /**
     * UI display refresher ONLY — never increments counters. Every frame computes exact elapsed
     * and remaining durations directly from SystemClock.elapsedRealtime() monotonic anchors.
     */
    private fun launchFocusTicker() {
        focusTickerJob?.cancel()
        focusTickerJob = viewModelScope.launch {
            while (activeTimerSession != null) {
                delay(500L)
                val session = activeTimerSession ?: break
                val nowWall = focusClock.wallTimeMs()
                val nowElapsed = focusClock.elapsedRealtimeMs()
                val bootCount = focusClock.bootCount()
                val nativeInterruptions = if (session.blockAppsDuringSession && !session.paused && !session.onBreak) {
                    policyStore.getFocusSessionInterruptions()
                } else 0
                val updatedSession = if (nativeInterruptions > session.interruptionsCount) {
                    session.copy(interruptionsCount = nativeInterruptions).also { activeTimerSession = it }
                } else session

                val snap = FocusTimerEngine.snapshot(
                    session = updatedSession,
                    nowWallMs = nowWall,
                    nowElapsedMs = nowElapsed,
                    currentBootCount = bootCount
                )
                if (snap.rebootDetected) {
                    handleRebootInterruptedSession(updatedSession, nowWall)
                    break
                } else if (updatedSession.onBreak) {
                    if (snap.breakFinished) {
                        clearActiveTimerAndResetUi(message = "Break finished. Ready for your next focus block.")
                        break
                    } else {
                        publishTimerUi(updatedSession, snap)
                    }
                } else if (!updatedSession.paused && snap.targetReached) {
                    completeActiveTimerAtTarget(updatedSession, nowWall, nowElapsed, bootCount)
                    if (activeTimerSession == null) break
                } else {
                    publishTimerUi(updatedSession, snap)
                }
            }
        }
    }

    fun togglePauseFocus() {
        val session = activeTimerSession ?: return
        if (session.onBreak) return
        val nowWall = focusClock.wallTimeMs()
        val nowElapsed = focusClock.elapsedRealtimeMs()
        val bootCount = focusClock.bootCount()
        val updated = if (session.paused) {
            FocusTimerEngine.resume(session, nowWallMs = nowWall, nowElapsedMs = nowElapsed)
        } else {
            FocusTimerEngine.pause(session, nowWallMs = nowWall, nowElapsedMs = nowElapsed)
        }
        activeTimerSession = updated
        val snap = FocusTimerEngine.snapshot(
            session = updated,
            nowWallMs = nowWall,
            nowElapsedMs = nowElapsed,
            currentBootCount = bootCount
        )
        publishTimerUi(updated, snap)

        if (updated.blockAppsDuringSession) {
            policyStore.setFocusSessionActive(
                active = !updated.paused,
                taskTitle = if (updated.paused) "" else updated.taskTitle,
                remainingMillis = if (updated.paused) 0L else snap.remainingMs
            )
            if (!updated.paused) {
                BlockerRuntimeState.requestImmediateForegroundCheck()
            }
        }

        val checkpointStatus = if (updated.paused) FocusSession.STATUS_PAUSED else FocusSession.STATUS_ACTIVE
        val activeSec = snap.activeElapsedSeconds.toLong()
        val pauseSec = snap.pauseElapsedSeconds.toLong()
        val intervalsJson = PauseIntervalCodec.encode(updated.pauseIntervals)
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    focusDao.upsertActiveTimer(updated.toEntity(nowWallMs = nowWall, nowElapsedMs = nowElapsed))
                    focusDao.upsertSession(
                        LocalFocusSessionEntity(
                            id = updated.sessionId,
                            userId = currentUserId,
                            taskTitle = updated.taskTitle,
                            presetType = updated.presetType,
                            subjectTag = updated.subject.key,
                            chapterId = updated.chapterId,
                            chapterName = updated.chapterName,
                            plannedMinutes = updated.plannedMinutes.toLong(),
                            actualMinutes = activeSec / 60L,
                            breakMinutes = updated.breakMinutes.toLong(),
                            interruptionsCount = updated.interruptionsCount.toLong(),
                            startedAtMillis = updated.sessionStartTimestampMs,
                            endedAtMillis = 0L,
                            activeDurationSeconds = activeSec,
                            pauseDurationSeconds = pauseSec,
                            status = checkpointStatus,
                            dateIso = updated.dateIso,
                            updatedAtMillis = nowWall,
                            completedEarly = false,
                            pauseResumeIntervalsJson = intervalsJson,
                            needsRecovery = false
                        )
                    )
                }
            }
            FocusSessionForegroundService.syncWithActiveState(appContext)
            WidgetRefreshCoordinator.refreshAllWidgetsAsync(appContext)
            repository.updateFocusSessionCheckpoint(
                sessionId = updated.sessionId,
                status = checkpointStatus,
                actualMinutes = activeSec / 60L,
                activeDurationSeconds = activeSec,
                pauseDurationSeconds = pauseSec,
                interruptionsCount = updated.interruptionsCount.toLong(),
                pauseResumeIntervalsJson = intervalsJson
            )
        }
    }

    /**
     * Switches subjects mid-session: closes and saves the current subject session cleanly
     * with its exact active & pause durations (marking COMPLETED_EARLY if finished before target),
     * then starts a fresh monotonic-clock session for [newSubject].
     */
    fun switchActiveFocusSubject(
        newSubject: StudySubject,
        newChapter: OfficialSyllabusChapter? = null
    ) {
        val current = activeTimerSession ?: return
        if (current.onBreak) {
            _statusMessage.value = "Wait for your break to end or stop break before switching subjects."
            return
        }
        val nextChapterId = newChapter?.chapterId.orEmpty()
        val nextChapterName = newChapter?.chapterName.orEmpty()
        if (current.subject == newSubject && current.chapterId == nextChapterId) {
            _statusMessage.value = "Already studying ${newSubject.displayName}."
            return
        }

        val nowWall = focusClock.wallTimeMs()
        val nowElapsed = focusClock.elapsedRealtimeMs()
        val bootCount = focusClock.bootCount()
        val newSessionId = UUID.randomUUID().toString()
        val nextTitle = if (nextChapterName.isNotBlank()) nextChapterName else "${newSubject.displayName} Focus Session"
        val (finishedPrevious, startedNext) = FocusTimerEngine.switchSubject(
            currentSession = current,
            newSessionId = newSessionId,
            newSubject = newSubject,
            newChapterId = nextChapterId,
            newChapterName = nextChapterName,
            newTaskTitle = nextTitle,
            newDateIso = UsageStatsEngine.todayIso(),
            nowWallMs = nowWall,
            nowElapsedMs = nowElapsed,
            bootCount = bootCount
        )

        val nextSnap = FocusTimerEngine.snapshot(
            startedNext,
            nowWallMs = nowWall,
            nowElapsedMs = nowElapsed,
            currentBootCount = bootCount
        )
        activeTimerSession = startedNext
        if (startedNext.blockAppsDuringSession) {
            policyStore.setFocusSessionActive(
                active = true,
                taskTitle = startedNext.taskTitle,
                remainingMillis = nextSnap.remainingMs,
                resetInterruptions = true
            )
            BlockerRuntimeState.requestImmediateForegroundCheck()
        }
        publishTimerUi(startedNext, nextSnap)
        launchFocusTicker()

        viewModelScope.launch {
            persistCompletedResult(finishedPrevious, startedNext.blockAppsDuringSession, clearActiveTimer = false)
            withContext(Dispatchers.IO) {
                runCatching {
                    focusDao.upsertActiveTimer(startedNext.toEntity(nowWallMs = nowWall, nowElapsedMs = nowElapsed))
                    focusDao.upsertSession(
                        LocalFocusSessionEntity(
                            id = startedNext.sessionId,
                            userId = currentUserId,
                            taskTitle = startedNext.taskTitle,
                            presetType = startedNext.presetType,
                            subjectTag = startedNext.subject.key,
                            chapterId = startedNext.chapterId,
                            chapterName = startedNext.chapterName,
                            plannedMinutes = startedNext.plannedMinutes.toLong(),
                            actualMinutes = 0L,
                            breakMinutes = startedNext.breakMinutes.toLong(),
                            interruptionsCount = 0L,
                            startedAtMillis = startedNext.sessionStartTimestampMs,
                            endedAtMillis = 0L,
                            activeDurationSeconds = 0L,
                            pauseDurationSeconds = 0L,
                            status = FocusSession.STATUS_ACTIVE,
                            dateIso = startedNext.dateIso,
                            updatedAtMillis = nowWall,
                            completedEarly = false,
                            pauseResumeIntervalsJson = "[]",
                            needsRecovery = false
                        )
                    )
                }
            }
            FocusSessionForegroundService.syncWithActiveState(appContext)
            WidgetRefreshCoordinator.refreshAllWidgetsAsync(appContext)
            repository.createFocusSession(
                taskTitle = startedNext.taskTitle,
                presetType = startedNext.presetType,
                subjectTag = startedNext.subject.key,
                plannedMinutes = startedNext.plannedMinutes.toLong(),
                breakMinutes = startedNext.breakMinutes.toLong(),
                sessionId = startedNext.sessionId,
                chapterId = startedNext.chapterId,
                chapterName = startedNext.chapterName,
                startedAtMillis = startedNext.sessionStartTimestampMs,
                dateIso = startedNext.dateIso
            )
        }

        val prevLabel = SubjectStudyFormatters.formatDuration(finishedPrevious.activeDurationSeconds)
        _statusMessage.value = "Saved ${finishedPrevious.subject.displayName} ($prevLabel) and started ${newSubject.displayName}."
    }

    fun recordFocusInterruption() {
        val session = activeTimerSession ?: return
        if (session.onBreak) return
        val updated = FocusTimerEngine.recordInterruption(session)
        activeTimerSession = updated
        val nowWall = focusClock.wallTimeMs()
        val nowElapsed = focusClock.elapsedRealtimeMs()
        publishTimerUi(
            updated,
            FocusTimerEngine.snapshot(updated, nowWallMs = nowWall, nowElapsedMs = nowElapsed, currentBootCount = focusClock.bootCount())
        )
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { focusDao.upsertActiveTimer(updated.toEntity(nowWallMs = nowWall, nowElapsedMs = nowElapsed)) }
        }
    }

    fun stopFocusSession(markCompletedEarly: Boolean) {
        val session = activeTimerSession
        focusTickerJob?.cancel()
        policyStore.setFocusSessionActive(false, "")
        FocusSessionForegroundService.stop(appContext)

        if (session == null || session.onBreak) {
            viewModelScope.launch {
                clearActiveTimerAndResetUi(message = "Study session ended. Normal app access restored.")
            }
            return
        }

        val nowWall = focusClock.wallTimeMs()
        val nowElapsed = focusClock.elapsedRealtimeMs()
        val bootCount = focusClock.bootCount()
        val nativeInterruptions = if (session.blockAppsDuringSession) {
            policyStore.getFocusSessionInterruptions()
        } else 0
        val reconciled = session.copy(
            interruptionsCount = maxOf(session.interruptionsCount, nativeInterruptions)
        )
        val result = FocusTimerEngine.finish(
            session = reconciled,
            completed = markCompletedEarly,
            nowWallMs = nowWall,
            nowElapsedMs = nowElapsed,
            capAtPlanned = false,
            currentBootCount = bootCount
        )

        activeTimerSession = null
        resetTimerUiPreservingSelection(reconciled)

        viewModelScope.launch {
            persistCompletedResult(result, reconciled.blockAppsDuringSession, clearActiveTimer = true)
        }

        val activeStr = SubjectStudyFormatters.formatDuration(result.activeDurationSeconds)
        _statusMessage.value = when {
            result.needsRecovery ->
                "Clock reset detected. Preserved $activeStr for ${result.subject.displayName} as Interrupted."
            result.completed && result.completedEarly ->
                "Saved $activeStr (${result.plannedMinutes}m target) for ${result.subject.displayName}. Normal app access restored."
            result.completed ->
                "Logged $activeStr for ${result.subject.displayName}. Normal app access restored."
            else ->
                "Study session discarded. Normal app access restored."
        }
    }

    private suspend fun completeActiveTimerAtTarget(
        session: ActiveTimerSession,
        nowWall: Long,
        nowElapsed: Long,
        bootCount: Int
    ) {
        if (completingSessionId == session.sessionId) return
        completingSessionId = session.sessionId
        try {
            val nativeInterruptions = if (session.blockAppsDuringSession) {
                policyStore.getFocusSessionInterruptions()
            } else 0
            val reconciled = session.copy(
                interruptionsCount = maxOf(session.interruptionsCount, nativeInterruptions)
            )
            val result = FocusTimerEngine.finish(
                session = reconciled,
                completed = true,
                nowWallMs = nowWall,
                nowElapsedMs = nowElapsed,
                capAtPlanned = true,
                currentBootCount = bootCount
            )
            policyStore.setFocusSessionActive(false, "")
            val hasBreak = reconciled.breakMinutes > 0
            val savedFirstTime = persistCompletedResult(result, reconciled.blockAppsDuringSession, clearActiveTimer = !hasBreak)

            // Emit the celebratory geometric sigil strictly for natural completion saved idempotently
            if (savedFirstTime && result.completed && !result.completedEarly && !result.needsRecovery) {
                _focusCompletionSigil.value = FocusCompletionSigilEvent(
                    sessionId = result.sessionId,
                    subject = result.subject,
                    chapterName = reconciled.chapterName,
                    recordedDurationSeconds = result.activeDurationSeconds,
                    plannedMinutes = result.plannedMinutes,
                    completedAtMs = result.endedAtMillis
                )
            }

            val activeStr = SubjectStudyFormatters.formatDuration(result.activeDurationSeconds)
            if (hasBreak) {
                val breakSession = FocusTimerEngine.enterBreak(
                    session = reconciled,
                    nowWallMs = nowWall,
                    nowElapsedMs = nowElapsed
                )
                activeTimerSession = breakSession
                withContext(Dispatchers.IO) {
                    runCatching {
                        focusDao.upsertActiveTimer(breakSession.toEntity(nowWallMs = nowWall, nowElapsedMs = nowElapsed))
                    }
                }
                FocusSessionForegroundService.syncWithActiveState(appContext)
                publishTimerUi(
                    breakSession,
                    FocusTimerEngine.snapshot(breakSession, nowWallMs = nowWall, nowElapsedMs = nowElapsed, currentBootCount = bootCount)
                )
                _statusMessage.value = "${result.subject.displayName} complete ($activeStr). Normal app access restored for break."
            } else {
                clearActiveTimerAndResetUi(
                    preserveFrom = reconciled,
                    message = "${result.subject.displayName} session completed ($activeStr) and logged."
                )
            }
        } finally {
            if (completingSessionId == session.sessionId) {
                completingSessionId = null
            }
        }
    }

    private suspend fun clearActiveTimerAndResetUi(
        preserveFrom: ActiveTimerSession? = activeTimerSession,
        message: String? = null
    ) {
        focusTickerJob?.cancel()
        activeTimerSession = null
        policyStore.setFocusSessionActive(false, "")
        FocusSessionForegroundService.stop(appContext)
        withContext(Dispatchers.IO) {
            runCatching { focusDao.clearActiveTimer() }
        }
        resetTimerUiPreservingSelection(preserveFrom)
        if (!message.isNullOrBlank()) {
            _statusMessage.value = message
        }
    }

    private fun resetTimerUiPreservingSelection(from: ActiveTimerSession?) {
        val current = _focusTimer.value
        val planned = from?.plannedMinutes ?: current.plannedMinutes
        val breakMin = from?.breakMinutes ?: current.breakMinutes
        val subject = from?.subject ?: current.selectedSubject
        _focusTimer.value = current.copy(
            running = false,
            paused = false,
            onBreak = false,
            activeSessionId = null,
            selectedSubject = subject,
            subjectTag = subject?.key.orEmpty(),
            plannedMinutes = planned,
            breakMinutes = breakMin,
            remainingSeconds = planned * 60,
            elapsedFocusSeconds = 0,
            pausedSeconds = 0,
            sessionStartTimestampMs = 0L,
            interruptions = 0
        )
    }

    private suspend fun persistCompletedResult(
        result: CompletedTimerResult,
        wasBlockingApps: Boolean,
        clearActiveTimer: Boolean = true
    ): Boolean {
        val domainSession = result.toDomainSession()
        val savedFirstTime = withContext(Dispatchers.IO) {
            runCatching {
                focusDao.finalizeSessionIdempotently(
                    session = LocalFocusSessionEntity.fromDomainSession(domainSession, result.endedAtMillis),
                    clearActiveTimerIfMatches = clearActiveTimer
                )
            }.getOrDefault(true)
        }
        if (!savedFirstTime) {
            return false
        }
        WidgetRefreshCoordinator.refreshAllWidgetsAsync(appContext)
        if (wasBlockingApps && result.actualMinutes >= 1L) {
            recordLocalBlockingSession(
                sessionType = "STUDY_BLOCK",
                label = result.taskTitle,
                startedAtMs = result.startedAtMillis,
                durationMinutes = result.actualMinutes,
                targetAppsCount = effectiveAppRules.value.count { it.studySessionBlock },
                strictMode = _globalStrictMode.value,
                interruptionsBlocked = result.interruptionsCount,
                completedCleanly = result.completed
            )
        }
        repository.finishFocusSession(
            sessionId = result.sessionId,
            completed = result.completed,
            actualMinutes = result.actualMinutes,
            interruptionsCount = result.interruptionsCount.toLong(),
            activeDurationSeconds = result.activeDurationSeconds,
            pauseDurationSeconds = result.pauseDurationSeconds,
            endedAtMillis = result.endedAtMillis,
            terminalStatusOverride = result.status,
            completedEarly = result.completedEarly,
            pauseResumeIntervalsJson = result.pauseResumeIntervalsJson,
            needsRecovery = result.needsRecovery,
            fallbackSession = domainSession
        )
        if (result.completed) {
            val profile = (profileState.value as? UiState.Success)?.data
            val today = UsageStatsEngine.todayIso()
            val yesterday = UsageStatsEngine.dateIsoOffset(-1)
            if (profile != null && profile.lastFocusDateIso != today) {
                val nextStreak = if (profile.lastFocusDateIso == yesterday) {
                    profile.currentStreakDays + 1L
                } else {
                    1L
                }
                val best = maxOf(profile.bestStreakDays, nextStreak)
                repository.updateFocusStreak(nextStreak, best, today)
            }
        }
        return true
    }

    // --- Deep Lock & Strict Mode Controls ---

    fun isGlobalStrictDisableProtected(): Boolean {
        return BlockerStatusEvaluator.isGlobalStrictDisableProtected(
            rules = effectiveAppRules.value,
            deepLock = _deepLock.value,
            focusSessionActive = _focusTimer.value.running && !_focusTimer.value.paused && !_focusTimer.value.onBreak,
            nowMillis = System.currentTimeMillis()
        )
    }

    fun isRuleModificationProtected(packageName: String): Boolean {
        val existing = effectiveAppRules.value.firstOrNull { it.packageName == packageName }
        return BlockerStatusEvaluator.isRuleProtectedByStrictOrDeepLock(
            packageName = packageName,
            existingRule = existing,
            deepLock = _deepLock.value,
            globalStrictMode = _globalStrictMode.value,
            nowMillis = System.currentTimeMillis()
        )
    }

    fun setGlobalStrictMode(enabled: Boolean, verifiedRecoveryReason: String? = null): Boolean {
        if (_blockerActionBusy.value == "strict_mode") return false
        if (!enabled && _globalStrictMode.value && isGlobalStrictDisableProtected() && verifiedRecoveryReason.isNullOrBlank()) {
            _statusMessage.value = "Strict Mode is protecting active blocks. Use the deliberate emergency recovery process to disable."
            return false
        }
        _blockerActionBusy.value = "strict_mode"
        policyStore.setGlobalStrictMode(enabled)
        _globalStrictMode.value = enabled
        _blockerClockPulse.value = System.currentTimeMillis()
        if (!enabled && !verifiedRecoveryReason.isNullOrBlank()) {
            val now = System.currentTimeMillis()
            viewModelScope.launch {
                try {
                    repository.logBlockEvent(
                        eventType = "OVERRIDE_USED",
                        packageName = "global_strict_mode",
                        appLabel = "Strict Mode Disabled",
                        reason = verifiedRecoveryReason.trim(),
                        durationMinutes = 0L
                    )
                    withContext(Dispatchers.IO) {
                        runCatching {
                            blockerDao.insertAuditEvent(
                                LocalBlockAuditEntity(
                                    id = UUID.randomUUID().toString(),
                                    eventType = "OVERRIDE_USED",
                                    packageName = "global_strict_mode",
                                    appLabel = "Strict Mode Disabled",
                                    reason = verifiedRecoveryReason.trim(),
                                    durationMinutes = 0L,
                                    dateIso = UsageStatsEngine.todayIso(),
                                    timestampMs = now
                                )
                            )
                        }
                    }
                } finally {
                    _blockerActionBusy.value = null
                }
            }
            _statusMessage.value = "Strict Mode disabled via verified recovery and logged."
        } else {
            insertLocalAudit(
                eventType = if (enabled) "STRICT_MODE_ENABLED" else "STRICT_MODE_DISABLED",
                packageName = "global_strict_mode",
                appLabel = if (enabled) "Strict Mode Activated" else "Strict Mode Deactivated",
                reason = if (enabled) {
                    "Active rules protected against ordinary single-tap disabling."
                } else {
                    "Strict Mode turned off with no active protected blocks."
                }
            )
            _blockerActionBusy.value = null
            _statusMessage.value = if (enabled) {
                "Strict Mode enabled. Active blocking rules are now protected from ordinary disabling."
            } else {
                "Strict Mode disabled."
            }
        }
        BlockerRuntimeState.requestImmediateForegroundCheck()
        return true
    }

    fun recordDeepLockOverrideAttempt() {
        policyStore.recordOverrideAttempt()
        val current = _deepLock.value
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                blockerDao.insertAuditEvent(
                    LocalBlockAuditEntity(
                        id = UUID.randomUUID().toString(),
                        eventType = "OVERRIDE_ATTEMPT",
                        packageName = current.lockedPackages.firstOrNull().orEmpty(),
                        appLabel = "Deep Lock Override Attempt",
                        reason = if (current.strictMode || _globalStrictMode.value) "Strict Deep Lock override attempted" else "Deep Lock override attempted",
                        durationMinutes = 0L,
                        dateIso = UsageStatsEngine.todayIso(),
                        timestampMs = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    fun activateDeepLock(
        durationMinutes: Int,
        packages: Set<String>,
        strictMode: Boolean,
        cooldownSeconds: Int
    ) {
        if (_blockerActionBusy.value == "deep_lock_activate" || _deepLock.value.active) {
            return
        }
        if (packages.isEmpty()) {
            _statusMessage.value = "Select at least one app to lock in Deep Lock."
            return
        }
        _blockerActionBusy.value = "deep_lock_activate"
        val safeDuration = durationMinutes.coerceIn(5, 1440)
        val effectiveStrict = strictMode || _globalStrictMode.value
        val safeCooldown = BlockerPolicyEvaluator.effectiveCooldown(cooldownSeconds, effectiveStrict)
        val now = System.currentTimeMillis()
        val endsAt = now + safeDuration * 60_000L
        val state = DeepLockLocalState(
            active = true,
            endsAtMillis = endsAt,
            totalDurationMinutes = safeDuration,
            strictMode = effectiveStrict,
            cooldownSeconds = safeCooldown,
            lockedPackages = packages,
            interruptions = 0
        )
        policyStore.saveDeepLockState(state)
        _deepLock.value = state
        _blockerClockPulse.value = now
        startDeepLockTickerIfActive()
        BlockerRuntimeState.requestImmediateForegroundCheck()

        viewModelScope.launch {
            try {
                repository.logBlockEvent(
                    eventType = "DEEP_LOCK_STARTED",
                    packageName = packages.joinToString(",").take(160),
                    appLabel = "${packages.size} apps locked",
                    reason = if (effectiveStrict) "Strict Deep Lock (${safeCooldown}s friction)" else "Deep Lock (${safeCooldown}s friction)",
                    durationMinutes = safeDuration.toLong()
                )
                withContext(Dispatchers.IO) {
                    runCatching {
                        blockerDao.insertAuditEvent(
                            LocalBlockAuditEntity(
                                id = UUID.randomUUID().toString(),
                                eventType = "DEEP_LOCK_STARTED",
                                packageName = packages.joinToString(",").take(160),
                                appLabel = "${packages.size} apps locked",
                                reason = if (effectiveStrict) "Strict Deep Lock" else "Deep Lock",
                                durationMinutes = safeDuration.toLong(),
                                dateIso = UsageStatsEngine.todayIso(),
                                timestampMs = now
                            )
                        )
                    }
                }
            } finally {
                _blockerActionBusy.value = null
            }
        }
        val diag = blockerDiagnostics.value
        val enforcementSuffix = if (!diag.accessibilityPermissionGranted || !diag.nativeServiceConnected) {
            " (${diag.status.badgeLabel}: enable Accessibility to enforce)"
        } else {
            ""
        }
        _statusMessage.value = "Deep Lock activated for ${formatMinutesShort(safeDuration.toLong())} (${packages.size} apps)$enforcementSuffix."
    }

    fun overrideDeepLockWithFriction(reason: String) {
        val current = _deepLock.value
        if (!current.active) return
        deepLockTickerJob?.cancel()
        val now = System.currentTimeMillis()
        val remainingMin = ((current.endsAtMillis - now).coerceAtLeast(0L)) / 60_000L
        val elapsedMin = (current.totalDurationMinutes.toLong() - remainingMin).coerceAtLeast(0L)

        val cleared = current.copy(active = false, endsAtMillis = 0L)
        policyStore.saveDeepLockState(cleared)
        _deepLock.value = cleared
        _deepLockRemainingSec.value = 0L

        viewModelScope.launch {
            if (elapsedMin >= 1L) {
                recordLocalBlockingSession(
                    sessionType = "DEEP_LOCK",
                    label = "Deep Lock (${current.lockedPackages.size} apps • Overridden)",
                    startedAtMs = now - elapsedMin * 60_000L,
                    durationMinutes = elapsedMin,
                    targetAppsCount = current.lockedPackages.size,
                    strictMode = current.strictMode,
                    interruptionsBlocked = current.interruptions,
                    completedCleanly = false
                )
            }
            repository.logBlockEvent(
                eventType = "OVERRIDE_USED",
                packageName = current.lockedPackages.joinToString(",").take(160),
                appLabel = "Deep Lock Override",
                reason = reason.trim().ifBlank { "Manual Deep Lock emergency override" },
                durationMinutes = current.totalDurationMinutes.toLong()
            )
            withContext(Dispatchers.IO) {
                runCatching {
                    blockerDao.insertAuditEvent(
                        LocalBlockAuditEntity(
                            id = UUID.randomUUID().toString(),
                            eventType = "OVERRIDE_USED",
                            packageName = current.lockedPackages.joinToString(",").take(160),
                            appLabel = "Deep Lock Override",
                            reason = reason.trim().ifBlank { "Manual Deep Lock emergency override" },
                            durationMinutes = current.totalDurationMinutes.toLong(),
                            dateIso = UsageStatsEngine.todayIso(),
                            timestampMs = now
                        )
                    )
                }
            }
        }
        _statusMessage.value = "Deep Lock overridden and recorded in override audit history."
    }

    private fun startDeepLockTickerIfActive() {
        deepLockTickerJob?.cancel()
        val current = policyStore.readDeepLockState()
        _deepLock.value = current
        if (!current.active) {
            _deepLockRemainingSec.value = 0L
            return
        }
        deepLockTickerJob = viewModelScope.launch {
            while (true) {
                val fresh = policyStore.readDeepLockState()
                _deepLock.value = fresh
                val remMs = (fresh.endsAtMillis - System.currentTimeMillis()).coerceAtLeast(0L)
                _deepLockRemainingSec.value = remMs / 1000L
                if (!fresh.active || remMs <= 0L) {
                    val done = fresh.copy(active = false, endsAtMillis = 0L)
                    policyStore.saveDeepLockState(done)
                    _deepLock.value = done
                    val now = System.currentTimeMillis()
                    recordLocalBlockingSession(
                        sessionType = "DEEP_LOCK",
                        label = "Deep Lock (${fresh.lockedPackages.size} apps)",
                        startedAtMs = now - fresh.totalDurationMinutes * 60_000L,
                        durationMinutes = fresh.totalDurationMinutes.toLong(),
                        targetAppsCount = fresh.lockedPackages.size,
                        strictMode = fresh.strictMode,
                        interruptionsBlocked = fresh.interruptions,
                        completedCleanly = true
                    )
                    repository.logBlockEvent(
                        eventType = "DEEP_LOCK_COMPLETED",
                        packageName = fresh.lockedPackages.joinToString(",").take(160),
                        appLabel = "Deep Lock Completed",
                        reason = "Completed with ${fresh.interruptions} blocked interruptions",
                        durationMinutes = fresh.totalDurationMinutes.toLong()
                    )
                    _statusMessage.value = "Deep Lock completed cleanly."
                    break
                }
                delay(1000L)
            }
        }
    }

    private suspend fun recordLocalBlockingSession(
        sessionType: String,
        label: String,
        startedAtMs: Long,
        durationMinutes: Long,
        targetAppsCount: Int,
        strictMode: Boolean,
        interruptionsBlocked: Int,
        completedCleanly: Boolean
    ) {
        withContext(Dispatchers.IO) {
            runCatching {
                blockerDao.insertBlockingSession(
                    LocalBlockingSessionEntity(
                        id = UUID.randomUUID().toString(),
                        sessionType = sessionType,
                        label = label,
                        dateIso = UsageStatsEngine.todayIso(),
                        startedAtMs = startedAtMs,
                        endedAtMs = System.currentTimeMillis(),
                        durationMinutes = durationMinutes.coerceAtLeast(0L),
                        targetAppsCount = targetAppsCount,
                        strictMode = strictMode,
                        interruptionsBlocked = interruptionsBlocked,
                        completedCleanly = completedCleanly
                    )
                )
            }
        }
    }

    // --- App Blocker Rule Mutations (Local Room + Fast PolicyStore + Cloud Sync) ---

    fun saveAppRule(rule: AppBlockRule, verifiedRecoveryReason: String? = null) {
        val now = System.currentTimeMillis()
        val existing = effectiveAppRules.value.firstOrNull { it.packageName == rule.packageName }
        val inDeepLock = _deepLock.value.active &&
            _deepLock.value.endsAtMillis > now &&
            rule.packageName in _deepLock.value.lockedPackages

        val weakeningRestriction = existing != null && (
            (existing.blocked && !rule.blocked) ||
                (existing.strictMode && !rule.strictMode) ||
                (existing.scheduleEnabled && !rule.scheduleEnabled) ||
                (existing.dailyLimitMinutes > 0L && rule.dailyLimitMinutes == 0L) ||
                (existing.tempBlockUntilMillis > now && rule.tempBlockUntilMillis < existing.tempBlockUntilMillis)
            )

        if (inDeepLock && weakeningRestriction) {
            _statusMessage.value = "${rule.appLabel} is protected by active Deep Lock and cannot be relaxed until Deep Lock ends."
            return
        }

        if (weakeningRestriction && isRuleModificationProtected(rule.packageName) && verifiedRecoveryReason.isNullOrBlank()) {
            _statusMessage.value = "${rule.appLabel} is protected by Strict Block. Complete deliberate emergency recovery to disable."
            return
        }

        val actionKey = "rule_${rule.packageName}"
        if (_blockerActionBusy.value == actionKey) return

        viewModelScope.launch {
            _blockerActionBusy.value = actionKey
            try {
                persistRuleLocally(rule)
                _blockerClockPulse.value = System.currentTimeMillis()
                BlockerRuntimeState.requestImmediateForegroundCheck()

                if (!verifiedRecoveryReason.isNullOrBlank()) {
                    repository.logBlockEvent(
                        eventType = "OVERRIDE_USED",
                        packageName = rule.packageName,
                        appLabel = rule.appLabel,
                        reason = "Strict rule relaxed: ${verifiedRecoveryReason.trim()}",
                        durationMinutes = 0L
                    )
                    insertLocalAudit(
                        eventType = "OVERRIDE_USED",
                        packageName = rule.packageName,
                        appLabel = rule.appLabel,
                        reason = "Strict rule relaxed: ${verifiedRecoveryReason.trim()}"
                    )
                } else {
                    val prevBlocked = existing?.blocked == true
                    val scheduleChanged = existing == null ||
                        existing.scheduleEnabled != rule.scheduleEnabled ||
                        existing.scheduleStartMinute != rule.scheduleStartMinute ||
                        existing.scheduleEndMinute != rule.scheduleEndMinute ||
                        existing.scheduleDaysCsv != rule.scheduleDaysCsv
                    when {
                        rule.blocked && !prevBlocked -> insertLocalAudit(
                            eventType = "RULE_ENABLED",
                            packageName = rule.packageName,
                            appLabel = rule.appLabel,
                            reason = if (rule.strictMode || _globalStrictMode.value) "Always-on Strict Block enabled" else "Always-on Normal Block enabled"
                        )
                        !rule.blocked && prevBlocked -> insertLocalAudit(
                            eventType = "RULE_DISABLED",
                            packageName = rule.packageName,
                            appLabel = rule.appLabel,
                            reason = "Always-on block turned off"
                        )
                        scheduleChanged && rule.scheduleEnabled -> insertLocalAudit(
                            eventType = "SCHEDULE_UPDATED",
                            packageName = rule.packageName,
                            appLabel = rule.appLabel,
                            reason = "Recurring schedule set (${BlockerPolicyEvaluator.formatScheduleWindow(rule)})"
                        )
                        scheduleChanged && !rule.scheduleEnabled -> insertLocalAudit(
                            eventType = "SCHEDULE_UPDATED",
                            packageName = rule.packageName,
                            appLabel = rule.appLabel,
                            reason = "Recurring schedule disabled"
                        )
                    }
                }

                val res = repository.upsertAppBlockRule(rule)
                val status = blockerDiagnostics.value.status
                val enforcementHint = if (rule.blocked && status != BlockerEnforcementStatus.ACTIVE) {
                    " (${status.badgeLabel}: enable Accessibility to enforce)"
                } else {
                    ""
                }
                _statusMessage.value = if (res.isSuccess) {
                    "Saved policy for ${rule.appLabel}$enforcementHint."
                } else {
                    "Saved ${rule.appLabel} locally$enforcementHint."
                }
            } finally {
                if (_blockerActionBusy.value == actionKey) _blockerActionBusy.value = null
            }
        }
    }

    fun bulkToggleBlock(packagesWithLabels: List<Pair<String, String>>, block: Boolean) {
        if (packagesWithLabels.isEmpty() || _blockerActionBusy.value == "bulk_toggle") return
        viewModelScope.launch {
            _blockerActionBusy.value = "bulk_toggle"
            try {
                val existingRules = effectiveAppRules.value.associateBy { it.packageName }
                val defaultCooldown = (profileState.value as? UiState.Success)?.data?.defaultCooldownSeconds ?: 30L
                var count = 0
                var protectedSkipped = 0
                for ((pkg, label) in packagesWithLabels) {
                    if (!block && isRuleModificationProtected(pkg)) {
                        protectedSkipped++
                        continue
                    }
                    val base = existingRules[pkg] ?: AppBlockRule(
                        packageName = pkg,
                        appLabel = label,
                        cooldownSeconds = defaultCooldown
                    )
                    if (base.blocked == block) continue
                    val updated = base.copy(appLabel = label, blocked = block)
                    persistRuleLocally(updated)
                    repository.upsertAppBlockRule(updated)
                    count++
                }
                _blockerClockPulse.value = System.currentTimeMillis()
                BlockerRuntimeState.requestImmediateForegroundCheck()
                if (count > 0) {
                    insertLocalAudit(
                        eventType = if (block) "RULE_ENABLED" else "RULE_DISABLED",
                        packageName = packagesWithLabels.first().first,
                        appLabel = if (block) "Bulk Protected ($count apps)" else "Bulk Cleared ($count apps)",
                        reason = if (block) "Selected $count application(s) for blocking" else "Removed $count application(s) from always-on block"
                    )
                }
                val diag = blockerDiagnostics.value
                val warn = if (block && count > 0 && diag.status != BlockerEnforcementStatus.ACTIVE) {
                    " (${diag.status.badgeLabel})"
                } else ""
                _statusMessage.value = when {
                    !block && protectedSkipped > 0 && count == 0 ->
                        "$protectedSkipped app(s) are protected by Strict Block / Deep Lock and cannot be unblocked casually."
                    !block && protectedSkipped > 0 ->
                        "Unblocked $count app(s); $protectedSkipped remained locked by Strict Block / Deep Lock."
                    count == 0 -> if (block) "All selected applications are already blocked." else "No unprotected applications to clear."
                    block -> "Protected $count application(s)$warn."
                    else -> "Cleared protection on $count application(s)."
                }
            } finally {
                _blockerActionBusy.value = null
            }
        }
    }

    fun bulkApplySchedule(
        packagesWithLabels: List<Pair<String, String>>,
        startMinute: Long,
        endMinute: Long,
        daysCsv: String
    ) {
        if (packagesWithLabels.isEmpty() || _blockerActionBusy.value == "bulk_schedule") return
        viewModelScope.launch {
            _blockerActionBusy.value = "bulk_schedule"
            try {
                val existingRules = effectiveAppRules.value.associateBy { it.packageName }
                val defaultCooldown = (profileState.value as? UiState.Success)?.data?.defaultCooldownSeconds ?: 30L
                val safeStart = startMinute.coerceIn(0L, 1439L)
                val safeEnd = endMinute.coerceIn(0L, 1439L)
                val safeDays = daysCsv.ifBlank { "1,2,3,4,5,6,7" }
                var windowLabel = ""
                for ((pkg, label) in packagesWithLabels) {
                    val base = existingRules[pkg] ?: AppBlockRule(
                        packageName = pkg,
                        appLabel = label,
                        cooldownSeconds = defaultCooldown
                    )
                    val updated = base.copy(
                        appLabel = label,
                        scheduleEnabled = true,
                        scheduleStartMinute = safeStart,
                        scheduleEndMinute = safeEnd,
                        scheduleDaysCsv = safeDays
                    )
                    windowLabel = BlockerPolicyEvaluator.formatScheduleWindow(updated)
                    persistRuleLocally(updated)
                    repository.upsertAppBlockRule(updated)
                }
                _blockerClockPulse.value = System.currentTimeMillis()
                BlockerRuntimeState.requestImmediateForegroundCheck()
                insertLocalAudit(
                    eventType = "SCHEDULE_UPDATED",
                    packageName = packagesWithLabels.first().first,
                    appLabel = if (packagesWithLabels.size == 1) packagesWithLabels.first().second else "Schedule (${packagesWithLabels.size} apps)",
                    reason = "Recurring schedule configured ($windowLabel)"
                )
                _statusMessage.value = "Schedule ($windowLabel) saved for ${packagesWithLabels.size} app(s)."
            } finally {
                _blockerActionBusy.value = null
            }
        }
    }

    fun bulkSetStudySessionBlock(
        packagesWithLabels: List<Pair<String, String>>,
        enabled: Boolean,
        silent: Boolean = false
    ) {
        if (packagesWithLabels.isEmpty()) return
        viewModelScope.launch {
            applyStudySessionBlockRules(packagesWithLabels, enabled, silent)
        }
    }

    private suspend fun applyStudySessionBlockRules(
        packagesWithLabels: List<Pair<String, String>>,
        enabled: Boolean,
        silent: Boolean
    ) {
        _blockerActionBusy.value = "bulk_study"
        try {
            val existingRules = effectiveAppRules.value.associateBy { it.packageName }
            val defaultCooldown = (profileState.value as? UiState.Success)?.data?.defaultCooldownSeconds ?: 30L
            var count = 0
            for ((pkg, label) in packagesWithLabels) {
                val base = existingRules[pkg] ?: AppBlockRule(
                    packageName = pkg,
                    appLabel = label,
                    cooldownSeconds = defaultCooldown
                )
                val updated = base.copy(appLabel = label, studySessionBlock = enabled)
                persistRuleLocally(updated)
                repository.upsertAppBlockRule(updated)
                count++
            }
            _blockerClockPulse.value = System.currentTimeMillis()
            BlockerRuntimeState.requestImmediateForegroundCheck()
            if (!silent) {
                _statusMessage.value = if (enabled) {
                    "Added $count app(s) to Focus Study Shield."
                } else {
                    "Removed $count app(s) from Focus Study Shield."
                }
            }
        } finally {
            _blockerActionBusy.value = null
        }
    }

    fun setTemporaryBlock(packageName: String, appLabel: String, minutes: Int) {
        bulkSetTemporaryBlock(listOf(packageName to appLabel), minutes)
    }

    fun bulkSetTemporaryBlock(packagesWithLabels: List<Pair<String, String>>, minutes: Int) {
        if (packagesWithLabels.isEmpty() || _blockerActionBusy.value == "bulk_temp") return
        val safeMinutes = minutes.coerceIn(5, 1440)
        viewModelScope.launch {
            _blockerActionBusy.value = "bulk_temp"
            try {
                val existingRules = effectiveAppRules.value.associateBy { it.packageName }
                val now = System.currentTimeMillis()
                val until = now + safeMinutes * 60_000L
                for ((pkg, label) in packagesWithLabels) {
                    val base = existingRules[pkg] ?: AppBlockRule(packageName = pkg, appLabel = label)
                    val updated = base.copy(appLabel = label, tempBlockUntilMillis = until)
                    persistRuleLocally(updated)
                    repository.upsertAppBlockRule(updated)
                }
                _blockerClockPulse.value = System.currentTimeMillis()
                BlockerRuntimeState.requestImmediateForegroundCheck()
                insertLocalAudit(
                    eventType = "TEMP_BLOCK_STARTED",
                    packageName = packagesWithLabels.first().first,
                    appLabel = if (packagesWithLabels.size == 1) packagesWithLabels.first().second else "Timed Block (${packagesWithLabels.size} apps)",
                    reason = "Temporary timed block started for ${formatMinutesShort(safeMinutes.toLong())}",
                    durationMinutes = safeMinutes.toLong()
                )
                recordLocalBlockingSession(
                    sessionType = "TEMP_BLOCK",
                    label = if (packagesWithLabels.size == 1) {
                        "Temp Block: ${packagesWithLabels.first().second}"
                    } else {
                        "Temp Block (${packagesWithLabels.size} apps)"
                    },
                    startedAtMs = now,
                    durationMinutes = safeMinutes.toLong(),
                    targetAppsCount = packagesWithLabels.size,
                    strictMode = _globalStrictMode.value,
                    interruptionsBlocked = 0,
                    completedCleanly = true
                )
                _statusMessage.value = if (packagesWithLabels.size == 1) {
                    "${packagesWithLabels.first().second} blocked for ${formatMinutesShort(safeMinutes.toLong())}."
                } else {
                    "${packagesWithLabels.size} apps temporarily blocked for ${formatMinutesShort(safeMinutes.toLong())}."
                }
            } finally {
                _blockerActionBusy.value = null
            }
        }
    }

    private suspend fun persistRuleLocally(rule: AppBlockRule) {
        withContext(Dispatchers.IO) {
            runCatching {
                blockerDao.upsertRule(LocalAppBlockRuleEntity.fromDomainRule(rule))
                val merged = blockerDao.getAllRules().map { it.toDomainRule(currentUserId) }
                policyStore.syncAppRules(merged)
            }
        }
    }

    fun deleteAppRule(ruleId: String) {
        if (isRuleModificationProtected(ruleId)) {
            _statusMessage.value = "Protected by Strict Block / Deep Lock and cannot be deleted directly."
            return
        }
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    blockerDao.deleteRule(ruleId)
                    val merged = blockerDao.getAllRules().map { it.toDomainRule(currentUserId) }
                    policyStore.syncAppRules(merged)
                }
            }
            _blockerClockPulse.value = System.currentTimeMillis()
            repository.deleteAppBlockRule(ruleId)
        }
    }

    // --- NEET Study Mutations ---

    fun seedNeetSyllabus() {
        viewModelScope.launch {
            val res = repository.seedStarterNeetSyllabus()
            _statusMessage.value = if (res.isSuccess) {
                "Loaded 18 high-yield NCERT NEET chapters across Physics, Chemistry, and Biology."
            } else {
                "Failed to load syllabus: ${res.exceptionOrNull()?.localizedMessage}"
            }
        }
    }

    fun addNeetChapter(subject: String, unitName: String, chapterName: String, notes: String) {
        viewModelScope.launch {
            val res = repository.addNeetChapter(subject, unitName, chapterName, notes)
            _statusMessage.value = if (res.isSuccess) "Chapter added." else "Failed to add chapter."
        }
    }

    fun updateNeetChapter(
        chapterId: String,
        status: String,
        revisionCount: Long,
        confidenceLevel: Long,
        studyMinutes: Long,
        notes: String
    ) {
        viewModelScope.launch {
            val res = repository.updateNeetChapter(
                chapterId, status, revisionCount, confidenceLevel, studyMinutes, notes
            )
            if (res.isFailure) {
                _statusMessage.value = "Update failed: ${res.exceptionOrNull()?.localizedMessage}"
            }
        }
    }

    fun deleteNeetChapter(chapterId: String) {
        viewModelScope.launch {
            repository.deleteNeetChapter(chapterId)
        }
    }

    // --- Official NEET UG 2026 Syllabus Database Mutations ---

    fun syncMissingOfficialSyllabus() {
        if (_syllabusSyncBusy.value) return
        viewModelScope.launch {
            _syllabusSyncBusy.value = true
            val existingIds = (syllabusProgressState.value as? UiState.Success)?.data
                .orEmpty()
                .map { it.chapterId.ifBlank { it.id } }
                .toSet()
            val res = repository.seedMissingOfficialSyllabus(existingIds)
            _syllabusSyncBusy.value = false
            _statusMessage.value = if (res.isSuccess) {
                val added = res.getOrNull() ?: 0
                if (added > 0) "Synced $added missing official NEET 2026 chapters."
                else "All ${NeetOfficialSyllabus.allChapters.size} official NEET 2026 chapters are synced."
            } else {
                "Syllabus sync failed: ${res.exceptionOrNull()?.localizedMessage}"
            }
        }
    }

    fun setOfficialChapterStatus(chapter: OfficialSyllabusChapter, newStatus: SyllabusStatus) {
        viewModelScope.launch {
            val existing = (syllabusProgressState.value as? UiState.Success)?.data
                .orEmpty()
                .firstOrNull { (it.chapterId.ifBlank { it.id }) == chapter.chapterId }
            val allTopicIds = chapter.topics.map { it.topicId }
            val nextTopics = when (newStatus) {
                SyllabusStatus.MASTERED -> allTopicIds
                SyllabusStatus.UNEXPOSED -> emptyList()
                SyllabusStatus.EXPOSED -> {
                    val prev = existing?.completedTopicIds.orEmpty().filter { it in allTopicIds }
                    if (prev.size == allTopicIds.size && allTopicIds.size > 1) prev.dropLast(1) else prev
                }
            }
            val res = repository.upsertOfficialChapterProgress(
                chapter = chapter,
                status = newStatus,
                completedTopicIds = nextTopics,
                revisionCount = existing?.revisionCount ?: 0L,
                notes = existing?.notes.orEmpty()
            )
            if (res.isFailure) {
                _statusMessage.value = "Status update failed: ${res.exceptionOrNull()?.localizedMessage}"
            }
        }
    }

    fun toggleOfficialTopicCompleted(chapter: OfficialSyllabusChapter, topicId: String) {
        viewModelScope.launch {
            val existing = (syllabusProgressState.value as? UiState.Success)?.data
                .orEmpty()
                .firstOrNull { (it.chapterId.ifBlank { it.id }) == chapter.chapterId }
            val currentSet = existing?.completedTopicIds.orEmpty().toMutableSet()
            if (topicId in currentSet) currentSet.remove(topicId) else currentSet.add(topicId)
            val validOrdered = chapter.topics.map { it.topicId }.filter { it in currentSet }

            val computedStatus = when {
                validOrdered.isEmpty() -> SyllabusStatus.UNEXPOSED
                validOrdered.size >= chapter.totalTopicCount -> SyllabusStatus.MASTERED
                else -> SyllabusStatus.EXPOSED
            }

            val res = repository.upsertOfficialChapterProgress(
                chapter = chapter,
                status = computedStatus,
                completedTopicIds = validOrdered,
                revisionCount = existing?.revisionCount ?: 0L,
                notes = existing?.notes.orEmpty()
            )
            if (res.isFailure) {
                _statusMessage.value = "Topic update failed: ${res.exceptionOrNull()?.localizedMessage}"
            }
        }
    }

    fun updateOfficialChapterDetails(
        chapter: OfficialSyllabusChapter,
        status: SyllabusStatus,
        revisionCount: Long,
        notes: String
    ) {
        viewModelScope.launch {
            val existing = (syllabusProgressState.value as? UiState.Success)?.data
                .orEmpty()
                .firstOrNull { (it.chapterId.ifBlank { it.id }) == chapter.chapterId }
            val allTopicIds = chapter.topics.map { it.topicId }
            val nextTopics = when (status) {
                SyllabusStatus.MASTERED -> allTopicIds
                SyllabusStatus.UNEXPOSED -> emptyList()
                SyllabusStatus.EXPOSED -> existing?.completedTopicIds.orEmpty().filter { it in allTopicIds }
            }
            val res = repository.upsertOfficialChapterProgress(
                chapter = chapter,
                status = status,
                completedTopicIds = nextTopics,
                revisionCount = revisionCount,
                notes = notes
            )
            _statusMessage.value = if (res.isSuccess) {
                "Saved ${chapter.chapterName} progress."
            } else {
                "Save failed: ${res.exceptionOrNull()?.localizedMessage}"
            }
        }
    }

    fun bulkSetOfficialChapterStatus(chapterIds: Set<String>, newStatus: SyllabusStatus) {
        if (chapterIds.isEmpty()) return
        viewModelScope.launch {
            val existingById = (syllabusProgressState.value as? UiState.Success)?.data
                .orEmpty()
                .associateBy { it.chapterId.ifBlank { it.id } }
            val chapters = chapterIds.mapNotNull { NeetOfficialSyllabus.chaptersById[it] }
            val res = repository.bulkUpdateOfficialChapterStatus(chapters, existingById, newStatus)
            _statusMessage.value = if (res.isSuccess) {
                "Updated ${res.getOrNull() ?: chapters.size} chapters to ${newStatus.indicator} ${newStatus.label}."
            } else {
                "Bulk update failed: ${res.exceptionOrNull()?.localizedMessage}"
            }
        }
    }

    fun practiceOfficialChapterWithAi(chapter: OfficialSyllabusChapter) {
        val topicsSummary = chapter.topics.joinToString("; ") { it.title }
        val prompt = "Generate 5 original, NEET-level NCERT practice MCQs with step-by-step explanations " +
            "for Class ${chapter.classLevel} ${chapter.subject.displayName} — ${chapter.chapterName} " +
            "(${chapter.officialUnit}). Focus strictly on these official syllabus topics: $topicsSummary. " +
            "Do not label them as past-year questions; craft fresh conceptual NCERT questions."
        sendCoachMessage(prompt)
    }

    fun addNeetMockTest(
        testName: String,
        physics: Long,
        chemistry: Long,
        biology: Long,
        accuracy: Long,
        reflection: String
    ) {
        viewModelScope.launch {
            val res = repository.addNeetMockTest(testName, physics, chemistry, biology, accuracy, reflection)
            _statusMessage.value = if (res.isSuccess) "Mock test score recorded." else "Failed to log mock test."
        }
    }

    fun deleteNeetMockTest(testId: String) {
        viewModelScope.launch {
            repository.deleteNeetMockTest(testId)
        }
    }

    // --- Manual Usage Log (Explicitly Separated Fallback) ---

    fun addManualUsageEntry(appLabel: String, minutes: Long, note: String) {
        viewModelScope.launch {
            val res = repository.addManualUsageLog(appLabel, minutes, note)
            _statusMessage.value = if (res.isSuccess) {
                "Manual usage entry logged (marked as manual data)."
            } else {
                "Could not save entry."
            }
        }
    }

    // --- Profile Settings ---

    fun saveProfileTargets(
        displayName: String,
        dailyScreenLimitMinutes: Long,
        dailyFocusTargetMinutes: Long,
        neetTargetScore: Long,
        neetExamDateIso: String,
        defaultCooldownSeconds: Long
    ) {
        viewModelScope.launch {
            val res = repository.updateProfileTargets(
                displayName = displayName,
                dailyScreenLimitMinutes = dailyScreenLimitMinutes,
                dailyFocusTargetMinutes = dailyFocusTargetMinutes,
                neetTargetScore = neetTargetScore,
                neetExamDateIso = neetExamDateIso,
                defaultCooldownSeconds = defaultCooldownSeconds
            )
            _statusMessage.value = if (res.isSuccess) {
                "Discipline targets synced to cloud."
            } else {
                "Save failed: ${res.exceptionOrNull()?.localizedMessage}"
            }
        }
    }

    // --- AI Daily Discipline Brief & NEET Coach (Firebase AI Logic) ---

    private fun buildUserContextSummary(): String {
        val profile = (profileState.value as? UiState.Success)?.data
        val usage = _deviceUsage.value
        val sessions = effectiveFocusSessions.value
        val syllabusDocs = (syllabusProgressState.value as? UiState.Success)?.data.orEmpty()
        val progressById = syllabusDocs.associateBy { it.chapterId.ifBlank { it.id } }
        val tests = (neetTestsState.value as? UiState.Success)?.data.orEmpty()
        val events = (blockEventsState.value as? UiState.Success)?.data.orEmpty()

        val todayIso = UsageStatsEngine.todayIso()
        val todayFocusMin = sessions.filter { it.dateIso == todayIso && it.isCompletedForAnalytics() }
            .sumOf { it.effectiveActiveMinutes() }
        val overridesCount = events.count { it.eventType == "OVERRIDE_USED" }

        val totalOfficial = NeetOfficialSyllabus.allChapters.size
        val masteredCount = NeetOfficialSyllabus.allChapters.count {
            progressById[it.chapterId]?.status == SyllabusStatus.MASTERED.key
        }
        val exposedCount = NeetOfficialSyllabus.allChapters.count {
            progressById[it.chapterId]?.status == SyllabusStatus.EXPOSED.key
        }
        val unexposedSamples = NeetOfficialSyllabus.allChapters
            .filter { (progressById[it.chapterId]?.status ?: SyllabusStatus.UNEXPOSED.key) == SyllabusStatus.UNEXPOSED.key }
            .take(4)
            .joinToString { "Class ${it.classLevel} ${it.subject.displayName}: ${it.chapterName}" }

        val latestMock = tests.firstOrNull()?.let {
            "${it.testName} = ${it.totalScore}/720 (P:${it.physicsScore}, C:${it.chemistryScore}, B:${it.biologyScore}, Acc:${it.accuracyPercent}%)"
        } ?: "None logged yet"

        val overview = deviceTelemetryOverview.value
        val scoreResult = dailyDisciplineScore.value
        val hasNotifAccess = _notificationAccessEnabled.value

        val deviceSummary = if (usage.hasPermission) {
            val topApps = usage.todayAppStats.take(3)
                .joinToString { "${it.appLabel} (${formatDurationShort(it.totalTimeMs)}, ${it.launchCount} opens, avg ${formatDurationShort(it.averageSessionMs)})" }
            val mergedUnlocks = maxOf(usage.todayUnlockCount, overview.todayUnlockCount)
            val mergedScreenOn = maxOf(usage.todayScreenOnCount, overview.todayScreenOnCount)
            val mergedPickups = maxOf(usage.todayPickupEstimateCount, overview.todayPickupEstimateCount)
            "Real Device Screen Time Today: ${formatDurationShort(maxOf(usage.todayTotalMs, overview.totalTodayScreenTimeMs))} (Yesterday: ${formatDurationShort(usage.yesterdayTotalMs)}), Unlocks: $mergedUnlocks, Screen-On Events: $mergedScreenOn, Est. Pickups: $mergedPickups, Top Apps: ${topApps.ifBlank { "None" }}"
        } else {
            "Device Usage Access not granted (no live screen-time telemetry)."
        }

        val notifSummary = if (hasNotifAccess) {
            val topNotifApps = overview.todayNotificationCounts.take(3)
                .joinToString { "${it.appLabel} (${it.count})" }
            "Real Notification Interruptions Today: ${overview.totalTodayNotifications} total (counts only, zero content read) | Top sources: ${topNotifApps.ifBlank { "None yet" }}"
        } else {
            "Notification Access not granted (notification counts unavailable)."
        }

        val scoreSummary = if (scoreResult.isAvailable && scoreResult.score != null) {
            "${scoreResult.score}/100 (${scoreResult.gradeLabel} — ${scoreResult.summaryNote})"
        } else {
            "Unavailable (Usage Access required)"
        }

        val blockStats = blockingAnalytics.value
        val topRestrictedSummary = blockStats.mostRestrictedApps.take(3)
            .joinToString { "${it.appLabel} (${it.blockCount} blocks)" }

        return buildString {
            appendLine("User Context:")
            appendLine("- Daily Discipline Score: $scoreSummary")
            appendLine("- Daily Focus Target: ${profile?.dailyFocusTargetMinutes ?: 240}m | Completed Focus Today: ${todayFocusMin}m | Streak: ${profile?.currentStreakDays ?: 0} days")
            appendLine("- Daily Screen Limit: ${profile?.dailyScreenLimitMinutes ?: 120}m | $deviceSummary")
            appendLine("- $notifSummary")
            appendLine("- App Blocker Analytics: Total Blocking Time ${formatMinutesShort(blockStats.totalBlockingMinutes)} (Today ${formatMinutesShort(blockStats.todayBlockingMinutes)}), Active Restricted Apps: ${blockStats.activeBlockedAppsCount}, Shield Interceptions: ${blockStats.totalBlockInterceptions}, Override Attempts: ${blockStats.overrideAttemptsCount} (${blockStats.overridesCompletedCount} used), Strict Mode: ${if (_globalStrictMode.value) "ON" else "OFF"}, Top Restricted: ${topRestrictedSummary.ifBlank { "None yet" }}")
            appendLine("- Logged Emergency Overrides: $overridesCount")
            appendLine("- NEET Target Score: ${profile?.neetTargetScore ?: 680}/720 | Exam Date: ${profile?.neetExamDateIso ?: "2027-05-03"}")
            appendLine("- Official NEET UG 2026 Syllabus: $masteredCount Mastered, $exposedCount Exposed, ${totalOfficial - masteredCount - exposedCount} Unexposed out of $totalOfficial chapters | Unexposed examples: ${unexposedSamples.ifBlank { "None" }}")
            appendLine("- Latest Mock Test: $latestMock")
        }
    }

    fun generateDailyDisciplineBrief() {
        viewModelScope.launch {
            _aiBriefState.value = AiBriefState.Loading
            val prompt = buildString {
                appendLine(buildUserContextSummary())
                appendLine()
                appendLine(
                    "Generate a crisp, executive 3-bullet Daily Discipline & NEET Strategy Brief " +
                        "(max 110 words total). Bullet 1: Digital discipline observation grounded strictly in the numbers above. " +
                        "Bullet 2: Highest-leverage NEET action right now. Bullet 3: One concrete anti-distraction rule for the next 2 hours."
                )
            }
            try {
                val fullText = aiService.streamSingleBrief(prompt) { partial ->
                    _aiBriefState.value = AiBriefState.Streaming(partial)
                }
                if (fullText.isNotBlank()) {
                    _aiBriefState.value = AiBriefState.Success(fullText)
                } else {
                    _aiBriefState.value = AiBriefState.Error("AI returned an empty response.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI brief timed out", e)
                _aiBriefState.value = AiBriefState.Error("AI request timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI brief failed", e)
                _aiBriefState.value = AiBriefState.Error(
                    e.localizedMessage ?: "Unable to generate AI discipline brief."
                )
            }
        }
    }

    fun sendCoachMessage(rawMessage: String) {
        val text = rawMessage.trim()
        if (text.isBlank() || _coachBusy.value) return

        val userMsgId = UUID.randomUUID().toString()
        val aiMsgId = UUID.randomUUID().toString()
        _coachError.value = null
        _coachBusy.value = true

        _coachMessages.update {
            it + AiCoachMessage(userMsgId, isUser = true, text = text) +
                AiCoachMessage(aiMsgId, isUser = false, text = "", isStreaming = true)
        }

        val enrichedPrompt = if (chatHistory.isEmpty()) {
            "${buildUserContextSummary()}\nStudent request: $text"
        } else {
            text
        }

        viewModelScope.launch {
            try {
                val reply = aiService.streamChatTurn(
                    history = chatHistory.toList(),
                    userMessage = enrichedPrompt
                ) { partial ->
                    _coachMessages.update { list ->
                        list.map { msg ->
                            if (msg.id == aiMsgId) msg.copy(text = partial, isStreaming = true) else msg
                        }
                    }
                }
                if (reply.isNotBlank()) {
                    chatHistory.add(content("user") { text(enrichedPrompt) })
                    chatHistory.add(content("model") { text(reply) })
                    _coachMessages.update { list ->
                        list.map { msg ->
                            if (msg.id == aiMsgId) msg.copy(text = reply, isStreaming = false) else msg
                        }
                    }
                } else {
                    _coachMessages.update { list -> list.filterNot { it.id == aiMsgId } }
                    _coachError.value = "AI Coach returned an empty response."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI coach timed out", e)
                _coachMessages.update { list -> list.filterNot { it.id == aiMsgId } }
                _coachError.value = "AI Coach timed out. Please try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI coach failed", e)
                _coachMessages.update { list -> list.filterNot { it.id == aiMsgId } }
                _coachError.value = e.localizedMessage ?: "AI Coach request failed."
            } finally {
                _coachBusy.value = false
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        focusTickerJob?.cancel()
        deepLockTickerJob?.cancel()
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

