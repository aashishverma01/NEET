package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.blocker.BlockerEnforcementStatus
import com.example.ui.components.LocalMotionSettings
import com.example.ui.components.drawImperialCornerBrackets

/**
 * Dedicated REGENERATION App Blocker visual identity tokens.
 * Strict pitch-black & dark-charcoal minimalism with restrained dark-red technical accents.
 * Zero neon, zero gradients, zero glassmorphism.
 */
object BlockerPalette {
    val VoidBlack = Color(0xFF000000)
    val SurfaceBase = Color(0xFF0A0A0A)
    val SurfaceElevated = Color(0xFF111111)
    val SurfaceHighest = Color(0xFF181818)
    val SurfaceTrack = Color(0xFF1E1E1E)

    val CrimsonDark = Color(0xFF8B1E2D)
    val CrimsonAccent = Color(0xFFC6283D)
    val CrimsonTint = Color(0x1AC6283D)
    val CrimsonSurface = Color(0xFF17090C)

    val TextPrimary = Color(0xFFF2F5F2)
    val TextSecondary = Color(0xFFAAB5AE)
    val TextMuted = Color(0xFF7F8B84)

    val BorderSubtle = Color(0xFF1E2623)
    val BorderMuted = Color(0xFF333D39)
    val BorderCrimson = Color(0x668B1E2D)

    // Restrained low-chroma semantic indicators (never neon)
    val StatusVerified = Color(0xFF3E9C6F)
    val StatusVerifiedTint = Color(0x1A3E9C6F)
    val StatusCaution = Color(0xFFC4923A)
    val StatusCautionTint = Color(0x1AC4923A)
    val StatusNeutral = Color(0xFF7A7A7A)
}

fun blockerStatusTone(status: BlockerEnforcementStatus): Color = when (status) {
    BlockerEnforcementStatus.ACTIVE -> BlockerPalette.CrimsonAccent
    BlockerEnforcementStatus.SCHEDULED -> BlockerPalette.StatusCaution
    BlockerEnforcementStatus.INACTIVE -> BlockerPalette.TextSecondary
    BlockerEnforcementStatus.PERMISSION_REQUIRED -> BlockerPalette.StatusCaution
    BlockerEnforcementStatus.SERVICE_UNAVAILABLE -> BlockerPalette.CrimsonAccent
}

@Composable
fun blockerSwitchColors(): androidx.compose.material3.SwitchColors {
    val edition = LocalEditionTheme.current
    if (edition.isImperialArmorBackdrop) {
        return SwitchDefaults.colors(
            checkedThumbColor = edition.darkColorScheme.onBackground,
            checkedTrackColor = edition.primaryAccent,
            checkedBorderColor = edition.secondaryAccent,
            uncheckedThumbColor = edition.darkColorScheme.onSurfaceVariant,
            uncheckedTrackColor = edition.metallicSurface,
            uncheckedBorderColor = edition.gunmetalBorder,
            disabledCheckedThumbColor = edition.darkColorScheme.onSurfaceVariant,
            disabledCheckedTrackColor = edition.primaryAccent.copy(alpha = 0.40f),
            disabledUncheckedThumbColor = BlockerPalette.TextMuted,
            disabledUncheckedTrackColor = edition.cardBottom
        )
    }
    return SwitchDefaults.colors(
        checkedThumbColor = BlockerPalette.TextPrimary,
        checkedTrackColor = BlockerPalette.CrimsonDark,
        checkedBorderColor = BlockerPalette.CrimsonAccent,
        uncheckedThumbColor = BlockerPalette.TextSecondary,
        uncheckedTrackColor = BlockerPalette.SurfaceHighest,
        uncheckedBorderColor = BlockerPalette.BorderMuted,
        disabledCheckedThumbColor = BlockerPalette.TextSecondary,
        disabledCheckedTrackColor = BlockerPalette.CrimsonDark.copy(alpha = 0.45f),
        disabledUncheckedThumbColor = BlockerPalette.TextMuted,
        disabledUncheckedTrackColor = BlockerPalette.SurfaceBase
    )
}

/**
 * Disciplined, flat dark-charcoal card with crisp 1dp border and zero glow or gradients.
 * Slightly translucent (94%) only over the subtle nerve-network background while preserving readability.
 */
@Composable
fun BlockerCard(
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
    highlighted: Boolean = false,
    borderColor: Color? = null,
    containerColor: Color? = null,
    cornerRadius: Dp = 12.dp,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val edition = LocalEditionTheme.current
    val isImperial = edition.isImperialArmorBackdrop
    val motion = LocalMotionSettings.current
    val resolvedBg = containerColor ?: when {
        highlighted && isImperial -> edition.metallicSurface.copy(alpha = 0.96f)
        highlighted -> BlockerPalette.CrimsonSurface.copy(alpha = 0.96f)
        elevated && isImperial -> edition.cardElevatedTop.copy(alpha = 0.95f)
        elevated -> BlockerPalette.SurfaceElevated.copy(alpha = 0.96f)
        isImperial -> edition.cardTop.copy(alpha = 0.93f)
        else -> BlockerPalette.SurfaceBase.copy(alpha = 0.94f)
    }
    val resolvedBorder = borderColor ?: when {
        highlighted && isImperial -> edition.primaryAccent.copy(alpha = 0.72f)
        highlighted -> BlockerPalette.CrimsonDark.copy(alpha = 0.72f)
        isImperial -> edition.gunmetalBorder.copy(alpha = if (elevated) 0.95f else 0.75f)
        elevated -> BlockerPalette.BorderMuted
        else -> BlockerPalette.BorderSubtle
    }
    val animBorder by animateColorAsState(
        targetValue = resolvedBorder,
        animationSpec = if (motion.reduceMotion) tween(0) else tween(180),
        label = "blocker_card_border"
    )
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(cornerRadius),
        color = resolvedBg,
        border = BorderStroke(1.dp, animBorder),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (isImperial && (highlighted || elevated)) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    drawImperialCornerBrackets(
                        color = (edition.bevelHighlightColor ?: edition.tertiaryAccent).copy(alpha = if (highlighted) 0.62f else 0.34f),
                        lengthPx = 9.dp.toPx(),
                        strokeWidthPx = 1.dp.toPx(),
                        insetPx = 2.dp.toPx()
                    )
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(contentPadding),
                content = content
            )
        }
    }
}

