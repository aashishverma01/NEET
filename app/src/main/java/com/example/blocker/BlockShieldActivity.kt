package com.example.blocker

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.example.MainActivity
import com.example.R
import com.example.device.UsageStatsEngine
import com.example.device.local.LocalBlockAuditEntity
import com.example.device.local.RegenerationLocalDatabase
import com.example.ui.components.ImperialEmblem
import com.example.ui.components.InstalledAppIcon
import com.example.ui.components.LivingHeartBackgroundLayer
import com.example.ui.components.LocalMotionSettings
import com.example.ui.components.ProvideMotionSettings
import com.example.ui.components.generateLivingNetworkSeed
import com.example.ui.components.triggerMilestoneHaptic
import com.example.ui.theme.BlockerCard
import com.example.ui.theme.BlockerHairlineDivider
import com.example.ui.theme.BlockerOverline
import com.example.ui.theme.BlockerPalette
import com.example.ui.theme.BlockerPrimaryButton
import com.example.ui.theme.BlockerSecondaryButton
import com.example.ui.theme.BlockerTag
import com.example.ui.theme.LocalEditionTheme
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.RegenerationTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID

private data class ShieldPayload(
    val packageNameBlocked: String,
    val appLabel: String,
    val sessionName: String,
    val protectionMode: String,
    val reasonTitle: String,
    val reasonDetail: String,
    val strictMode: Boolean,
    val cooldownSeconds: Int,
    val remainingLockMs: Long
)

class BlockShieldActivity : ComponentActivity() {

    private var payloadState by mutableStateOf<ShieldPayload?>(null)

    private fun extractPayload(sourceIntent: Intent?): ShieldPayload {
        val pkg = sourceIntent?.getStringExtra(EXTRA_PACKAGE_NAME).orEmpty()
        val label = sourceIntent?.getStringExtra(EXTRA_APP_LABEL).orEmpty().ifBlank { "Restricted App" }
        val reasonTitle = sourceIntent?.getStringExtra(EXTRA_REASON_TITLE).orEmpty().ifBlank { "APPLICATION RESTRICTED" }
        val sessionName = sourceIntent?.getStringExtra(EXTRA_SESSION_NAME).orEmpty().ifBlank { reasonTitle }
        val reasonDetail = sourceIntent?.getStringExtra(EXTRA_REASON_DETAIL).orEmpty()
            .ifBlank { "Access is blocked by your active REGENERATION restriction." }
        val strictMode = sourceIntent?.getBooleanExtra(EXTRA_STRICT_MODE, false) ?: false
        val protectionMode = sourceIntent?.getStringExtra(EXTRA_PROTECTION_MODE).orEmpty().ifBlank {
            when {
                reasonTitle.contains("DEEP LOCK", ignoreCase = true) -> "Deep Lock"
                strictMode -> "Strict Mode"
                reasonTitle.contains("SCHEDULE", ignoreCase = true) -> "Scheduled Block"
                reasonTitle.contains("FOCUS", ignoreCase = true) -> "Focus Shield"
                else -> "Normal Block"
            }
        }
        val rawCooldown = sourceIntent?.getIntExtra(EXTRA_COOLDOWN_SECONDS, 30) ?: 30
        val cooldownSeconds = BlockerPolicyEvaluator.effectiveCooldown(rawCooldown, strictMode)
        val remainingLockMs = sourceIntent?.getLongExtra(EXTRA_REMAINING_LOCK_MS, 0L) ?: 0L
        return ShieldPayload(
            packageNameBlocked = pkg,
            appLabel = label,
            sessionName = sessionName,
            protectionMode = protectionMode,
            reasonTitle = reasonTitle,
            reasonDetail = reasonDetail,
            strictMode = strictMode,
            cooldownSeconds = cooldownSeconds,
            remainingLockMs = remainingLockMs
        )
    }

