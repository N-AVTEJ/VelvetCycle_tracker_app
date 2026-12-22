package com.example.utils

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

data class PastCycleEntry(
    val startDate: LocalDate,
    val endDate: LocalDate,
    val periodDurationDays: Int,
    val cycleLengthDays: Int
)

data class CycleLogsSummary(
    val cycleStart: LocalDate,
    val cycleEndInclusive: LocalDate,
    val logsInCycle: List<Pair<LocalDate, LogData>>,
    val symptomCounts: List<Pair<String, Int>>,
    val moodCounts: List<Pair<String, Int>>
)

object CycleHistoryHelper {
    const val KEY_CYCLE_HISTORY = "cycle_history"
    const val MAX_PAST_CYCLES = 12
    private const val MIN_DAYS_FOR_AUTO_NEW_CYCLE = 14L

    fun isPeriodFlow(flow: String): Boolean {
        return when (flow.trim().lowercase(Locale.ROOT)) {
            "light", "medium", "heavy" -> true
            else -> false
        }
    }

    fun shouldAutoRecordNewPeriodStart(
        lastPeriodStart: LocalDate,
        logDate: LocalDate,
        flow: String,
        today: LocalDate = LocalDate.now()
    ): Boolean {
        if (!isPeriodFlow(flow)) return false
        if (logDate.isAfter(today)) return false
        val daysBetween = ChronoUnit.DAYS.between(lastPeriodStart, logDate)
        return daysBetween >= MIN_DAYS_FOR_AUTO_NEW_CYCLE
    }

    fun buildCompletedCycle(
        previousStart: LocalDate,
        nextStart: LocalDate,
        defaultPeriodDuration: Int,
        allLogs: Map<String, LogData> = emptyMap()
    ): PastCycleEntry? {
        val cycleLen = ChronoUnit.DAYS.between(previousStart, nextStart).toInt()
        if (cycleLen <= 0) return null

        // Count consecutive/recorded flow days near previousStart if logs exist; otherwise use defaultPeriodDuration
        val loggedPeriodDays = (0 until cycleLen.coerceAtMost(14)).count { offset ->
            val d = previousStart.plusDays(offset.toLong()).toString()
            val log = allLogs[d]
            log != null && (isPeriodFlow(log.flow) || log.flow.equals("Spotting", ignoreCase = true))
        }
        val periodDays = if (loggedPeriodDays > 0) {
            loggedPeriodDays.coerceIn(1, cycleLen)
        } else {
            defaultPeriodDuration.coerceIn(1, cycleLen)
        }

        val endDate = previousStart.plusDays((periodDays - 1).toLong())
        return PastCycleEntry(
            startDate = previousStart,
            endDate = endDate,
            periodDurationDays = periodDays,
            cycleLengthDays = cycleLen
        )
    }

    /**
     * Inserts/merges a completed cycle into the stored cycle_history list, deduplicating by startDate,
     * sorting newest-first (going backwards from the current lastPeriodStart), and capping at 12 entries.
     */
    fun upsertCompletedCycle(
        existing: List<PastCycleEntry>,
        completed: PastCycleEntry
    ): List<PastCycleEntry> {
        val byStart = LinkedHashMap<LocalDate, PastCycleEntry>()
        byStart[completed.startDate] = completed
        for (item in existing) {
            if (!byStart.containsKey(item.startDate)) {
                byStart[item.startDate] = item
            }
        }
        return byStart.values
            .sortedByDescending { it.startDate }
            .take(MAX_PAST_CYCLES)
    }

    /**
     * Resolves past completed cycles for display (maximum 12), combining explicitly stored 'cycle_history'
     * entries with any earlier period starts detected from daily flow logs going backwards from lastPeriodStart.
     */
    fun resolvePastCyclesForDisplay(
        storedHistory: List<PastCycleEntry>,
        lastPeriodStart: LocalDate,
        defaultPeriodDuration: Int,
        allLogs: Map<String, LogData>
    ): List<PastCycleEntry> {
        val byStart = LinkedHashMap<LocalDate, PastCycleEntry>()
        for (entry in storedHistory) {
            if (entry.startDate.isBefore(lastPeriodStart)) {
                byStart[entry.startDate] = entry
            }
        }

        // Also infer any earlier flow-logged period starts going backwards from lastPeriodStart
        val flowDates = allLogs
            .filter { isPeriodFlow(it.value.flow) }
            .keys
            .mapNotNull {
                try { LocalDate.parse(it) } catch (_: Exception) { null }
            }
            .filter { it.isBefore(lastPeriodStart) }
            .sorted()

        val detectedStarts = mutableListOf<LocalDate>()
        var prevFlowDate: LocalDate? = null
        for (date in flowDates) {
            if (prevFlowDate == null || ChronoUnit.DAYS.between(prevFlowDate, date) > MIN_DAYS_FOR_AUTO_NEW_CYCLE) {
                detectedStarts.add(date)
            }
            prevFlowDate = date
        }

        // Only include detected starts that are at least 14 days before lastPeriodStart (distinct prior cycle)
        val priorStarts = detectedStarts
            .filter { ChronoUnit.DAYS.between(it, lastPeriodStart) >= MIN_DAYS_FOR_AUTO_NEW_CYCLE }
            .sortedDescending()

        var nextCycleStart = lastPeriodStart
        for (start in priorStarts) {
            if (!byStart.containsKey(start)) {
                buildCompletedCycle(
                    previousStart = start,
                    nextStart = nextCycleStart,
                    defaultPeriodDuration = defaultPeriodDuration,
                    allLogs = allLogs
                )?.let { built ->
                    byStart[start] = built
                }
            }
            nextCycleStart = start
        }

        return byStart.values
            .sortedByDescending { it.startDate }
            .take(MAX_PAST_CYCLES)
    }

