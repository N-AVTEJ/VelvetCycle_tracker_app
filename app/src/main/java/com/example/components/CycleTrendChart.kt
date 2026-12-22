package com.example.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.LocalAppLanguage
import com.example.constants.Translations
import com.example.ui.theme.LocalVelvetColors
import com.example.utils.TrendChartHelper
import com.example.utils.TrendSeriesData

@Composable
fun CycleTrendChart(
    title: String,
    series: TrendSeriesData,
    barColor: Color,
    testTagPrefix: String,
    modifier: Modifier = Modifier
) {
    val colors = LocalVelvetColors.current
    val lang = LocalAppLanguage.current

    val chartHeightDp = TrendChartHelper.MAX_BAR_HEIGHT_DP
    val chartHeight = chartHeightDp.dp
    val topLabelHeadroom = 18.dp
    val avgFraction = TrendChartHelper.normalizeFraction(
        value = series.average,
        axisMin = series.axisMin,
        axisMax = series.axisMax
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("${testTagPrefix}_card"),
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
            // Above chart title
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary
            )

            // Plot row: Left Y-axis + 6 side-by-side vertical bars + horizontal average reference line
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(chartHeight + topLabelHeadroom),
                verticalAlignment = Alignment.Bottom
            ) {
                // Left Y-axis numbers aligned to exact normalized ticks within the 120.dp bar region
                Box(
                    modifier = Modifier
                        .width(30.dp)
                        .height(chartHeight)
                        .padding(end = 6.dp)
                ) {
                    series.axisTicks.forEach { tick ->
                        val tickFraction = TrendChartHelper.normalizeFraction(
                            value = tick,
                            axisMin = series.axisMin,
                            axisMax = series.axisMax
                        )
                        val bottomOffset = ((tickFraction * chartHeightDp) - 7f).coerceAtLeast(0f).dp
                        Text(
                            text = tick.toString(),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.textSecondary,
                            textAlign = TextAlign.End,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(bottom = bottomOffset)
                        )
                    }
                }

                // Chart area: gridlines + average reference line + 6 bars
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(chartHeight + topLabelHeadroom)
                ) {
                    // Horizontal gridlines in the 120.dp plot region
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(chartHeight)
                            .align(Alignment.BottomStart)
                    ) {
                        // Subtle baseline
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .align(Alignment.BottomStart)
                                .background(colors.border)
                        )

                        // Tick gridlines
                        series.axisTicks.forEach { tick ->
                            val tickFraction = TrendChartHelper.normalizeFraction(
                                value = tick,
                                axisMin = series.axisMin,
                                axisMax = series.axisMax
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.BottomStart)
                                    .padding(bottom = (tickFraction * chartHeightDp).dp)
                                    .height(0.75.dp)
                                    .background(colors.border.copy(alpha = 0.45f))
                            )
                        }

                        // Horizontal reference line at average (dashed look via Row of segments)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomStart)
                                .padding(bottom = (avgFraction * chartHeightDp).dp)
                                .testTag("${testTagPrefix}_avg_line"),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            repeat(24) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(1.5.dp)
                                        .background(colors.textSecondary.copy(alpha = 0.65f))
                                )
                            }
                        }
                    }

                    // 6 bars side by side
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        for (slotIndex in 0 until TrendChartHelper.MAX_BARS) {
                            if (slotIndex < series.points.size) {
                                val point = series.points[slotIndex]
                                val barHeight = TrendChartHelper.normalizeHeightDp(
                                    value = point.value,
                                    axisMin = series.axisMin,
                                    axisMax = series.axisMax
                                ).coerceIn(6f, chartHeightDp).dp

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Bottom
                                ) {
                                    Text(
                                        text = point.value.toString(),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.textPrimary,
                                        modifier = Modifier.padding(bottom = 2.dp)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .width(22.dp)
                                            .height(barHeight)
                                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                            .background(barColor)
                                            .testTag("${testTagPrefix}_bar_$slotIndex")
                                    )
                                }
                            } else {
                                // Empty placeholder slot when fewer than 6 cycles are logged
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(18.dp)
                                            .height(3.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(colors.border.copy(alpha = 0.45f))
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Month abbreviations row aligned directly below the 6 bar slots
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 30.dp, end = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                for (slotIndex in 0 until TrendChartHelper.MAX_BARS) {
                    val label = if (slotIndex < series.points.size) {
                        series.points[slotIndex].monthLabel
                    } else {
                        "–"
                    }
                    Text(
                        text = label,
                        fontSize = 11.sp,
                        fontWeight = if (slotIndex < series.points.size) FontWeight.Medium else FontWeight.Normal,
                        color = if (slotIndex < series.points.size) {
                            colors.textSecondary
                        } else {
                            colors.textSecondary.copy(alpha = 0.45f)
                        },
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Footer: Average: X days in grey + optional partial-trend prompt when < 6 cycles
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = Translations.t("trend_average_days", lang, series.averageRounded),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.textSecondary,
                    modifier = Modifier.testTag("${testTagPrefix}_average_text")
                )

                if (series.isPartial) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = Translations.t("trend_log_more_cycles", lang),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.pinkAccent,
                        modifier = Modifier.testTag("${testTagPrefix}_partial_hint")
                    )
                }
            }
        }
    }
}
