package com.example

import androidx.compose.ui.graphics.Color
import com.example.components.CycleRingHelper
import com.example.constants.Translations
import com.example.ui.theme.DarkVelvetColors
import com.example.ui.theme.LightVelvetColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CycleRingUnitTest {

    @Test
    fun `sweep angle computes cycleDay divided by cycleLength times 360`() {
        assertEquals(90f, CycleRingHelper.calculateSweepAngle(7, 28), 0.01f)
        assertEquals(180f, CycleRingHelper.calculateSweepAngle(14, 28), 0.01f)
        assertEquals(360f, CycleRingHelper.calculateSweepAngle(28, 28), 0.01f)
        // Clamped cleanly when cycleDay exceeds cycleLength or inputs are non-positive
        assertEquals(360f, CycleRingHelper.calculateSweepAngle(35, 28), 0.01f)
        assertEquals(0f, CycleRingHelper.calculateSweepAngle(5, 0), 0.01f)
        assertEquals(0f, CycleRingHelper.calculateSweepAngle(0, 28), 0.01f)
    }

    @Test
    fun `phase arc colors match specification for all four phases`() {
        for (palette in listOf(LightVelvetColors, DarkVelvetColors)) {
            assertEquals(Color(0xFFD4537E), CycleRingHelper.phaseColor("menstruation", palette))
            assertEquals(Color(0xFF4ECDC4), CycleRingHelper.phaseColor("follicular", palette))
            assertEquals(Color(0xFF4CAF50), CycleRingHelper.phaseColor("ovulation", palette))
            assertEquals(Color(0xFFFF8C42), CycleRingHelper.phaseColor("luteal", palette))
            // Case-insensitive handling
            assertEquals(Color(0xFF4CAF50), CycleRingHelper.phaseColor("Ovulation", palette))
        }
    }

    @Test
    fun `ring dimensions and 800ms animation duration match spec`() {
        assertEquals(160, CycleRingHelper.RING_DIAMETER_DP)
        assertEquals(12, CycleRingHelper.RING_STROKE_DP)
        assertEquals(800, CycleRingHelper.ANIMATION_DURATION_MS)
    }

    @Test
    fun `light and dark theme track colors adapt appropriately`() {
        assertEquals(Color(0xFFF0F0F0), LightVelvetColors.ringTrack)
        assertNotEquals(LightVelvetColors.ringTrack, DarkVelvetColors.ringTrack)
        assertNotEquals(DarkVelvetColors.cardBackground, DarkVelvetColors.ringTrack)
    }

    @Test
    fun `fallback check triggers on invalid cycle parameters`() {
        assertTrue(CycleRingHelper.hasValidRingData(1, 28))
        assertFalse(CycleRingHelper.hasValidRingData(0, 28))
        assertFalse(CycleRingHelper.hasValidRingData(5, 0))
        assertFalse(CycleRingHelper.hasValidRingData(-1, 28))
    }

    @Test
    fun `cycle ring strings resolve in all languages`() {
        for (lang in Translations.languages) {
            val ofDays = Translations.t("cycle_ring_of_days", lang, 28)
            val a11y = Translations.t("cycle_ring_day_label", lang, 7, 28, "Follicular")
            assertTrue("Missing ofDays for $lang", ofDays.contains("28") && ofDays != "cycle_ring_of_days")
            assertTrue("Missing a11y label for $lang", a11y.contains("7") && a11y.contains("28"))
        }
        assertEquals("of 28 days", Translations.t("cycle_ring_of_days", "English", 28))
    }
}
