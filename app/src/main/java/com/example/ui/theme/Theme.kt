package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

data class VelvetColors(
    val background: Color,
    val cardBackground: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val pinkAccent: Color,
    val border: Color,
    val tabBackground: Color,
    val inputBackground: Color = Color(0xFFF8F8F8),
    val isDark: Boolean = false,
    val comfortBgStart: Color = Color(0xFFFFE6F0),
    val comfortBgEnd: Color = Color(0xFFFAD3E2),
    val comfortCardBackground: Color = Color(0xFFFFF8FA),
    val comfortBorder: Color = Color(0xFFF0B7CB),
    val comfortPillBackground: Color = Color(0xFFFCE6EF),
    val ringTrack: Color = CycleRingTrackLight,
    val phaseMenstruationColor: Color = PhaseMenstruationColor,
    val phaseFollicularColor: Color = PhaseFollicularColor,
    val phaseOvulationColor: Color = PhaseOvulationColor,
    val phaseLutealColor: Color = PhaseLutealColor,
    val periodCellBg: Color = SecondaryPink,
    val fertileCellBg: Color = FertileGreen,
    val warningContainerBg: Color = Color(0xFFFFF8E1),
    val warningBorder: Color = Color(0xFFFFE082),
    val warningTitleText: Color = Color(0xFF5D4037),
    val warningBodyText: Color = Color(0xFF8D6E63),
    val orangeNoticeBg: Color = Color(0xFFFFF3E0),
    val orangeNoticeBorder: Color = Color(0xFFFFCC80),
    val orangeNoticeText: Color = Color(0xFFE65100),
    val successBannerBg: Color = Color(0xFFE8F5E9),
    val successBannerIcon: Color = Color(0xFF2E7D32),
    val successBannerText: Color = Color(0xFF1B5E20)
)

val LightVelvetColors = VelvetColors(
    background = Color(0xFFFFF0F5),
    cardBackground = Color(0xFFFFFFFF),
    textPrimary = Color(0xFF1A1A2E),
    textSecondary = Color(0xFF888888),
    pinkAccent = Color(0xFFD4537E),
    border = Color(0xFFF0F0F0),
    tabBackground = Color(0xFFFFFFFF),
    inputBackground = Color(0xFFF8F8F8),
    isDark = false,
    comfortBgStart = Color(0xFFFFE6F0),
    comfortBgEnd = Color(0xFFF8D0E0),
    comfortCardBackground = Color(0xFFFFF8FA),
    comfortBorder = Color(0xFFEEB5C9),
    comfortPillBackground = Color(0xFFFBE6EF),
    ringTrack = CycleRingTrackLight,
    periodCellBg = SecondaryPink,
    fertileCellBg = FertileGreen,
    warningContainerBg = Color(0xFFFFF8E1),
    warningBorder = Color(0xFFFFE082),
    warningTitleText = Color(0xFF5D4037),
    warningBodyText = Color(0xFF8D6E63),
    orangeNoticeBg = Color(0xFFFFF3E0),
    orangeNoticeBorder = Color(0xFFFFCC80),
    orangeNoticeText = Color(0xFFE65100),
    successBannerBg = Color(0xFFE8F5E9),
    successBannerIcon = Color(0xFF2E7D32),
    successBannerText = Color(0xFF1B5E20)
)

val DarkVelvetColors = VelvetColors(
    background = Color(0xFF0D0D0D),
    cardBackground = Color(0xFF1A1A1A),
    textPrimary = Color(0xFFF5F5F5),
    textSecondary = Color(0xFFAAAAAA),
    pinkAccent = Color(0xFFD4537E),
    border = Color(0xFF2A2A2A),
    tabBackground = Color(0xFF111111),
    inputBackground = Color(0xFF1E1E1E),
    isDark = true,
    comfortBgStart = Color(0xFF3A2430),
    comfortBgEnd = Color(0xFF2C1B24),
    comfortCardBackground = Color(0xFF492E3D),
    comfortBorder = Color(0xFF6B4358),
    comfortPillBackground = Color(0xFF563647),
    ringTrack = CycleRingTrackDark,
    periodCellBg = DarkPeriodCellBg,
    fertileCellBg = DarkFertileCellBg,
    warningContainerBg = Color(0xFF261F10),
    warningBorder = Color(0xFF5C4818),
    warningTitleText = Color(0xFFFFE082),
    warningBodyText = Color(0xFFAAAAAA),
    orangeNoticeBg = Color(0xFF28190E),
    orangeNoticeBorder = Color(0xFF6B3E17),
    orangeNoticeText = Color(0xFFFFB74D),
    successBannerBg = Color(0xFF152918),
    successBannerIcon = Color(0xFF81C784),
    successBannerText = Color(0xFFA5D6A7)
)

val LocalVelvetColors = staticCompositionLocalOf { LightVelvetColors }

private val DarkColorScheme = darkColorScheme(
    primary = PrimaryPink,
    secondary = SecondaryPink,
    tertiary = Teal,
    background = Color(0xFF0D0D0D),
    surface = Color(0xFF1A1A1A),
    surfaceVariant = Color(0xFF1E1E1E),
    surfaceContainerHigh = Color(0xFF1A1A1A),
    outline = Color(0xFF2A2A2A),
    outlineVariant = Color(0xFF2A2A2A),
    error = Color(0xFFD32F2F),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFF4A1818),
    onErrorContainer = Color(0xFFFFDAD6),
    onPrimary = Color(0xFFFFFFFF),
    onSecondary = Color(0xFFF5F5F5),
    onBackground = Color(0xFFF5F5F5),
    onSurface = Color(0xFFF5F5F5),
    onSurfaceVariant = Color(0xFFAAAAAA)
)

private val LightColorScheme = lightColorScheme(
    primary = PrimaryPink,
    secondary = SecondaryPink,
    tertiary = Teal,
    background = LightPinkBg,
    surface = White,
    surfaceVariant = Color(0xFFF8F8F8),
    surfaceContainerHigh = White,
    outline = BorderColor,
    outlineVariant = BorderColor,
    error = Color(0xFFD32F2F),
    onError = White,
    errorContainer = Color(0xFFFDECEA),
    onErrorContainer = Color(0xFF8C1D18),
    onPrimary = White,
    onSecondary = DarkText,
    onBackground = DarkText,
    onSurface = DarkText,
    onSurfaceVariant = GrayText
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val velvetColors = if (darkTheme) DarkVelvetColors else LightVelvetColors

    CompositionLocalProvider(LocalVelvetColors provides velvetColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
