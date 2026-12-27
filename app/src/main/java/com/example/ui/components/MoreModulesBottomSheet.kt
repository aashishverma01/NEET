package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.DangerRed
import com.example.ui.theme.LocalEditionTheme
import com.example.ui.theme.ProductivityGreen
import com.example.ui.theme.TurquoiseAccent
import com.example.ui.theme.WarningAmber

/**
 * Canonical module catalog displayed in the two-column "All REGENERATION Modules" bottom sheet.
 * Every entry routes directly to an existing REGENERATION screen/sub-section without duplicating pages.
 */
enum class RegenerationModule(
    val titleRes: Int,
    val icon: ImageVector,
    val accent: Color,
    val tagKey: String
) {
    DASHBOARD(R.string.module_dashboard, RegenerationIcons.Home, CyanAccent, "dashboard"),
    SCREEN_TIME(R.string.module_screen_time, RegenerationIcons.ScreenTime, CyanAccent, "screen_time"),
    APP_BLOCKER(R.string.module_app_blocker, RegenerationIcons.BlockShield, DangerRed, "app_blocker"),
    FOCUS_MODE(R.string.module_focus_mode, RegenerationIcons.FocusTimer, ProductivityGreen, "focus_mode"),
    STUDY_MODE(R.string.module_study_mode, RegenerationIcons.Study, TurquoiseAccent, "study_mode"),
    NEET_LIBRARY(R.string.module_neet_library, RegenerationIcons.Study, TurquoiseAccent, "neet_library"),
    DIGITAL_DETOX(R.string.module_digital_detox, RegenerationIcons.Detox, WarningAmber, "digital_detox"),
    HABITS(R.string.module_habits, RegenerationIcons.Habits, ProductivityGreen, "habits"),
    DEEP_LOCK(R.string.module_deep_lock, RegenerationIcons.DeepLock, DangerRed, "deep_lock"),
    BEHAVIOURAL_ANALYTICS(R.string.module_behavioural_analytics, RegenerationIcons.Analytics, CyanAccent, "behavioural_analytics"),
    AI_COACH(R.string.module_ai_coach, RegenerationIcons.AiCoach, TurquoiseAccent, "ai_coach"),
    DEVICE_INTEGRATION(R.string.module_device_integration, RegenerationIcons.Settings, CyanAccent, "device_integration")
}

/**
 * Premium two-column "All REGENERATION Modules" bottom sheet overlay.
 *
 * - Occupies ~65–75% of screen height (adapting gracefully with internal grid scrolling on small screens)
 * - Blocks background scrolling and dismisses on outside tap, drag-down, close button, or Android back button
 * - Smooth slide-up & fade animation respecting [LocalMotionSettings]
 */
