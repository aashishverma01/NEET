package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.analytics.FocusAnalyticsData
import com.example.analytics.LeaderboardEntry
import com.example.analytics.LeaderboardPeerFilter
import com.example.analytics.LeaderboardPeriod
import com.example.analytics.StudentArchetypeTier
import com.example.analytics.StudyLeaderboardEngine
import com.example.data.FocusSession
import com.example.device.formatMinutesShort
import com.example.ui.theme.LocalEditionTheme
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.RegenerationMetadataText
import com.example.ui.theme.RegenerationMutedText
import com.example.ui.theme.RegenerationPrimaryText
import com.example.ui.theme.RegenerationSecondaryText

private val HourlyColumnWidth = 68.dp
private val TotalColumnWidth = 62.dp

@Composable
fun StudyLeaderboardCard(
    userDisplayName: String,
    focusData: FocusAnalyticsData,
    disciplineScore: Int,
    onStartFocus: () -> Unit,
    modifier: Modifier = Modifier,
    sessions: List<FocusSession> = emptyList()
) {
    val edition = LocalEditionTheme.current
    var selectedPeriod by remember { mutableStateOf(LeaderboardPeriod.TODAY) }

    val userLastHourMinutes = remember(sessions, focusData.todayFocusMinutes) {
        StudyLeaderboardEngine.computeUserLastHourFocusMinutes(sessions = sessions)
    }

    val snapshot = remember(
        userDisplayName,
        focusData.todayFocusMinutes,
        focusData.weeklyFocusMinutes,
        focusData.currentStreakDays,
        disciplineScore,
        selectedPeriod,
        userLastHourMinutes
    ) {
        StudyLeaderboardEngine.buildSnapshot(
            userDisplayName = userDisplayName,
            todayFocusMinutes = focusData.todayFocusMinutes,
            weeklyFocusMinutes = focusData.weeklyFocusMinutes,
            currentStreakDays = focusData.currentStreakDays,
            disciplineScore = disciplineScore,
            period = selectedPeriod,
            filter = LeaderboardPeerFilter.ALL,
            userLastHourFocusMinutes = userLastHourMinutes
        )
    }

    val goldAccent = edition.bevelHighlightColor ?: edition.tertiaryAccent
    val boardAccent = if (snapshot.coreBoardConquered) goldAccent else edition.secondaryAccent
    val totalPeers = (snapshot.totalCompetitors - 1).coerceAtLeast(1)

    val pressureMessage = remember(snapshot) {
        val next = snapshot.nextRival
        val gap = snapshot.minutesToOvertakeNext
        val leaguePrefix = if (snapshot.coreBoardConquered) "Apex cohort active • " else ""
        when {
            next == null && snapshot.coreBoardConquered ->
                "Setting apex pace ahead of ${snapshot.beatenCount} elite peers"
            next == null ->
                "Leading all $totalPeers peers • Next cohort unlocked"
            gap != null && gap > 0 ->
                "${leaguePrefix}${formatMinutesShort(gap.toLong())} behind ${next.displayName} • Next feed in ${snapshot.nextFeedInMinutes}m"
            else ->
                "${leaguePrefix}Matched pace with ${next.displayName} • 1 session pulls ahead"
        }
    }

    PrecisionCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_study_leaderboard_card"),
        borderColor = boardAccent.copy(alpha = if (snapshot.coreBoardConquered) 0.58f else 0.42f),
        accentGlow = boardAccent
    ) {
        // Header Row: Clean Leaderboard Title + Live 1H Badge + Today/7D Switcher
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = RegenerationIcons.Achievement,
                    contentDescription = stringResource(R.string.leaderboard_title),
                    tint = goldAccent,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        text = if (snapshot.coreBoardConquered) {
                            "${stringResource(R.string.leaderboard_title)} • APEX"
                        } else {
                            stringResource(R.string.leaderboard_title)
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = RegenerationPrimaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (selectedPeriod == LeaderboardPeriod.TODAY && snapshot.feedHourLabel.isNotBlank()) {
                            "1H LIVE FEED • ${snapshot.feedHourLabel}"
                        } else {
                            snapshot.league.title.uppercase()
                        },
                        fontFamily = MonoFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        color = boardAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            PeriodTogglePill(
                selected = selectedPeriod,
                onSelect = { selectedPeriod = it }
            )
        }

        Spacer(Modifier.height(10.dp))

        // Unified 3-Metric Personal Pace Strip (Pace / Your /1h Focus / Overtaken)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LeaderboardSummaryStat(
                label = stringResource(R.string.leaderboard_stat_pace),
                value = snapshot.paceBandLabel,
                valueColor = if (snapshot.coreBoardConquered) goldAccent else edition.primaryAccent,
                modifier = Modifier.weight(1.25f)
            )
            LeaderboardSummaryStat(
                label = stringResource(R.string.leaderboard_stat_your_hourly),
                value = "+${snapshot.userEntry.lastHourDeltaMinutes}m/1h",
                valueColor = if (snapshot.userEntry.lastHourDeltaMinutes > 0) edition.secondaryAccent else RegenerationSecondaryText,
                modifier = Modifier.weight(1f)
            )
            LeaderboardSummaryStat(
                label = stringResource(R.string.leaderboard_stat_overtaken),
                value = "${snapshot.beatenCount}/$totalPeers",
                valueColor = RegenerationPrimaryText,
                modifier = Modifier.weight(0.9f)
            )
        }

        Spacer(Modifier.height(8.dp))

        Text(
            text = pressureMessage,
            style = MaterialTheme.typography.bodySmall,
            color = RegenerationSecondaryText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(Modifier.height(10.dp))

        // Unified Column Header (STUDENT | PER HR | TOTAL)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.leaderboard_col_student),
                fontFamily = MonoFontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
                color = RegenerationMutedText,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = stringResource(R.string.leaderboard_col_hourly),
                fontFamily = MonoFontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
                color = RegenerationMutedText,
                textAlign = TextAlign.End,
                modifier = Modifier.width(HourlyColumnWidth)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.leaderboard_col_total),
                fontFamily = MonoFontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
                color = RegenerationMutedText,
                textAlign = TextAlign.End,
                modifier = Modifier.width(TotalColumnWidth)
            )
        }

        Spacer(Modifier.height(4.dp))
        HorizontalDivider(thickness = 1.dp, color = edition.cardDivider)
        Spacer(Modifier.height(8.dp))

        // Single Unified Board: Every Competitor + User Rendered Together
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("leaderboard_unified_board_list"),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            snapshot.entries.forEach { entry ->
                LeaderboardEntryRow(entry = entry)
            }
        }

        Spacer(Modifier.height(12.dp))

        // Single Focused Primary Action Footer
        Surface(
            color = edition.primaryAccent.copy(alpha = 0.16f),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, edition.primaryAccent.copy(alpha = 0.62f)),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(onClick = onStartFocus)
                .testTag("leaderboard_start_focus_button")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                    contentDescription = stringResource(R.string.leaderboard_push_focus),
                    tint = edition.secondaryAccent,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.leaderboard_push_focus),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = edition.secondaryAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun LeaderboardSummaryStat(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    val edition = LocalEditionTheme.current
    Surface(
        modifier = modifier,
        color = edition.metallicSurface.copy(alpha = 0.72f),
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(1.dp, edition.cardBorder.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                fontFamily = MonoFontFamily,
                fontSize = 9.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.6.sp,
                color = RegenerationMutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                fontFamily = MonoFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PeriodTogglePill(
    selected: LeaderboardPeriod,
    onSelect: (LeaderboardPeriod) -> Unit
) {
    val edition = LocalEditionTheme.current
    Surface(
        color = edition.metallicSurface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, edition.cardBorder)
    ) {
        Row(modifier = Modifier.padding(2.dp)) {
            LeaderboardPeriod.entries.forEach { period ->
                val isSelected = period == selected
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSelected) edition.primaryAccent.copy(alpha = 0.22f) else Color.Transparent)
                        .clickable { onSelect(period) }
                        .padding(horizontal = 11.dp, vertical = 10.dp)
                        .testTag(
                            if (period == LeaderboardPeriod.TODAY) "leaderboard_period_today"
                            else "leaderboard_period_weekly"
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = period.shortLabel,
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSelected) edition.secondaryAccent else RegenerationSecondaryText,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun LeaderboardEntryRow(
    entry: LeaderboardEntry,
    modifier: Modifier = Modifier
) {
    val edition = LocalEditionTheme.current
    val goldAccent = edition.bevelHighlightColor ?: edition.tertiaryAccent
    val tierColor = when (entry.tier) {
        StudentArchetypeTier.USER -> edition.secondaryAccent
        StudentArchetypeTier.IDEAL -> goldAccent
        StudentArchetypeTier.MIXED -> edition.primaryAccent
    }
    val avatarColor = when {
        entry.isUser -> edition.secondaryAccent
        entry.position == 1 -> goldAccent
        entry.tier == StudentArchetypeTier.IDEAL -> goldAccent.copy(alpha = 0.88f)
        else -> RegenerationSecondaryText
    }
    val hasHourlyGain = entry.lastHourDeltaMinutes > 0
    val hourlyPillColor = when {
        entry.isUser && hasHourlyGain -> edition.secondaryAccent
        hasHourlyGain -> goldAccent
        else -> RegenerationMutedText
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag(if (entry.isUser) "leaderboard_row_user" else "leaderboard_row_${entry.id}"),
        color = if (entry.isUser) {
            edition.primaryAccent.copy(alpha = 0.14f)
        } else {
            edition.cardElevatedTop.copy(alpha = 0.62f)
        },
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            width = if (entry.isUser) 1.25.dp else 1.dp,
            color = when {
                entry.isUser -> edition.secondaryAccent.copy(alpha = 0.72f)
                entry.position == 1 -> goldAccent.copy(alpha = 0.45f)
                else -> edition.cardBorder.copy(alpha = 0.6f)
            }
        )
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Avatar Initials + Name + Streak/Discipline Metadata
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = avatarColor.copy(alpha = 0.16f),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, avatarColor.copy(alpha = 0.48f)),
                        modifier = Modifier.size(30.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = entry.initials,
                                fontFamily = MonoFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = avatarColor
                            )
                        }
                    }
                    Spacer(Modifier.width(9.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = entry.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (entry.isUser) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (entry.isUser) edition.secondaryAccent else RegenerationPrimaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (entry.isUser) {
                                Surface(
                                    color = edition.secondaryAccent.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = entry.tier.badgeLabel,
                                        fontFamily = MonoFontFamily,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = edition.secondaryAccent,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(1.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = RegenerationIcons.Streak,
                                contentDescription = "Streak days",
                                tint = goldAccent,
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = "${entry.streakDays}d • D${entry.disciplineScore}",
                                fontFamily = MonoFontFamily,
                                fontSize = 10.sp,
                                color = RegenerationMetadataText,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Aligned Per-Hour Focus Column (shown identically for user & every peer)
                Box(
                    modifier = Modifier.width(HourlyColumnWidth),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Surface(
                        color = hourlyPillColor.copy(alpha = if (hasHourlyGain) 0.14f else 0.08f),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(
                            width = 0.75.dp,
                            color = hourlyPillColor.copy(alpha = if (hasHourlyGain) 0.42f else 0.22f)
                        )
                    ) {
                        Text(
                            text = "+${entry.lastHourDeltaMinutes}m/1h",
                            fontFamily = MonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = if (hasHourlyGain) FontWeight.SemiBold else FontWeight.Normal,
                            color = hourlyPillColor,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }

                Spacer(Modifier.width(6.dp))

                // Aligned Total Focus Column
                Text(
                    text = formatMinutesShort(entry.focusMinutes.toLong()),
                    fontFamily = MonoFontFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (entry.isUser) edition.secondaryAccent else RegenerationPrimaryText,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    modifier = Modifier.width(TotalColumnWidth)
                )
            }

            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.5.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(edition.metallicSurface)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(entry.leaderRatio.coerceAtLeast(0.02f))
                        .height(3.5.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(tierColor)
                )
            }
        }
    }
}