    fun summarizeLogsForCycle(
        cycle: PastCycleEntry,
        allLogs: Map<String, LogData>
    ): CycleLogsSummary {
        val cycleEndInclusive = cycle.startDate.plusDays((cycle.cycleLengthDays - 1).coerceAtLeast(0).toLong())
        val matchedLogs = allLogs.entries
            .mapNotNull { (dateStr, log) ->
                val date = try { LocalDate.parse(dateStr) } catch (_: Exception) { null }
                if (date != null && !date.isBefore(cycle.startDate) && !date.isAfter(cycleEndInclusive)) {
                    date to log
                } else {
                    null
                }
            }
            .sortedBy { it.first }

        val symptomCountsMap = linkedMapOf<String, Int>()
        val moodCountsMap = linkedMapOf<String, Int>()

        for ((_, log) in matchedLogs) {
            for (symptom in log.symptoms) {
                val trimmed = symptom.trim()
                if (trimmed.isNotEmpty()) {
                    symptomCountsMap[trimmed] = (symptomCountsMap[trimmed] ?: 0) + 1
                }
            }
            val moodTrimmed = log.mood.trim()
            if (moodTrimmed.isNotEmpty()) {
                moodCountsMap[moodTrimmed] = (moodCountsMap[moodTrimmed] ?: 0) + 1
            }
        }

        val sortedSymptoms = symptomCountsMap.entries
            .sortedByDescending { it.value }
            .map { it.key to it.value }

        val sortedMoods = moodCountsMap.entries
            .sortedByDescending { it.value }
            .map { it.key to it.value }

        return CycleLogsSummary(
            cycleStart = cycle.startDate,
            cycleEndInclusive = cycleEndInclusive,
            logsInCycle = matchedLogs,
            symptomCounts = sortedSymptoms,
            moodCounts = sortedMoods
        )
    }

    fun formatShortDate(date: LocalDate, language: String): String {
        return when (language) {
            "English" -> date.format(DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH))
            else -> {
                val monthName = com.example.constants.Translations.getMonthName(date.monthValue, language)
                "$monthName ${date.dayOfMonth}"
            }
        }
    }

    fun formatCycleRowTitle(
        cycleNumber: Int,
        entry: PastCycleEntry,
        language: String
    ): String {
        val startStr = formatShortDate(entry.startDate, language)
        val endStr = formatShortDate(entry.endDate, language)
        return com.example.constants.Translations.t(
            "past_cycle_row_format",
            language,
            cycleNumber,
            startStr,
            endStr,
            entry.periodDurationDays,
            entry.cycleLengthDays
        )
    }

    fun serializeHistory(entries: List<PastCycleEntry>): String {
        val items = entries.take(MAX_PAST_CYCLES).joinToString(separator = ",") { entry ->
            "{\"startDate\":\"${entry.startDate}\"," +
                "\"endDate\":\"${entry.endDate}\"," +
                "\"periodDurationDays\":${entry.periodDurationDays}," +
                "\"cycleLengthDays\":${entry.cycleLengthDays}}"
        }
        return "[$items]"
    }

    fun deserializeHistory(rawJson: String?): List<PastCycleEntry> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return try {
            val objectRegex = Regex("""\{[^}]*\}""")
            val startRegex = Regex(""""startDate"\s*:\s*"([^"]+)"""")
            val endRegex = Regex(""""endDate"\s*:\s*"([^"]+)"""")
            val periodRegex = Regex(""""periodDurationDays"\s*:\s*(\d+)""")
            val cycleRegex = Regex(""""cycleLengthDays"\s*:\s*(\d+)""")

            val result = mutableListOf<PastCycleEntry>()
            for (match in objectRegex.findAll(rawJson)) {
                val objText = match.value
                val startStr = startRegex.find(objText)?.groupValues?.getOrNull(1) ?: continue
                val endStr = endRegex.find(objText)?.groupValues?.getOrNull(1).orEmpty()
                val periodDays = periodRegex.find(objText)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
                val cycleDays = cycleRegex.find(objText)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
                if (startStr.isNotBlank() && periodDays > 0 && cycleDays > 0) {
                    val startDate = try { LocalDate.parse(startStr) } catch (_: Exception) { null } ?: continue
                    val endDate = try {
                        if (endStr.isNotBlank()) LocalDate.parse(endStr) else startDate.plusDays((periodDays - 1).toLong())
                    } catch (_: Exception) {
                        startDate.plusDays((periodDays - 1).toLong())
                    }
                    result.add(
                        PastCycleEntry(
                            startDate = startDate,
                            endDate = endDate,
                            periodDurationDays = periodDays,
                            cycleLengthDays = cycleDays
                        )
                    )
                }
            }
            result.sortedByDescending { it.startDate }.take(MAX_PAST_CYCLES)
        } catch (_: Exception) {
            emptyList()
        }
    }
}