@Composable
fun MoreModulesBottomSheet(
    visible: Boolean,
    activeModule: RegenerationModule,
    onSelectModule: (RegenerationModule) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val motion = LocalMotionSettings.current
    val haptic = LocalHapticFeedback.current

    // Dismiss sheet cleanly on Android hardware/gesture Back press
    BackHandler(enabled = visible) {
        onDismiss()
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val maxSheetHeight = (maxHeight * 0.74f).coerceAtLeast(360.dp)
        val minSheetHeight = (maxHeight * 0.65f).coerceAtMost(maxSheetHeight)

        // Dimmed backdrop scrim that intercepts ALL taps & vertical drags (100% blocks background scroll)
        AnimatedVisibility(
            visible = visible,
            enter = if (motion.reduceMotion) fadeIn(tween(0)) else fadeIn(tween(220, easing = FastOutSlowInEasing)),
            exit = if (motion.reduceMotion) fadeOut(tween(0)) else fadeOut(tween(180))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.70f))
                    .pointerInput(Unit) {
                        detectVerticalDragGestures { change, _ ->
                            change.consume()
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures { onDismiss() }
                    }
                    .testTag("more_sheet_scrim")
            )
        }

        // Slide-up dark bottom sheet panel with live drag-to-dismiss feedback
        AnimatedVisibility(
            visible = visible,
            enter = if (motion.reduceMotion) {
                fadeIn(tween(0))
            } else {
                slideInVertically(
                    animationSpec = tween(260, easing = FastOutSlowInEasing),
                    initialOffsetY = { it }
                ) + fadeIn(tween(200))
            },
            exit = if (motion.reduceMotion) {
                fadeOut(tween(0))
            } else {
                slideOutVertically(
                    animationSpec = tween(210, easing = FastOutSlowInEasing),
                    targetOffsetY = { it }
                ) + fadeOut(tween(160))
            },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            var dragOffsetPx by remember(visible) { mutableFloatStateOf(0f) }
            val animatedDragY by animateFloatAsState(
                targetValue = dragOffsetPx,
                animationSpec = spring(
                    dampingRatio = 0.85f,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "more_sheet_drag_offset"
            )

            Surface(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .heightIn(min = minSheetHeight, max = maxSheetHeight)
                    .graphicsLayer {
                        translationY = animatedDragY.coerceAtLeast(0f)
                    }
                    // Consume taps & stray drags inside the sheet so nothing leaks to background
                    .pointerInput(Unit) {
                        detectTapGestures { }
                    }
                    .testTag("more_modules_bottom_sheet"),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                color = LocalEditionTheme.current.cardBottom.copy(alpha = 0.98f),
                border = BorderStroke(1.dp, LocalEditionTheme.current.cardBorder.copy(alpha = 0.85f)),
                shadowElevation = 16.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                ) {
                    // Drag handle + live swipe-down gesture zone
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(Unit) {
                                detectVerticalDragGestures(
                                    onDragEnd = {
                                        if (dragOffsetPx > 110f) {
                                            onDismiss()
                                        }
                                        dragOffsetPx = 0f
                                    },
                                    onDragCancel = { dragOffsetPx = 0f }
                                ) { change, dragAmount ->
                                    change.consume()
                                    dragOffsetPx = (dragOffsetPx + dragAmount).coerceAtLeast(0f)
                                }
                            }
                            .padding(top = 10.dp, bottom = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .width(40.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f))
                        )
                    }

                    // Header: "All REGENERATION Modules" + Close button
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 10.dp, top = 4.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.more_modules_sheet_title),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.2.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        IconButton(
                            onClick = {
                                triggerMilestoneHaptic(haptic, motion, strong = false)
                                onDismiss()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("more_sheet_close_button")
                        ) {
                            val edition = LocalEditionTheme.current
                            Surface(
                                shape = CircleShape,
                                color = edition.metallicSurface.copy(alpha = 0.88f),
                                border = BorderStroke(1.dp, edition.gunmetalBorder.copy(alpha = 0.80f)),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = stringResource(R.string.more_modules_close),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(
                        thickness = 1.dp,
                        color = LocalEditionTheme.current.gunmetalBorder.copy(alpha = 0.55f)
                    )

                    // Two-column scrollable grid of all 12 compact module cards
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(
                            items = RegenerationModule.entries,
                            key = { it.name }
                        ) { module ->
                            val selected = module == activeModule
                            ModuleGridCard(
                                module = module,
                                selected = selected,
                                onClick = {
                                    triggerMilestoneHaptic(haptic, motion, strong = false)
                                    onSelectModule(module)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModuleGridCard(
    module: RegenerationModule,
    selected: Boolean,
    onClick: () -> Unit
) {
    val edition = LocalEditionTheme.current
    val label = stringResource(module.titleRes)
    val cardColor = if (selected) {
        edition.metallicSurface.copy(alpha = 0.96f)
    } else {
        edition.cardTop.copy(alpha = 0.86f)
    }
    val borderColor = if (selected) {
        edition.primaryAccent.copy(alpha = 0.82f)
    } else {
        edition.gunmetalBorder.copy(alpha = 0.70f)
    }
    val resolvedAccent = if (edition.isImperialArmorBackdrop) {
        when (module.accent) {
            CyanAccent, ProductivityGreen -> edition.primaryAccent
            TurquoiseAccent -> edition.secondaryAccent
            WarningAmber -> edition.bevelHighlightColor ?: edition.tertiaryAccent
            DangerRed -> edition.dangerAccent
            else -> module.accent
        }
    } else {
        module.accent
    }
    val iconTint = if (selected) edition.secondaryAccent else resolvedAccent
    val cardRadius = if (edition.isImperialArmorBackdrop) 12.dp else 14.dp

    Surface(
        shape = RoundedCornerShape(cardRadius),
        color = cardColor,
        border = BorderStroke(if (selected) 1.25.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .height(76.dp)
            .clip(RoundedCornerShape(cardRadius))
            .tactileClickable(onClick = onClick)
            .testTag("more_module_card_${module.tagKey}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = iconTint.copy(alpha = if (selected) 0.20f else 0.12f),
                border = BorderStroke(
                    width = 1.dp,
                    color = iconTint.copy(alpha = if (selected) 0.45f else 0.22f)
                ),
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = module.icon,
                        contentDescription = label,
                        tint = iconTint,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        lineHeight = 17.sp
                    ),
                    color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (selected) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(edition.secondaryAccent)
                )
            }
        }
    }
}
