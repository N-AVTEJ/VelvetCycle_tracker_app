package com.example.utils

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.constants.Translations
import java.io.File
import java.time.LocalDate

data class DoctorFlagResult(
    val shouldFlag: Boolean,
    val reason: String,
    val message: String
)

data class MoodPhasePoint(
    val phase: String,
    val averageScore: Double?,
    val sampleCount: Int,
    val closestEmoji: String
)

data class MoodTrendResult(
    val totalLogCount: Int,
    val hasMinimumLogs: Boolean,
    val phases: List<MoodPhasePoint>,
    val insightKeys: List<String>
)

/**
 * Purely local, on-device insights and symptom pattern helper.
 * Performs no network requests, no analytics events, and no off-device health data logging.
 */
object InsightsEngine {
    const val THIRTY_DAYS_MS: Long = 30L * 24L * 60L * 60L * 1000L
    const val MIN_LOGS_FOR_MOOD_INSIGHTS = 10
    const val MAX_MOOD_SCORE = 4.0

    val PHASE_ORDER: List<String> = listOf(
        "menstruation",
        "follicular",
        "ovulation",
        "luteal"
    )

    val SEVERE_SYMPTOMS: Set<String> = setOf(
        "Heavy bleeding",
        "Severe cramps",
        "Severe pain"
    )

    /**
     * Checks whether severe symptoms have been logged repeatedly across recent cycles.
     * Never fires for users with fewer than 3 tracked cycles.
     */
    fun checkDoctorFlag(allLogs: List<LogData>, cycleCount: Int): DoctorFlagResult? {
        if (cycleCount < 3) return null

        val recentLogs = allLogs.takeLast(90)
        val severeDays = recentLogs.filter { log ->
            log.symptoms.any { symptom -> symptom in SEVERE_SYMPTOMS }
        }

        if (severeDays.size >= 6) {
            return DoctorFlagResult(
                shouldFlag = true,
                reason = "severe_symptoms",
                message = "You have logged severe symptoms repeatedly over your last few cycles."
            )
        }

        return null
    }

    /**
     * Date-keyed overload: sorts logs chronologically by ISO date key before evaluating
     * the most recent 90 logged entries.
     */
    fun checkDoctorFlag(allLogsByDate: Map<String, LogData>, cycleCount: Int): DoctorFlagResult? {
        if (cycleCount < 3) return null
        val orderedLogs = allLogsByDate.entries
            .sortedBy { it.key }
            .map { it.value }
        return checkDoctorFlag(orderedLogs, cycleCount)
    }

    /**
     * Returns true if the doctor flag card is currently dismissed (within the 30-day window).
     */
    fun isDoctorFlagDismissed(
        dismissedUntilMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        return dismissedUntilMs > nowMs
    }

    /**
     * Generates a clean, on-device plain-text appointment checklist summary.
     * Contains ONLY cycle stats, top symptoms, and last 3 period dates —
     * never includes PIN, device ID, or personal account identifiers.
     */
    fun buildDoctorSummaryText(
        avgCycleLength: Int,
        avgPeriodDuration: Int,
        topSymptoms: List<Pair<String, Int>>,
        lastThreePeriodDates: List<LocalDate>
    ): String {
        val sb = StringBuilder()
        sb.appendLine("VelvetCycle — Appointment Summary Checklist")
        sb.appendLine("--------------------------------------------")
        sb.appendLine()
        sb.appendLine("• Average cycle length: $avgCycleLength days")
        sb.appendLine("• Average period duration: $avgPeriodDuration days")
        sb.appendLine()
        sb.appendLine("• Top symptoms logged:")
        if (topSymptoms.isEmpty()) {
            sb.appendLine("  - None logged")
        } else {
            topSymptoms.forEach { (symptom, count) ->
                sb.appendLine("  - $symptom ($count days)")
            }
        }
        sb.appendLine()
        sb.appendLine("• Dates of last 3 periods:")
        if (lastThreePeriodDates.isEmpty()) {
            sb.appendLine("  - Not enough period dates logged")
        } else {
            lastThreePeriodDates.take(3).forEach { date ->
                sb.appendLine("  - $date")
            }
        }
        sb.appendLine()
        sb.appendLine("Note: This summary is generated locally on-device from personal cycle logs to help guide a conversation with a healthcare professional.")
        return sb.toString()
    }