    private fun navigateToHomeLauncher() {
        BlockerRuntimeState.dismissOverlayIfShowing()
        runCatching {
            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(homeIntent)
        }
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.setBackgroundDrawableResource(android.R.color.black)

        payloadState = extractPayload(intent)
        val policyStore = BlockerPolicyStore(applicationContext)

        val uiPrefs = getSharedPreferences("regeneration_ui_prefs", Context.MODE_PRIVATE)
        val userReduceMotion = uiPrefs.getBoolean("reduce_motion_enabled", false)
        val editionTheme = com.example.ui.theme.AppEditionTheme.fromId(
            uiPrefs.getString("edition_theme_id", com.example.ui.theme.AppEditionTheme.DR_DOOM.id)
        )

        val shieldSeed = generateLivingNetworkSeed()

        setContent {
            val payload = payloadState ?: extractPayload(intent)
            ProvideMotionSettings(userReduceMotion = userReduceMotion) {
                RegenerationTheme(darkTheme = true, edition = editionTheme) {
                    val activeEdition = LocalEditionTheme.current
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(if (activeEdition.isImperialArmorBackdrop) activeEdition.backgroundVoid else BlockerPalette.VoidBlack)
                    ) {
                        LivingHeartBackgroundLayer(
                            networkSeed = shieldSeed,
                            modifier = Modifier.fillMaxSize()
                        )
                        BlockShieldScreen(
                            packageNameBlocked = payload.packageNameBlocked,
                            appLabel = payload.appLabel,
                            sessionName = payload.sessionName,
                            protectionMode = payload.protectionMode,
                            reasonDetail = payload.reasonDetail,
                            strictMode = payload.strictMode,
                            cooldownSeconds = payload.cooldownSeconds,
                            initialRemainingLockMs = payload.remainingLockMs,
                            onOverrideAttemptInitiated = {
                                policyStore.recordOverrideAttempt()
                                val appCtx = applicationContext
                                val now = System.currentTimeMillis()
                                val todayIso = UsageStatsEngine.todayIso()
                                lifecycleScope.launch(Dispatchers.IO) {
                                    runCatching {
                                        RegenerationLocalDatabase.getInstance(appCtx).blockerDao().insertAuditEvent(
                                            LocalBlockAuditEntity(
                                                id = UUID.randomUUID().toString(),
                                                eventType = "OVERRIDE_ATTEMPT",
                                                packageName = payload.packageNameBlocked,
                                                appLabel = payload.appLabel,
                                                reason = if (payload.strictMode) {
                                                    "Strict Mode emergency override initiated"
                                                } else {
                                                    "Override initiated"
                                                },
                                                durationMinutes = 0L,
                                                dateIso = todayIso,
                                                timestampMs = now
                                            )
                                        )
                                    }
                                }
                            },
                            onReturnToHome = { navigateToHomeLauncher() },
                            onReturnToRegeneration = {
                                BlockerRuntimeState.dismissOverlayIfShowing()
                                val mainIntent = Intent(this@BlockShieldActivity, MainActivity::class.java).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                                }
                                startActivity(mainIntent)
                                finish()
                            },
                            onConfirmEmergencyOverride = { reason ->
                                BlockerRuntimeState.dismissOverlayIfShowing()
                                policyStore.grantTemporaryOverride(payload.packageNameBlocked, durationMinutes = 5)
                                policyStore.enqueueAuditEvent(
                                    PendingAuditEvent(
                                        eventType = "OVERRIDE_USED",
                                        packageName = payload.packageNameBlocked,
                                        appLabel = payload.appLabel,
                                        reason = reason.ifBlank { "Emergency 5-minute override" },
                                        durationMinutes = 5L
                                    )
                                )
                                val appCtx = applicationContext
                                val now = System.currentTimeMillis()
                                val todayIso = UsageStatsEngine.todayIso()
                                lifecycleScope.launch(Dispatchers.IO) {
                                    runCatching {
                                        RegenerationLocalDatabase.getInstance(appCtx).blockerDao().insertAuditEvent(
                                            LocalBlockAuditEntity(
                                                id = UUID.randomUUID().toString(),
                                                eventType = "OVERRIDE_USED",
                                                packageName = payload.packageNameBlocked,
                                                appLabel = payload.appLabel,
                                                reason = reason.ifBlank { "Emergency 5-minute override" },
                                                durationMinutes = 5L,
                                                dateIso = todayIso,
                                                timestampMs = now
                                            )
                                        )
                                    }
                                }
                                val launchIntent = packageManager.getLaunchIntentForPackage(payload.packageNameBlocked)
                                if (launchIntent != null) {
                                    startActivity(launchIntent)
                                }
                                finish()
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        payloadState = extractPayload(intent)
    }

    override fun onResume() {
        super.onResume()
        BlockerRuntimeState.setShieldActivityForeground(true)
        // Hand off seamlessly from the instant Accessibility overlay to this full interactive shield
        BlockerRuntimeState.dismissOverlayIfShowing()

        val blockedPkg = payloadState?.packageNameBlocked.orEmpty()
        if (blockedPkg.isNotBlank()) {
            val policyStore = BlockerPolicyStore(applicationContext)
            val rule = policyStore.readAppRules().firstOrNull { it.packageName == blockedPkg }
            val nonLimitDecision = policyStore.evaluatePackage(blockedPkg, todayUsedMillis = 0L)
            if (!nonLimitDecision.shouldBlock) {
                if (rule != null && rule.dailyLimitMinutes > 0L) {
                    val appCtx = applicationContext
                    lifecycleScope.launch(Dispatchers.IO) {
                        val todayUsedMs = UsageStatsEngine.queryTodayPackageUsageMillis(appCtx, blockedPkg)
                        val limitDecision = policyStore.evaluatePackage(blockedPkg, todayUsedMs)
                        if (!limitDecision.shouldBlock) {
                            launch(Dispatchers.Main) { finish() }
                        }
                    }
                } else {
                    finish()
                }
            }
        }
    }

    override fun onPause() {
        BlockerRuntimeState.setShieldActivityForeground(false)
        super.onPause()
    }

    override fun onDestroy() {
        BlockerRuntimeState.setShieldActivityForeground(false)
        super.onDestroy()
    }

    companion object {
        const val EXTRA_PACKAGE_NAME = "extra_pkg"
        const val EXTRA_APP_LABEL = "extra_app_label"
        const val EXTRA_SESSION_NAME = "extra_session_name"
        const val EXTRA_PROTECTION_MODE = "extra_protection_mode"
        const val EXTRA_REASON_TITLE = "extra_reason_title"
        const val EXTRA_REASON_DETAIL = "extra_reason_detail"
        const val EXTRA_STRICT_MODE = "extra_strict_mode"
        const val EXTRA_COOLDOWN_SECONDS = "extra_cooldown_seconds"
        const val EXTRA_REMAINING_LOCK_MS = "extra_remaining_lock_ms"
    }
}

@Composable
private fun BlockShieldScreen(
    packageNameBlocked: String,
    appLabel: String,
    sessionName: String,
    protectionMode: String,
    reasonDetail: String,
    strictMode: Boolean,
    cooldownSeconds: Int,
    initialRemainingLockMs: Long,
    onOverrideAttemptInitiated: () -> Unit,
    onReturnToHome: () -> Unit,
    onReturnToRegeneration: () -> Unit,
    onConfirmEmergencyOverride: (String) -> Unit
) {
    val phrase = stringResource(R.string.override_phrase)
    val motion = LocalMotionSettings.current
    val haptic = LocalHapticFeedback.current
    var remainingLockMs by remember(packageNameBlocked, initialRemainingLockMs) {
        mutableLongStateOf(initialRemainingLockMs)
    }
    // Stage 0 = Shield Locked, Stage 1 = Strict Disclosure Gate (Strict Mode only), Stage 2 = Cooldown + Phrase Form
    var overrideStage by remember(packageNameBlocked) { mutableIntStateOf(0) }
    var strictAcknowledged by remember(packageNameBlocked) { mutableStateOf(false) }
    var cooldownLeft by remember(packageNameBlocked, cooldownSeconds) { mutableIntStateOf(cooldownSeconds) }
    var typedPhrase by remember(packageNameBlocked) { mutableStateOf("") }
    var overrideReason by remember(packageNameBlocked) { mutableStateOf("") }

    // Prevent hardware/gesture Back press from returning to the blocked application
    BackHandler(enabled = true) {
        onReturnToHome()
    }

    // Immediate non-blocking tactile feedback when shield intercepts a restricted launch
    LaunchedEffect(packageNameBlocked) {
        triggerMilestoneHaptic(haptic, motion, strong = true)
    }

    LaunchedEffect(remainingLockMs) {
        if (remainingLockMs > 0L) {
            delay(1000L)
            remainingLockMs = (remainingLockMs - 1000L).coerceAtLeast(0L)
        }
    }

    LaunchedEffect(overrideStage, cooldownLeft) {
        if (overrideStage == 2 && cooldownLeft > 0) {
            delay(1000L)
            cooldownLeft -= 1
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = BlockerPalette.TextPrimary,
        unfocusedTextColor = BlockerPalette.TextPrimary,
        focusedBorderColor = BlockerPalette.CrimsonAccent,
        unfocusedBorderColor = BlockerPalette.BorderMuted,
        focusedLabelColor = BlockerPalette.TextSecondary,
        unfocusedLabelColor = BlockerPalette.TextMuted,
        cursorColor = BlockerPalette.CrimsonAccent,
        focusedContainerColor = BlockerPalette.SurfaceBase,
        unfocusedContainerColor = BlockerPalette.SurfaceBase
    )

    Scaffold(
        containerColor = Color.Transparent
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Column(
                modifier = Modifier.widthIn(max = 460.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val edition = LocalEditionTheme.current
                // Minimal REGENERATION identity header
                if (edition.isImperialArmorBackdrop) {
                    ImperialEmblem(size = 44.dp, enableBreathing = true)
                    Spacer(Modifier.height(10.dp))
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = if (edition.isImperialArmorBackdrop) edition.dangerAccent else BlockerPalette.CrimsonAccent,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "REGENERATION",
                        fontFamily = MonoFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 3.2.sp,
                        color = if (edition.isImperialArmorBackdrop) edition.darkColorScheme.onSurfaceVariant else BlockerPalette.TextSecondary
                    )
                }

                Spacer(Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .width(44.dp)
                        .height(1.5.dp)
                        .background(if (edition.isImperialArmorBackdrop) edition.primaryAccent else BlockerPalette.CrimsonDark)
                )

                Spacer(Modifier.height(22.dp))

                // Blocked application identity card
                BlockerCard(
                    modifier = Modifier.fillMaxWidth(),
                    elevated = true,
                    contentPadding = 20.dp,
                    borderColor = BlockerPalette.CrimsonDark.copy(alpha = 0.65f)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // App icon + protection status tags
                        Surface(
                            color = BlockerPalette.SurfaceBase,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, BlockerPalette.BorderMuted)
                        ) {
                            Box(
                                modifier = Modifier.padding(10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                InstalledAppIcon(
                                    packageName = packageNameBlocked,
                                    appLabel = appLabel,
                                    size = 48.dp
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BlockerTag(
                                label = "ACCESS BLOCKED",
                                accentColor = BlockerPalette.CrimsonAccent,
                                showDot = true
                            )
                            BlockerTag(
                                label = protectionMode,
                                accentColor = if (strictMode) BlockerPalette.CrimsonAccent else BlockerPalette.TextSecondary
                            )
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = appLabel,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = BlockerPalette.TextPrimary,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = reasonDetail,
                                style = MaterialTheme.typography.bodyMedium,
                                color = BlockerPalette.TextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }

                        BlockerHairlineDivider()

                        // Remaining lock duration & session metadata
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            BlockerOverline(
                                text = if (remainingLockMs > 0L) "REMAINING LOCK DURATION" else "PROTECTION RULE"
                            )
                            if (remainingLockMs > 0L) {
                                val totalSec = remainingLockMs / 1000L
                                val hrs = totalSec / 3600
                                val mins = (totalSec % 3600) / 60
                                val secs = totalSec % 60
                                Text(
                                    text = String.format(Locale.US, "%02d:%02d:%02d", hrs, mins, secs),
                                    fontFamily = MonoFontFamily,
                                    fontSize = 30.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 1.sp,
                                    color = BlockerPalette.TextPrimary,
                                    modifier = Modifier.testTag("shield_remaining_timer")
                                )
                            } else {
                                Text(
                                    text = sessionName.ifBlank { protectionMode },
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = BlockerPalette.TextPrimary,
                                    textAlign = TextAlign.Center
                                )
                            }
                            if (remainingLockMs > 0L && sessionName.isNotBlank() &&
                                !sessionName.equals(protectionMode, ignoreCase = true)
                            ) {
                                Text(
                                    text = sessionName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BlockerPalette.TextMuted,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                // Primary action: Return to Home
                BlockerPrimaryButton(
                    text = "Return to Home",
                    onClick = {
                        triggerMilestoneHaptic(haptic, motion, strong = false)
                        onReturnToHome()
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Home,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("shield_return_home_button")
                )

                Spacer(Modifier.height(10.dp))

                // Secondary action: Open REGENERATION
                BlockerSecondaryButton(
                    text = "Open REGENERATION",
                    onClick = {
                        triggerMilestoneHaptic(haptic, motion, strong = false)
                        onReturnToRegeneration()
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("shield_return_button")
                )

                Spacer(Modifier.height(12.dp))

                // Preserved deliberate emergency override flow
                AnimatedContent(
                    targetState = overrideStage,
                    transitionSpec = {
                        if (motion.reduceMotion) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        else fadeIn(tween(200)) togetherWith fadeOut(tween(150))
                    },
                    label = "shield_override_stage_transition",
                    modifier = Modifier.fillMaxWidth()
                ) { stage ->
                    when (stage) {
                        0 -> {
                            TextButton(
                                onClick = {
                                    onOverrideAttemptInitiated()
                                    overrideStage = if (strictMode) 1 else 2
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag(
                                        if (strictMode) "shield_strict_emergency_link"
                                        else "shield_begin_override_button"
                                    )
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.WarningAmber,
                                    contentDescription = "Emergency override",
                                    tint = BlockerPalette.TextMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (strictMode) {
                                        "Strict Mode • Emergency Access Only"
                                    } else {
                                        "Emergency Override (${cooldownSeconds}s friction)"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = BlockerPalette.TextMuted
                                )
                            }
                        }

                        1 -> {
                            BlockerCard(
                                modifier = Modifier.fillMaxWidth(),
                                elevated = true,
                                contentPadding = 16.dp,
                                borderColor = BlockerPalette.CrimsonDark
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    BlockerOverline(
                                        text = "STRICT MODE DELIBERATE CONFIRMATION",
                                        color = BlockerPalette.CrimsonAccent
                                    )
                                    Text(
                                        text = "Easy override is disabled during Strict Mode. Emergency calls, dialer, accessibility tools, and essential system functions remain accessible without overriding.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = BlockerPalette.TextSecondary
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { strictAcknowledged = !strictAcknowledged }
                                            .padding(vertical = 2.dp)
                                    ) {
                                        Checkbox(
                                            checked = strictAcknowledged,
                                            onCheckedChange = { strictAcknowledged = it },
                                            colors = CheckboxDefaults.colors(
                                                checkedColor = BlockerPalette.CrimsonAccent,
                                                uncheckedColor = BlockerPalette.TextMuted,
                                                checkmarkColor = BlockerPalette.TextPrimary
                                            ),
                                            modifier = Modifier.testTag("shield_strict_ack_checkbox")
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "I have a genuine emergency and accept that breaking Strict Mode is logged.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = BlockerPalette.TextPrimary
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        BlockerSecondaryButton(
                                            text = "Stay Locked",
                                            onClick = {
                                                strictAcknowledged = false
                                                overrideStage = 0
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                        Button(
                                            onClick = { overrideStage = 2 },
                                            enabled = strictAcknowledged,
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = BlockerPalette.CrimsonAccent,
                                                contentColor = BlockerPalette.TextPrimary,
                                                disabledContainerColor = BlockerPalette.SurfaceBase,
                                                disabledContentColor = BlockerPalette.TextMuted
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("shield_strict_proceed_button")
                                        ) {
                                            Text("Proceed (${cooldownSeconds}s)")
                                        }
                                    }
                                }
                            }
                        }

                        else -> {
                            BlockerCard(
                                modifier = Modifier.fillMaxWidth(),
                                elevated = true,
                                contentPadding = 16.dp,
                                borderColor = BlockerPalette.BorderMuted
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    BlockerOverline(
                                        text = if (strictMode) {
                                            "STRICT MODE EMERGENCY OVERRIDE"
                                        } else {
                                            "DELIBERATE FRICTION OVERRIDE"
                                        },
                                        color = BlockerPalette.CrimsonAccent
                                    )
                                    Text(
                                        text = if (cooldownLeft > 0) {
                                            "Wait ${cooldownLeft}s to verify this is an intentional exception. This override attempt is logged."
                                        } else {
                                            "Cooldown complete. Type the exact commitment phrase below and state your reason for a 5-minute emergency pass."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = BlockerPalette.TextSecondary
                                    )
                                    Surface(
                                        color = BlockerPalette.SurfaceBase,
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, BlockerPalette.BorderSubtle),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = phrase,
                                            fontFamily = MonoFontFamily,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = BlockerPalette.TextPrimary,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                        )
                                    }
                                    OutlinedTextField(
                                        value = typedPhrase,
                                        onValueChange = { typedPhrase = it },
                                        label = { Text("Type commitment phrase") },
                                        singleLine = true,
                                        colors = fieldColors,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("shield_override_phrase_input")
                                    )
                                    OutlinedTextField(
                                        value = overrideReason,
                                        onValueChange = { overrideReason = it },
                                        label = { Text("Reason for override (logged)") },
                                        singleLine = true,
                                        colors = fieldColors,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("shield_override_reason_input")
                                    )
                                    val phraseMatches = typedPhrase.trim().equals(phrase, ignoreCase = true)
                                    val minReasonLen = if (strictMode) 5 else 3
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        BlockerSecondaryButton(
                                            text = "Cancel",
                                            onClick = {
                                                overrideStage = 0
                                                typedPhrase = ""
                                                overrideReason = ""
                                            },
                                            modifier = Modifier.weight(0.85f)
                                        )
                                        Button(
                                            onClick = { onConfirmEmergencyOverride(overrideReason.trim()) },
                                            enabled = cooldownLeft == 0 && phraseMatches && overrideReason.trim().length >= minReasonLen,
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = BlockerPalette.CrimsonAccent,
                                                contentColor = BlockerPalette.TextPrimary,
                                                disabledContainerColor = BlockerPalette.SurfaceBase,
                                                disabledContentColor = BlockerPalette.TextMuted
                                            ),
                                            modifier = Modifier
                                                .weight(1.15f)
                                                .height(48.dp)
                                                .testTag("shield_confirm_override_button")
                                        ) {
                                            Text(
                                                if (cooldownLeft > 0) "Wait ${cooldownLeft}s..."
                                                else "5-Min Pass"
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Safety boundary footer
                Surface(
                    color = BlockerPalette.SurfaceBase,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, BlockerPalette.BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Security,
                            contentDescription = "Safety boundary",
                            tint = BlockerPalette.TextMuted,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Emergency calling, dialer, accessibility tools, and essential device functions are never blocked.",
                            style = MaterialTheme.typography.labelSmall,
                            color = BlockerPalette.TextMuted
                        )
                    }
                }
            }
        }
    }
}
