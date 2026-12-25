package com.example

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.DarkVelvetColors
import com.example.ui.theme.LightVelvetColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DarkModeThemeUnitTest {

    @Test
    fun darkVelvetColors_matchExactPhase33Spec() {
        assertTrue(DarkVelvetColors.isDark)
        assertEquals(Color(0xFF0D0D0D), DarkVelvetColors.background)
        assertEquals(Color(0xFF1A1A1A), DarkVelvetColors.cardBackground)
        assertEquals(Color(0xFFF5F5F5), DarkVelvetColors.textPrimary)
        assertEquals(Color(0xFFAAAAAA), DarkVelvetColors.textSecondary)
        assertEquals(Color(0xFF2A2A2A), DarkVelvetColors.border)
        assertEquals(Color(0xFF111111), DarkVelvetColors.tabBackground)
        assertEquals(Color(0xFF1E1E1E), DarkVelvetColors.inputBackground)
        assertEquals(Color(0xFFD4537E), DarkVelvetColors.pinkAccent)
    }

    @Test
    fun lightVelvetColors_matchExactPhase33Spec() {
        assertFalse(LightVelvetColors.isDark)
        assertEquals(Color(0xFFFFF0F5), LightVelvetColors.background)
        assertEquals(Color(0xFFFFFFFF), LightVelvetColors.cardBackground)
        assertEquals(Color(0xFF1A1A2E), LightVelvetColors.textPrimary)
        assertEquals(Color(0xFF888888), LightVelvetColors.textSecondary)
        assertEquals(Color(0xFFF0F0F0), LightVelvetColors.border)
        assertEquals(Color(0xFFFFFFFF), LightVelvetColors.tabBackground)
        assertEquals(Color(0xFFF8F8F8), LightVelvetColors.inputBackground)
        assertEquals(Color(0xFFD4537E), LightVelvetColors.pinkAccent)
    }

    @Test
    fun darkAndLightSemanticSurfaces_areDistinctExceptAccent() {
        assertEquals(LightVelvetColors.pinkAccent, DarkVelvetColors.pinkAccent)
        assertNotEquals(LightVelvetColors.periodCellBg, DarkVelvetColors.periodCellBg)
        assertNotEquals(LightVelvetColors.fertileCellBg, DarkVelvetColors.fertileCellBg)
        assertNotEquals(LightVelvetColors.warningContainerBg, DarkVelvetColors.warningContainerBg)
        assertNotEquals(LightVelvetColors.orangeNoticeBg, DarkVelvetColors.orangeNoticeBg)
        assertNotEquals(LightVelvetColors.successBannerBg, DarkVelvetColors.successBannerBg)
        assertNotEquals(LightVelvetColors.comfortBgStart, DarkVelvetColors.comfortBgStart)
        assertNotEquals(LightVelvetColors.ringTrack, DarkVelvetColors.ringTrack)
    }
}