    /**
     * Shares the appointment summary text strictly on-device via the Android system share sheet
     * (explicit user action only; no background upload or external server transmission).
     */
    fun shareDoctorSummary(context: Context, summaryText: String, language: String = "English"): Boolean {
        return try {
            val summaryFile = File(context.cacheDir, "VelvetCycle_Doctor_Summary.txt")
            summaryFile.writeText(summaryText, Charsets.UTF_8)

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                summaryFile
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, Translations.t("doctor_flag_export_btn", language))
                putExtra(Intent.EXTRA_TEXT, summaryText)
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val chooser = Intent.createChooser(shareIntent, Translations.t("doctor_flag_export_btn", language)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (e: Exception) {
            Toast.makeText(context, Translations.t("insights_doctor_export_failed", language), Toast.LENGTH_SHORT).show()
            false
        }
    }

    fun moodScoreFor(mood: String): Double? {
        return when (mood.trim()) {
            "😔" -> 1.0
            "😐" -> 2.0
            "🙂" -> 3.0
            "😄" -> 4.0
            else -> {
                val numeric = mood.trim().toDoubleOrNull()
                if (numeric != null && numeric in 1.0..MAX_MOOD_SCORE) numeric else null
            }
        }
    }

    fun closestEmojiForScore(avgMood: Double): String {
        return when {
            avgMood < 1.5 -> "😔"
            avgMood < 2.5 -> "😐"
            avgMood < 3.5 -> "🙂"
            else -> "😄"
        }
    }

    fun phaseForLogDate(
        logDate: LocalDate,
        lastPeriodStart: LocalDate,
        cycleLength: Int,
        periodDuration: Int
    ): String {
        val safeCycleLength = cycleLength.coerceAtLeast(1)
        val safePeriodDuration = periodDuration.coerceIn(1, safeCycleLength)
        val daysSince = java.time.temporal.ChronoUnit.DAYS.between(lastPeriodStart, logDate)
        val cycleDay = (((daysSince % safeCycleLength) + safeCycleLength) % safeCycleLength).toInt() + 1
        val ovulationDayNum = (safeCycleLength - 14).coerceAtLeast(safePeriodDuration + 1)

        return when {
            cycleDay <= safePeriodDuration -> "menstruation"
            cycleDay < ovulationDayNum -> "follicular"
            cycleDay == ovulationDayNum -> "ovulation"
            else -> "luteal"
        }
    }

    /**
     * Computes average mood score per cycle phase (1..4 scale) from locally stored daily logs.
     * Returns static pattern-based insight keys (no external AI API, no gating).
     */
    fun getMoodTrend(
        allLogsByDate: Map<String, LogData>,
        lastPeriodStart: LocalDate,
        cycleLength: Int,
        periodDuration: Int
    ): MoodTrendResult {
        val totalLogs = allLogsByDate.size
        val hasMinimumLogs = totalLogs >= MIN_LOGS_FOR_MOOD_INSIGHTS

        val buckets = linkedMapOf<String, MutableList<Double>>(
            "menstruation" to mutableListOf(),
            "follicular" to mutableListOf(),
            "ovulation" to mutableListOf(),
            "luteal" to mutableListOf()
        )

        for ((dateStr, log) in allLogsByDate) {
            val score = moodScoreFor(log.mood) ?: continue
            val logDate = try { LocalDate.parse(dateStr) } catch (_: Exception) { null } ?: continue
            val phase = phaseForLogDate(logDate, lastPeriodStart, cycleLength, periodDuration)
            buckets[phase]?.add(score)
        }

        val points = PHASE_ORDER.map { phase ->
            val scores = buckets[phase].orEmpty()
            if (scores.isEmpty()) {
                MoodPhasePoint(
                    phase = phase,
                    averageScore = null,
                    sampleCount = 0,
                    closestEmoji = ""
                )
            } else {
                val avg = scores.average()
                MoodPhasePoint(
                    phase = phase,
                    averageScore = avg,
                    sampleCount = scores.size,
                    closestEmoji = closestEmojiForScore(avg)
                )
            }
        }

        val insights = mutableListOf<String>()
        if (hasMinimumLogs) {
            val ovulationAvg = points.firstOrNull { it.phase == "ovulation" }?.averageScore
            val lutealAvg = points.firstOrNull { it.phase == "luteal" }?.averageScore
            val menstruationAvg = points.firstOrNull { it.phase == "menstruation" }?.averageScore

            if (ovulationAvg != null && lutealAvg != null && (ovulationAvg - lutealAvg) > 1.0) {
                insights.add("mood_insight_ovulation_higher")
            }
            if (menstruationAvg != null && menstruationAvg < 2.0) {
                insights.add("mood_insight_menstruation_dip")
            }
        }

        return MoodTrendResult(
            totalLogCount = totalLogs,
            hasMinimumLogs = hasMinimumLogs,
            phases = points,
            insightKeys = insights
        )
    }
}
