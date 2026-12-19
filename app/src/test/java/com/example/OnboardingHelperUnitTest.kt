package com.example

import com.example.constants.Translations
import com.example.screens.OnboardingDotState
import com.example.screens.OnboardingNavigationHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingHelperUnitTest {

    @Test
    fun `initial step shows welcome on first open only`() {
        assertEquals(OnboardingNavigationHelper.STEP_WELCOME, OnboardingNavigationHelper.initialStep(false))
        assertEquals(OnboardingNavigationHelper.STEP_NAME, OnboardingNavigationHelper.initialStep(true))
    }

    @Test
    fun `back arrow shown on steps 2 3 4 only`() {
        assertFalse(OnboardingNavigationHelper.shouldShowBackArrow(0))
        assertFalse(OnboardingNavigationHelper.shouldShowBackArrow(1))
        assertTrue(OnboardingNavigationHelper.shouldShowBackArrow(2))
        assertTrue(OnboardingNavigationHelper.shouldShowBackArrow(3))
        assertTrue(OnboardingNavigationHelper.shouldShowBackArrow(4))
    }

    @Test
    fun `progress bar fraction fills left to right across steps 1 to 4`() {
        assertEquals(0f, OnboardingNavigationHelper.progressForStep(0), 0.001f)
        assertEquals(0.25f, OnboardingNavigationHelper.progressForStep(1), 0.001f)
        assertEquals(0.50f, OnboardingNavigationHelper.progressForStep(2), 0.001f)
        assertEquals(0.75f, OnboardingNavigationHelper.progressForStep(3), 0.001f)
        assertEquals(1.0f, OnboardingNavigationHelper.progressForStep(4), 0.001f)
    }

    @Test
    fun `step dots track completed current and upcoming states`() {
        // On step 3: dots 1,2 completed, 3 current, 4 upcoming
        assertEquals(OnboardingDotState.COMPLETED, OnboardingNavigationHelper.dotStateFor(1, 3))
        assertEquals(OnboardingDotState.COMPLETED, OnboardingNavigationHelper.dotStateFor(2, 3))
        assertEquals(OnboardingDotState.CURRENT, OnboardingNavigationHelper.dotStateFor(3, 3))
        assertEquals(OnboardingDotState.UPCOMING, OnboardingNavigationHelper.dotStateFor(4, 3))
    }

    @Test
    fun `animation timing constants match 300ms slide and 200ms fade`() {
        assertEquals(300, OnboardingNavigationHelper.SLIDE_DURATION_MS)
        assertEquals(200, OnboardingNavigationHelper.CONTENT_FADE_DURATION_MS)
    }

    @Test
    fun `welcome strings resolve across all supported languages`() {
        for (lang in Translations.languages) {
            val title = Translations.t("onboarding_welcome_title", lang)
            val subtitle = Translations.t("onboarding_welcome_subtitle", lang)
            val cta = Translations.t("onboarding_get_started", lang)
            assertTrue("Missing welcome title for $lang", title.isNotBlank() && title != "onboarding_welcome_title")
            assertTrue("Missing welcome subtitle for $lang", subtitle.isNotBlank() && subtitle != "onboarding_welcome_subtitle")
            assertTrue("Missing get started CTA for $lang", cta.isNotBlank() && cta != "onboarding_get_started")
        }
        assertEquals("Welcome to VelvetCycle 🌸", Translations.t("onboarding_welcome_title", "English"))
        assertEquals("Your personal cycle companion", Translations.t("onboarding_welcome_subtitle", "English"))
        assertEquals("Get started", Translations.t("onboarding_get_started", "English"))
    }
}