/**
 * Compact, sharp technical status pill without pulsing loops or neon halos.
 */
@Composable
fun BlockerTag(
    label: String,
    accentColor: Color = BlockerPalette.CrimsonAccent,
    showDot: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = accentColor.copy(alpha = 0.13f),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.38f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (showDot) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
            }
            Text(
                text = label.uppercase(),
                fontFamily = MonoFontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.7.sp,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun BlockerSectionHeader(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = BlockerPalette.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = BlockerPalette.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
fun BlockerOverline(
    text: String,
    color: Color = BlockerPalette.TextMuted,
    modifier: Modifier = Modifier
) {
    Text(
        text = text.uppercase(),
        fontFamily = MonoFontFamily,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.1.sp,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

@Composable
fun BlockerHairlineDivider(modifier: Modifier = Modifier) {
    val edition = LocalEditionTheme.current
    HorizontalDivider(
        modifier = modifier,
        thickness = 1.dp,
        color = if (edition.isImperialArmorBackdrop) edition.gunmetalBorder.copy(alpha = 0.45f) else BlockerPalette.BorderSubtle
    )
}

@Composable
fun BlockerPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    crimson: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    val edition = LocalEditionTheme.current
    val isImperial = edition.isImperialArmorBackdrop
    val activeBg = when {
        crimson && isImperial -> edition.dangerAccent
        crimson -> BlockerPalette.CrimsonDark
        isImperial -> edition.primaryAccent
        else -> BlockerPalette.SurfaceHighest
    }
    val activeBorder = when {
        !enabled && isImperial -> edition.gunmetalBorder.copy(alpha = 0.45f)
        !enabled -> BlockerPalette.BorderSubtle
        crimson && isImperial -> edition.dangerAccent.copy(alpha = 0.85f)
        crimson -> BlockerPalette.CrimsonAccent.copy(alpha = 0.7f)
        isImperial -> edition.secondaryAccent.copy(alpha = 0.72f)
        else -> BlockerPalette.BorderMuted
    }
    val activeFg = if (!crimson && isImperial) edition.darkColorScheme.onPrimary else BlockerPalette.TextPrimary
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = activeBg,
            contentColor = activeFg,
            disabledContainerColor = if (isImperial) edition.metallicSurface else BlockerPalette.SurfaceElevated,
            disabledContentColor = BlockerPalette.TextMuted
        ),
        border = BorderStroke(
            width = 1.dp,
            color = activeBorder
        ),
        modifier = modifier.height(48.dp)
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = activeFg
            )
            Spacer(Modifier.width(8.dp))
        } else if (leadingIcon != null) {
            leadingIcon()
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun BlockerSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    destructive: Boolean = false,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    val edition = LocalEditionTheme.current
    val isImperial = edition.isImperialArmorBackdrop
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (isImperial) edition.metallicSurface else BlockerPalette.SurfaceElevated,
            contentColor = when {
                destructive && isImperial -> edition.dangerAccent
                destructive -> BlockerPalette.CrimsonAccent
                else -> BlockerPalette.TextPrimary
            },
            disabledContentColor = BlockerPalette.TextMuted
        ),
        border = BorderStroke(
            width = 1.dp,
            color = when {
                !enabled -> BlockerPalette.BorderSubtle
                destructive && isImperial -> edition.dangerAccent.copy(alpha = 0.72f)
                destructive -> BlockerPalette.CrimsonDark.copy(alpha = 0.75f)
                isImperial -> edition.gunmetalBorder
                else -> BlockerPalette.BorderMuted
            }
        ),
        modifier = modifier.height(48.dp)
    ) {
        if (leadingIcon != null) {
            leadingIcon()
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun BlockerConfirmationDialog(
    title: String,
    body: String,
    confirmLabel: String,
    dismissLabel: String = "Cancel",
    destructive: Boolean = false,
    confirmTestTag: String = "blocker_confirm_dialog_ok",
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    extraContent: (@Composable ColumnScope.() -> Unit)? = null
) {
    val edition = LocalEditionTheme.current
    val isImperial = edition.isImperialArmorBackdrop
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (isImperial) edition.cardElevatedTop else BlockerPalette.SurfaceElevated,
        titleContentColor = BlockerPalette.TextPrimary,
        textContentColor = BlockerPalette.TextSecondary,
        shape = RoundedCornerShape(if (isImperial) 12.dp else 14.dp),
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = BlockerPalette.TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = BlockerPalette.TextSecondary
                )
                extraContent?.invoke(this)
            }
        },
        confirmButton = {
            BlockerPrimaryButton(
                text = confirmLabel,
                onClick = onConfirm,
                crimson = destructive,
                modifier = Modifier.testTag(confirmTestTag)
            )
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(48.dp)
            ) {
                Text(dismissLabel, color = BlockerPalette.TextSecondary)
            }
        }
    )
}
