package com.example.utils

import com.example.constants.Translations

data class VoiceParseResult(
    val symptoms: List<String> = emptyList(),
    val mood: String? = null,
    val flow: String? = null
) {
    val hasMatches: Boolean
        get() = symptoms.isNotEmpty() || mood != null || flow != null
}

/**
 * Pure in-memory voice transcript parser for Phase 24 Voice-to-Log.
 * Extracts structured symptom chips, mood emoji, and flow intensity from natural speech.
 * Never persists raw audio or the transcript string itself.
 */
object VoiceParser {

    private val symptomKeywords: List<Pair<String, String>> = listOf(
        "cramp" to "Cramps",
        "headache" to "Headache",
        "bloat" to "Bloating",
        "tired" to "Fatigue",
        "fatigue" to "Fatigue",
        "acne" to "Acne",
        "back pain" to "Back pain",
        "nausea" to "Nausea",
        "breast" to "Breast tenderness",
        "can't sleep" to "Insomnia",
        "mood swing" to "Mood swings",
        "heavy" to "Heavy bleeding",
        "severe" to "Severe cramps"
    )

    private val moodKeywords: List<Pair<String, String>> = listOf(
        "sad" to "😔",
        "down" to "😔",
        "upset" to "😔",
        "okay" to "😐",
        "fine" to "😐",
        "alright" to "😐",
        "good" to "🙂",
        "happy" to "🙂",
        "great" to "😄",
        "amazing" to "😄",
        "excellent" to "😄"
    )

    private val flowKeywords: List<Pair<String, String>> = listOf(
        "heavy flow" to "Heavy",
        "heavy bleeding" to "Heavy",
        "medium flow" to "Medium",
        "light flow" to "Light",
        "spotting" to "Spotting"
    )

    fun parseVoiceToLog(transcript: String): VoiceParseResult {
        val text = transcript.lowercase()
        val matchedSymptoms = mutableListOf<String>()
        var matchedMood: String? = null
        var matchedFlow: String? = null

        for ((keyword, chip) in symptomKeywords) {
            if (text.contains(keyword) && !matchedSymptoms.contains(chip)) {
                matchedSymptoms.add(chip)
            }
        }

        for ((keyword, emoji) in moodKeywords) {
            if (text.contains(keyword)) {
                matchedMood = emoji
                break
            }
        }

        for ((keyword, flowVal) in flowKeywords) {
            if (text.contains(keyword)) {
                matchedFlow = flowVal
                break
            }
        }

        return VoiceParseResult(
            symptoms = matchedSymptoms,
            mood = matchedMood,
            flow = matchedFlow
        )
    }

    fun formatDetectedSummary(result: VoiceParseResult, language: String = "English"): String {
        val items = mutableListOf<String>()

        result.mood?.let { emoji ->
            val moodName = when (emoji) {
                "😔" -> Translations.t("comfort_mood_sad", language)
                "😐" -> Translations.t("comfort_mood_neutral", language)
                "🙂" -> Translations.t("comfort_mood_happy", language)
                "😄" -> Translations.t("comfort_mood_joyful", language)
                else -> emoji
            }
            items.add("$emoji $moodName")
        }

        result.flow?.let { flow ->
            val flowName = when (flow.lowercase()) {
                "spotting" -> Translations.t("flow_spotting", language)
                "light" -> Translations.t("flow_light", language)
                "medium" -> Translations.t("flow_medium", language)
                "heavy" -> Translations.t("flow_heavy", language)
                else -> Translations.t("flow_none", language)
            }
            items.add(flowName)
        }

        result.symptoms.forEach { symptom ->
            val localized = when (symptom.lowercase()) {
                "cramps" -> Translations.t("sym_cramps", language)
                "headache" -> Translations.t("sym_headache", language)
                "bloating" -> Translations.t("sym_bloating", language)
                "acne" -> Translations.t("sym_acne", language)
                "fatigue" -> Translations.t("sym_fatigue", language)
                "mood swings" -> Translations.t("sym_mood_swings", language)
                "back pain" -> Translations.t("sym_backache", language)
                "breast tenderness" -> Translations.t("sym_breast_tenderness", language)
                "insomnia" -> if (language == "हिंदी") "अनिद्रा" else if (language == "తెలుగు") "నిద్రలేమి" else "Insomnia"
                "nausea" -> Translations.t("sym_nausea", language)
                "heavy bleeding" -> Translations.t("sym_heavy_bleeding", language)
                "severe cramps" -> Translations.t("sym_severe_cramps", language)
                "severe pain" -> Translations.t("sym_severe_pain", language)
                else -> symptom
            }
            items.add(localized)
        }

        return items.joinToString(", ")
    }
}
