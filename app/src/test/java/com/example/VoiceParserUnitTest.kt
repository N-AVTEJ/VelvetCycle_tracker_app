package com.example

import com.example.constants.Translations
import com.example.utils.VoiceParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceParserUnitTest {

    @Test
    fun parseVoiceToLog_crampsAndTired_ticksCrampsAndFatigue() {
        val result = VoiceParser.parseVoiceToLog("I have cramps and feel tired")
        assertEquals(listOf("Cramps", "Fatigue"), result.symptoms)
        assertNull(result.mood)
        assertNull(result.flow)
        assertTrue(result.hasMatches)
    }

    @Test
    fun parseVoiceToLog_extractsMoodFlowAndMultipleSymptoms() {
        val result = VoiceParser.parseVoiceToLog(
            "Feeling sad today, heavy flow with headache, bloating, and back pain"
        )
        assertEquals("😔", result.mood)
        assertEquals("Heavy", result.flow)
        assertTrue(result.symptoms.containsAll(listOf("Headache", "Bloating", "Back pain", "Heavy bleeding")))
    }

    @Test
    fun parseVoiceToLog_handlesAllFlowAndMoodBuckets() {
        assertEquals("😐", VoiceParser.parseVoiceToLog("Feeling okay today").mood)
        assertEquals("🙂", VoiceParser.parseVoiceToLog("Feeling happy").mood)
        assertEquals("😄", VoiceParser.parseVoiceToLog("Feeling great today").mood)

        assertEquals("Medium", VoiceParser.parseVoiceToLog("medium flow today").flow)
        assertEquals("Light", VoiceParser.parseVoiceToLog("light flow today").flow)
        assertEquals("Spotting", VoiceParser.parseVoiceToLog("just some spotting").flow)
    }

    @Test
    fun parseVoiceToLog_deduplicatesFatigueKeywordsAndHandlesNoMatches() {
        val fatigue = VoiceParser.parseVoiceToLog("I feel very tired and extreme fatigue")
        assertEquals(listOf("Fatigue"), fatigue.symptoms)

        val empty = VoiceParser.parseVoiceToLog("Just went for a walk in the park")
        assertFalse(empty.hasMatches)
        assertTrue(empty.symptoms.isEmpty())
        assertNull(empty.mood)
        assertNull(empty.flow)
        assertEquals("", VoiceParser.formatDetectedSummary(empty, "English"))
    }

    @Test
    fun formatDetectedSummary_formatsStructuredMatchesWithoutTranscriptLeakage() {
        val parsed = VoiceParser.parseVoiceToLog("Feeling happy, light flow, cramps and nausea")
        val summary = VoiceParser.formatDetectedSummary(parsed, "English")

        assertTrue(summary.contains("🙂"))
        assertTrue(summary.contains("Light"))
        assertTrue(summary.contains("Cramps"))
        assertTrue(summary.contains("Nausea"))
        assertFalse(summary.contains("Feeling happy, light flow"))
    }

    @Test
    fun voiceLogStrings_localizedInHindiAndTelugu() {
        val keys = listOf(
            "voice_log_mic_desc",
            "voice_listening",
            "voice_heard_prefix",
            "voice_detected_prefix",
            "voice_perm_rationale_title",
            "voice_perm_denied_title",
            "voice_unavailable_tooltip"
        )
        for (lang in listOf("हिंदी", "తెలుగు")) {
            for (key in keys) {
                val translated = Translations.t(key, lang)
                assertTrue("$key should not be blank in $lang", translated.isNotBlank())
                assertFalse("$key should not return raw key in $lang", translated == key)
            }
        }
    }
}
