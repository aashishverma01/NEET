package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppBlockRule
import com.example.ui.components.InstalledAppIcon
import com.example.ui.theme.BlockerHairlineDivider
import com.example.ui.theme.BlockerOverline
import com.example.ui.theme.BlockerPalette
import com.example.ui.theme.BlockerPrimaryButton
import com.example.ui.theme.BlockerSecondaryButton
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.blockerSwitchColors
import java.util.Locale

@Composable
fun AppRuleEditorDialog(
    initialRule: AppBlockRule,
    isProtectedByStrictOrDeepLock: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (AppBlockRule) -> Unit,
    onTempBlock: (Int) -> Unit
) {
    var blocked by remember { mutableStateOf(initialRule.blocked) }
    var strictMode by remember { mutableStateOf(initialRule.strictMode) }
    var studySessionBlock by remember { mutableStateOf(initialRule.studySessionBlock) }
    var dailyLimit by remember { mutableFloatStateOf(initialRule.dailyLimitMinutes.toFloat().coerceIn(0f, 240f)) }
    var cooldown by remember {
        mutableFloatStateOf(
            initialRule.cooldownSeconds.toFloat().coerceIn(if (initialRule.strictMode) 45f else 5f, 180f)
        )
    }
    var scheduleEnabled by remember { mutableStateOf(initialRule.scheduleEnabled) }
    var startHour by remember { mutableFloatStateOf((initialRule.scheduleStartMinute / 60L).toFloat().coerceIn(0f, 23f)) }
    var startMinute by remember { mutableFloatStateOf((initialRule.scheduleStartMinute % 60L).toFloat().coerceIn(0f, 59f)) }
    var endHour by remember { mutableFloatStateOf((initialRule.scheduleEndMinute / 60L).toFloat().coerceIn(0f, 23f)) }
    var endMinute by remember { mutableFloatStateOf((initialRule.scheduleEndMinute % 60L).toFloat().coerceIn(0f, 59f)) }
    var customTempMinutes by remember { mutableStateOf("45") }

    val initialDays = remember {
        initialRule.scheduleDaysCsv.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
    }
    val selectedDays = remember {
        mutableStateListOf<Int>().apply { addAll(if (initialDays.isEmpty()) (1..7) else initialDays) }
    }
    val dayLabels = listOf(1 to "S", 2 to "M", 3 to "T", 4 to "W", 5 to "T", 6 to "F", 7 to "S")
    val sliderColors = SliderDefaults.colors(
        thumbColor = BlockerPalette.CrimsonAccent,
        activeTrackColor = BlockerPalette.CrimsonDark,
        inactiveTrackColor = BlockerPalette.SurfaceTrack
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BlockerPalette.SurfaceElevated,
        shape = RoundedCornerShape(14.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                InstalledAppIcon(
                    packageName = initialRule.packageName,
                    appLabel = initialRule.appLabel,
                    size = 38.dp
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = initialRule.appLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = BlockerPalette.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = initialRule.packageName,
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = BlockerPalette.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isProtectedByStrictOrDeepLock) {
                    Surface(
                        color = BlockerPalette.CrimsonSurface,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, BlockerPalette.CrimsonDark),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Strict Mode / Deep Lock active: strengthening restrictions is allowed, while disabling active blocks requires deliberate emergency recovery.",
                            style = MaterialTheme.typography.bodySmall,
                            color = BlockerPalette.TextSecondary,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                RuleToggleRow(
                    title = "Block Always",
                    subtitle = "Restrict launches at any time",
                    checked = blocked,
                    onCheckedChange = { blocked = it }
                )

                RuleToggleRow(
                    title = "Focus Study Shield",
                    subtitle = "Auto-block when a Focus Mode session is active",
                    checked = studySessionBlock,
                    onCheckedChange = { studySessionBlock = it }
                )

                RuleToggleRow(
                    title = "Strict Rule Protection",
                    subtitle = "Requires min 45s emergency recovery to disable",
                    checked = strictMode,
                    onCheckedChange = {
                        strictMode = it
                        if (it && cooldown < 45f) cooldown = 45f
                    }
                )

                BlockerHairlineDivider()

                Text(
                    text = if (dailyLimit.toInt() == 0) "Daily Usage Limit: Off" else "Daily Usage Limit: ${dailyLimit.toInt()}m / day",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelMedium,
                    color = BlockerPalette.TextPrimary
                )
                Slider(
                    value = dailyLimit,
                    onValueChange = { dailyLimit = it },
                    valueRange = 0f..240f,
                    steps = 47,
                    colors = sliderColors
                )

                val minCooldown = if (strictMode) 45f else 5f
                val clampedCooldown = cooldown.coerceIn(minCooldown, 180f)
                Text(
                    text = "Override Friction Cooldown: ${clampedCooldown.toInt()}s",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelMedium,
                    color = BlockerPalette.TextSecondary
                )
                Slider(
                    value = clampedCooldown,
                    onValueChange = { cooldown = it },
                    valueRange = minCooldown..180f,
                    steps = if (strictMode) 26 else 34,
                    colors = sliderColors
                )

                BlockerHairlineDivider()

                RuleToggleRow(
                    title = "Recurring Schedule",
                    subtitle = "Repeat days and exact start/end times",
                    checked = scheduleEnabled,
                    onCheckedChange = { scheduleEnabled = it }
                )

                if (scheduleEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        dayLabels.forEach { (dayInt, lbl) ->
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
                    val startTotalMin = startHour.toInt() * 60 + startMinute.toInt()
                    val endTotalMin = endHour.toInt() * 60 + endMinute.toInt()
                    val overnight = startTotalMin > endTotalMin
                    BlockerOverline(
                        text = "Window: ${String.format(Locale.US, "%02d:%02d – %02d:%02d", startHour.toInt(), startMinute.toInt(), endHour.toInt(), endMinute.toInt())}" +
                            if (overnight) " (Overnight)" else "",
                        color = BlockerPalette.CrimsonAccent
                    )
                    Text(
                        text = "Start: ${String.format(Locale.US, "%02d:%02d", startHour.toInt(), startMinute.toInt())}",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = BlockerPalette.TextSecondary
                    )
                    Slider(value = startHour, onValueChange = { startHour = it }, valueRange = 0f..23f, steps = 22, colors = sliderColors)
                    Slider(value = startMinute, onValueChange = { startMinute = it }, valueRange = 0f..59f, steps = 58, colors = sliderColors)
                    Text(
                        text = "End: ${String.format(Locale.US, "%02d:%02d", endHour.toInt(), endMinute.toInt())}",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = BlockerPalette.TextSecondary
                    )
                    Slider(value = endHour, onValueChange = { endHour = it }, valueRange = 0f..23f, steps = 22, colors = sliderColors)
                    Slider(value = endMinute, onValueChange = { endMinute = it }, valueRange = 0f..59f, steps = 58, colors = sliderColors)
                }

                BlockerHairlineDivider()

                BlockerOverline(text = "Temporary Timed Block", color = BlockerPalette.TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BlockerSecondaryButton(text = "30m", onClick = { onTempBlock(30) }, modifier = Modifier.weight(1f))
                    BlockerSecondaryButton(text = "1h", onClick = { onTempBlock(60) }, modifier = Modifier.weight(1f))
                    BlockerSecondaryButton(text = "2h", onClick = { onTempBlock(120) }, modifier = Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = customTempMinutes,
                        onValueChange = { customTempMinutes = it.filter { ch -> ch.isDigit() }.take(4) },
                        label = { Text("Custom minutes", color = BlockerPalette.TextSecondary) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = BlockerPalette.SurfaceBase,
                            unfocusedContainerColor = BlockerPalette.SurfaceBase,
                            focusedBorderColor = BlockerPalette.CrimsonDark,
                            unfocusedBorderColor = BlockerPalette.BorderSubtle,
                            focusedTextColor = BlockerPalette.TextPrimary,
                            unfocusedTextColor = BlockerPalette.TextPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("rule_custom_temp_minutes_input")
                    )
                    BlockerSecondaryButton(
                        text = "Apply",
                        onClick = {
                            val mins = customTempMinutes.toIntOrNull()?.coerceIn(5, 1440) ?: 45
                            onTempBlock(mins)
                        },
                        destructive = true,
                        modifier = Modifier.testTag("rule_apply_custom_temp_button")
                    )
                }
            }
        },
        confirmButton = {
            BlockerPrimaryButton(
                text = "Save Policy",
                onClick = {
                    onSave(
                        initialRule.copy(
                            blocked = blocked,
                            strictMode = strictMode,
                            studySessionBlock = studySessionBlock,
                            dailyLimitMinutes = dailyLimit.toLong(),
                            cooldownSeconds = cooldown.toLong(),
                            scheduleEnabled = scheduleEnabled,
                            scheduleStartMinute = startHour.toLong() * 60L + startMinute.toLong(),
                            scheduleEndMinute = endHour.toLong() * 60L + endMinute.toLong(),
                            scheduleDaysCsv = selectedDays.sorted().joinToString(",")
                        )
                    )
                },
                crimson = true,
                modifier = Modifier.testTag("blocker_save_rule_button")
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = BlockerPalette.TextSecondary)
            }
        }
    )
}

@Composable
private fun RuleToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = BlockerPalette.TextPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = BlockerPalette.TextSecondary
            )
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            colors = blockerSwitchColors(),
            onCheckedChange = onCheckedChange
        )
    }
}
