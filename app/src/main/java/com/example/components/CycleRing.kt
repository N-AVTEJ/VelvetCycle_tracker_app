package com.example.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.LocalAppLanguage
import com.example.constants.Translations
import com.example.ui.theme.LocalVelvetColors
import com.example.ui.theme.VelvetColors

object CycleRingHelper {
    const val ANIMATION_DURATION_MS = 800
    const val RING_DIAMETER_DP = 160
    const val RING_STROKE_DP = 12

    fun normalizePhase(phase: String): String = when (phase.trim().lowercase()) {
        "menstruation" -> "menstruation"
        "follicular" -> "follicular"
        "ovulation" -> "ovulation"
        "luteal" -> "luteal"
        else -> "follicular"
    }

    fun hasValidRingData(cycleDay: Int, cycleLength: Int): Boolean =
        cycleLength > 0 && cycleDay > 0

    fun calculateProgressFraction(cycleDay: Int, cycleLength: Int): Float {
        if (cycleLength <= 0 || cycleDay <= 0) return 0f
        return (cycleDay.toFloat() / cycleLength.toFloat()).coerceIn(0f, 1f)
    }

    fun calculateSweepAngle(cycleDay: Int, cycleLength: Int): Float =
        calculateProgressFraction(cycleDay, cycleLength) * 360f

    fun phaseColor(phase: String, colors: VelvetColors): Color = when (normalizePhase(phase)) {
        "menstruation" -> colors.phaseMenstruationColor
        "follicular" -> colors.phaseFollicularColor
        "ovulation" -> colors.phaseOvulationColor
        "luteal" -> colors.phaseLutealColor
        else -> colors.phaseFollicularColor
    }
}

@Composable
fun CycleRing(
    cycleDay: Int,
    cycleLength: Int,
    phase: String,
    modifier: Modifier = Modifier,
    phaseLabel: String? = null,
    ringSize: Dp = CycleRingHelper.RING_DIAMETER_DP.dp,
    strokeWidth: Dp = CycleRingHelper.RING_STROKE_DP.dp,
    forceTextFallback: Boolean = false
) {
    val colors = LocalVelvetColors.current
    val lang = LocalAppLanguage.current

    val normalizedPhase = CycleRingHelper.normalizePhase(phase)
    val resolvedPhaseLabel = phaseLabel ?: Translations.t(normalizedPhase, lang)
    val phaseArcColor = CycleRingHelper.phaseColor(normalizedPhase, colors)
    val trackColor = colors.ringTrack

    val canRenderRing = !forceTextFallback && CycleRingHelper.hasValidRingData(cycleDay, cycleLength)
    val safeCycleDay = cycleDay.coerceAtLeast(1)
    val safeCycleLength = cycleLength.coerceAtLeast(1)
    val ofDaysText = Translations.t("cycle_ring_of_days", lang, safeCycleLength)
    val accessibilityLabel = Translations.t(
        "cycle_ring_day_label",
        lang,
        safeCycleDay,
        safeCycleLength,
        resolvedPhaseLabel
    )

    if (!canRenderRing) {
        // Fallback simple text card when ring parameters are invalid or canvas fallback is requested
        Card(
            modifier = modifier
                .fillMaxWidth()
                .testTag("cycle_ring_fallback")
                .semantics(mergeDescendants = true) {
                    contentDescription = accessibilityLabel
                },
            colors = CardDefaults.cardColors(containerColor = colors.background),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, phaseArcColor.copy(alpha = 0.35f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = if (cycleDay > 0) cycleDay.toString() else "--",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Black,
                    color = colors.textPrimary
                )
                if (cycleLength > 0) {
                    Text(
                        text = ofDaysText,
                        fontSize = 13.sp,
                        color = colors.textSecondary
                    )
                }
                Text(
                    text = resolvedPhaseLabel,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = phaseArcColor
                )
            }
        }
        return
    }

    val targetSweepAngle = CycleRingHelper.calculateSweepAngle(cycleDay, cycleLength)
    val animatedSweep = remember { Animatable(0f) }

    LaunchedEffect(targetSweepAngle) {
        animatedSweep.snapTo(0f)
        animatedSweep.animateTo(
            targetValue = targetSweepAngle,
            animationSpec = tween(
                durationMillis = CycleRingHelper.ANIMATION_DURATION_MS,
                easing = FastOutSlowInEasing
            )
        )
    }

    Box(
        modifier = modifier
            .size(ringSize)
            .testTag("cycle_ring")
            .semantics(mergeDescendants = true) {
                contentDescription = accessibilityLabel
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx().coerceAtMost(size.minDimension / 4f)
            val diameter = size.minDimension - strokePx
            val topLeft = Offset(
                x = (size.width - diameter) / 2f,
                y = (size.height - diameter) / 2f
            )
            val arcSize = Size(diameter, diameter)

            // Full background ring (#F0F0F0 in light mode, muted grey in dark mode)
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            // Progress arc colored by current cycle phase
            if (animatedSweep.value > 0f) {
                drawArc(
                    color = phaseArcColor,
                    startAngle = -90f,
                    sweepAngle = animatedSweep.value,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }

        // Center content: cycle day number, 'of [cycleLength] days', and phase name
        Column(
            modifier = Modifier
                .widthIn(max = ringSize - strokeWidth * 3)
                .padding(horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = cycleDay.toString(),
                fontSize = 32.sp,
                fontWeight = FontWeight.Black,
                color = colors.textPrimary,
                lineHeight = 34.sp
            )
            Text(
                text = ofDaysText,
                fontSize = 11.sp,
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(phaseArcColor.copy(alpha = 0.14f))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = resolvedPhaseLabel,
                    fontSize = 11.sp,
                    lineHeight = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = phaseArcColor,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
