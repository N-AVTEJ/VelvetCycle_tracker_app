package com.example.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.LocalAppLanguage
import com.example.constants.Translations
import com.example.ui.theme.LocalVelvetColors
import com.example.ui.theme.VelvetColors
import com.example.utils.InsightsEngine
import com.example.utils.MoodTrendResult
import java.util.Locale

@Composable
fun MoodPatternChart(
    moodTrend: MoodTrendResult,
    modifier: Modifier = Modifier
) {
    val colors = LocalVelvetColors.current
    val lang = LocalAppLanguage.current

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("mood_pattern_chart_card"),
        colors = CardDefaults.cardColors(containerColor = colors.cardBackground),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = Translations.t("mood_pattern_title", lang),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Text(
                    text = Translations.t("mood_pattern_subtitle", lang),
                    fontSize = 12.sp,
                    color = colors.textSecondary
                )
            }

            if (!moodTrend.hasMinimumLogs) {
                // Friendly data-availability notice (never a paywall or lock icon)
                val progressFraction = (moodTrend.totalLogCount.toFloat() /
                    InsightsEngine.MIN_LOGS_FOR_MOOD_INSIGHTS.toFloat()).coerceIn(0f, 1f)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.background)
                        .padding(14.dp)
                        .testTag("mood_pattern_min_logs_notice"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = Translations.t("mood_pattern_need_more_logs", lang),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.textPrimary,
                        lineHeight = 18.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(colors.ringTrack)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progressFraction)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(colors.pinkAccent)
                            )
                        }
                        Text(
                            text = "${moodTrend.totalLogCount}/${InsightsEngine.MIN_LOGS_FOR_MOOD_INSIGHTS}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textSecondary
                        )
                    }
                }
            } else {
                // 4 horizontal bars — one per phase
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mood_pattern_bars_container"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    moodTrend.phases.forEach { point ->
                        val barColor = phaseBarColor(point.phase, colors)
                        val phaseLabel = shortPhaseLabel(point.phase, lang)
                        val avg = point.averageScore
                        val fillFraction = if (avg != null) {
                            (avg / InsightsEngine.MAX_MOOD_SCORE).toFloat().coerceIn(0f, 1f)
                        } else {
                            0f
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("mood_phase_row_${point.phase}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = phaseLabel,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.width(88.dp)
                            )

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(14.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(colors.ringTrack)
                            ) {
                                if (fillFraction > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(fillFraction)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(7.dp))
                                            .background(barColor)
                                            .testTag("mood_phase_bar_${point.phase}")
                                    )
                                }
                            }

                            val rightLabel = if (avg != null) {
                                "${String.format(Locale.US, "%.1f", avg)} ${point.closestEmoji}"
                            } else {
                                "–"
                            }
                            Text(
                                text = rightLabel,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (avg != null) colors.textPrimary else colors.textSecondary,
                                textAlign = TextAlign.End,
                                maxLines = 1,
                                modifier = Modifier
                                    .width(56.dp)
                                    .testTag("mood_phase_score_${point.phase}")
                            )
                        }
                    }
                }

                // Static pattern-based insight text(s) below chart (no AI API)
                if (moodTrend.insightKeys.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mood_pattern_insights_list"),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        moodTrend.insightKeys.forEach { key ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.background)
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = Translations.t(key, lang),
                                    fontSize = 13.sp,
                                    color = colors.textPrimary,
                                    lineHeight = 18.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun phaseBarColor(phase: String, colors: VelvetColors): Color = when (phase.lowercase()) {
    "menstruation" -> colors.phaseMenstruationColor
    "follicular" -> colors.phaseFollicularColor
    "ovulation" -> colors.phaseOvulationColor
    "luteal" -> colors.phaseLutealColor
    else -> colors.pinkAccent
}

private fun shortPhaseLabel(phase: String, language: String): String {
    val raw = Translations.t(phase.lowercase(), language)
    // Trim parenthetical English annotations in Hindi/Telugu labels so the 4-row chart stays crisp
    val parenIndex = raw.indexOf(" (")
    return if (parenIndex > 0) raw.substring(0, parenIndex) else raw
}
