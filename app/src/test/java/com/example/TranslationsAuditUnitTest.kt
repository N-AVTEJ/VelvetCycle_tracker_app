package com.example

import com.example.constants.Translations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TranslationsAuditUnitTest {

    private val devanagariRegex = Regex("[\\u0900-\\u097F]")
    private val teluguRegex = Regex("[\\u0C00-\\u0C7F]")
    private val formatSpecifierRegex = Regex("%(?:\\d+\\$)?[sd]")

    @Test
    fun `all three languages have identical key counts and identical key sets`() {
        assertEquals(listOf("English", "हिंदी", "తెలుగు"), Translations.languages)

        val enKeys = Translations.keysForLanguage("English")
        val hiKeys = Translations.keysForLanguage("हिंदी")
        val teKeys = Translations.keysForLanguage("తెలుగు")

        assertTrue("English translation table should not be empty", enKeys.isNotEmpty())
        assertEquals(
            "Key count mismatch between English and Hindi",
            enKeys.size,
            hiKeys.size
        )
        assertEquals(
            "Key count mismatch between English and Telugu",
            enKeys.size,
            teKeys.size
        )

        val missingInHindi = enKeys - hiKeys
        val extraInHindi = hiKeys - enKeys
        assertTrue("Missing keys in Hindi: $missingInHindi", missingInHindi.isEmpty())
        assertTrue("Extra keys in Hindi: $extraInHindi", extraInHindi.isEmpty())

        val missingInTelugu = enKeys - teKeys
        val extraInTelugu = teKeys - enKeys
        assertTrue("Missing keys in Telugu: $missingInTelugu", missingInTelugu.isEmpty())
        assertTrue("Extra keys in Telugu: $extraInTelugu", extraInTelugu.isEmpty())
    }

    @Test
    fun `no blank values and proper script used in Hindi and Telugu`() {
        val enMap = Translations.getAllForLanguage("English")
        val hiMap = Translations.getAllForLanguage("हिंदी")
        val teMap = Translations.getAllForLanguage("తెలుగు")

        enMap.keys.forEach { key ->
            val enVal = enMap[key].orEmpty()
            val hiVal = hiMap[key].orEmpty()
            val teVal = teMap[key].orEmpty()

            assertTrue("English value for '$key' is blank", enVal.isNotBlank())
            assertTrue("Hindi value for '$key' is blank", hiVal.isNotBlank())
            assertTrue("Telugu value for '$key' is blank", teVal.isNotBlank())

            assertFalse(
                "Hindi value for '$key' contains Telugu characters: $hiVal",
                teluguRegex.containsMatchIn(hiVal)
            )
            assertTrue(
                "Hindi value for '$key' must use Devanagari script: $hiVal",
                devanagariRegex.containsMatchIn(hiVal)
            )

            assertFalse(
                "Telugu value for '$key' contains Devanagari characters: $teVal",
                devanagariRegex.containsMatchIn(teVal)
            )
            assertTrue(
                "Telugu value for '$key' must use Telugu script: $teVal",
                teluguRegex.containsMatchIn(teVal)
            )
        }
    }

    @Test
    fun `printf format placeholders match across all languages`() {
        val enMap = Translations.getAllForLanguage("English")
        val hiMap = Translations.getAllForLanguage("हिंदी")
        val teMap = Translations.getAllForLanguage("తెలుగు")

        enMap.keys.forEach { key ->
            val enSpecs = formatSpecifierRegex.findAll(enMap.getValue(key)).map { it.value }.toList()
            val hiSpecs = formatSpecifierRegex.findAll(hiMap.getValue(key)).map { it.value }.toList()
            val teSpecs = formatSpecifierRegex.findAll(teMap.getValue(key)).map { it.value }.toList()

            assertEquals("Format specifier mismatch in Hindi for '$key'", enSpecs, hiSpecs)
            assertEquals("Format specifier mismatch in Telugu for '$key'", enSpecs, teSpecs)
        }
    }

    @Test
    fun `switching English to Hindi to Telugu and back to English resolves all core and phase 19-31 areas`() {
        val sampleKeys = listOf(
            // Onboarding & Welcome
            "onboarding_welcome_title", "onboarding_get_started", "onboarding_q1", "btn_finish",
            // Home & Cycle Ring & Streak & Comfort
            "tab_home", "cycle_ring_of_days", "streak_badge_label", "comfort_mode_toggle", "share_with_partner_btn",
            // Calendar & Past Cycles
            "tab_calendar", "past_cycles_header", "past_cycles_empty", "cal_wd_mon", "period_start_logged_toast",
            // Log & Voice Log
            "tab_log", "how_are_you_feeling", "voice_listening", "voice_perm_rationale_title", "sym_insomnia",
            // Insights (Anomaly, Doctor Flag, Confidence, Trends, Mood Chart)
            "insights_header", "anomaly_subtext", "doctor_flag_title", "confidence_building_label",
            "trend_cycle_length_title", "mood_pattern_title",
            // Settings & Profile Photo
            "settings_header", "profile_photo_title", "settings_lock_active_title",
            // Notifications & Day Before Period
            "notif_period_title", "notif_day_before_morning_title", "period_tomorrow_title", "prepare_today",
            // PIN & Lockout & Subscription
            "pin_header_unlock", "pin_setup_protect_title", "lockout_title", "sub_title"
        )

        sampleKeys.forEach { key ->
            val en = Translations.t(key, "English")
            val hi = Translations.t(key, "हिंदी")
            val te = Translations.t(key, "తెలుగు")
            val enAgain = Translations.t(key, "English")

            assertNotEquals("Key '$key' fell back to raw key in English", key, en)
            assertNotEquals("Key '$key' fell back to English in Hindi", en, hi)
            assertNotEquals("Key '$key' fell back to English in Telugu", en, te)
            assertNotEquals("Hindi and Telugu values collided for '$key'", hi, te)
            assertEquals("Round-trip back to English changed value for '$key'", en, enAgain)
        }
    }

    @Test
    fun `formatDate formats month names in localized scripts`() {
        val date = LocalDate.of(2026, 7, 15)
        val enDate = Translations.formatDate(date, "English")
        val hiDate = Translations.formatDate(date, "हिंदी")
        val teDate = Translations.formatDate(date, "తెలుగు")

        assertEquals("15 Jul 2026", enDate)
        assertTrue("Hindi formatted date should use Devanagari: $hiDate", devanagariRegex.containsMatchIn(hiDate))
        assertTrue("Telugu formatted date should use Telugu script: $teDate", teluguRegex.containsMatchIn(teDate))
    }
}
