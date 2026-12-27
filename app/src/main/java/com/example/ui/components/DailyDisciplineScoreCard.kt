package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.device.DailyDisciplineScoreResult
import com.example.device.DisciplineScoreProvenance
import com.example.ui.theme.LocalEditionTheme
import com.example.ui.theme.MonoFontFamily

@Composable
fun DailyDisciplineScoreCard(
    result: DailyDisciplineScoreResult,
    onGrantUsageAccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    val edition = LocalEditionTheme.current
    val cautionAccent = edition.bevelHighlightColor ?: edition.tertiaryAccent
    val accent = when {
        !result.isAvailable -> cautionAccent
        (result.score ?: 0) >= 80 -> edition.secondaryAccent
        (result.score ?: 0) >= 55 -> edition.primaryAccent
        else -> edition.dangerAccent
    }
    val secondaryRing = when {
        (result.score ?: 0) >= 80 -> edition.primaryAccent
        (result.score ?: 0) >= 55 -> edition.secondaryAccent
        else -> cautionAccent
    }

    PrecisionCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("daily_discipline_score_card"),
        borderColor = accent.copy(alpha = 0.42f),
        accentGlow = accent
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "DAILY DISCIPLINE SCORE",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = result.gradeLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            DataProvenanceBadge(
                label = result.provenance.badgeLabel,
                accentColor = when (result.provenance) {
                    DisciplineScoreProvenance.FULL_REAL_TELEMETRY -> edition.secondaryAccent
                    DisciplineScoreProvenance.PARTIAL_NO_NOTIFICATION_ACCESS -> edition.primaryAccent
                    DisciplineScoreProvenance.UNAVAILABLE_USAGE_ACCESS -> cautionAccent
                },
                pulseLive = result.provenance == DisciplineScoreProvenance.FULL_REAL_TELEMETRY
            )
        }

        Spacer(Modifier.height(10.dp))

        if (!result.isAvailable) {
            Text(
                text = result.summaryNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = onGrantUsageAccess,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("discipline_score_grant_usage_btn")
            ) {
                Text("Grant Usage Access")
            }
        } else {
            val scoreVal = result.score ?: 0
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                CircularProgressRing(
                    progress = (scoreVal / 100f).coerceIn(0f, 1f),
                    ringColor = accent,
                    secondaryRingColor = secondaryRing,
                    strokeWidth = 8.dp,
                    size = 84.dp,
                    enableGlow = true
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        AnimatedIntCounter(
                            targetValue = scoreVal,
                            fontFamily = MonoFontFamily,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "/100",
                            fontFamily = MonoFontFamily,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ScorePillarRow(
                        label = "Screen Budget",
                        points = result.screenTimePoints,
                        max = result.screenTimeMax,
                        color = edition.primaryAccent
                    )
                    ScorePillarRow(
                        label = "Focus Execution",
                        points = result.focusPoints,
                        max = result.focusMax,
                        color = edition.secondaryAccent
                    )
                    ScorePillarRow(
                        label = "Pickups & Alerts",
                        points = result.activityPoints,
                        max = result.activityMax,
                        color = cautionAccent
                    )
                    ScorePillarRow(
                        label = "Blocker Restraint",
                        points = result.overridePoints,
                        max = result.overrideMax,
                        color = edition.tertiaryAccent
                    )
                }
            }
        }
    }
}

@Composable
private fun ScorePillarRow(
    label: String,
    points: Int,
    max: Int,
    color: Color
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            AnimatedIntCounter(
                targetValue = points,
                formatter = { "$it/$max" },
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(Modifier.height(3.dp))
        AnimatedLinearProgressBar(
            progress = (points.toFloat() / max.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f),
            color = color,
            height = 4.dp
        )
    }
}
