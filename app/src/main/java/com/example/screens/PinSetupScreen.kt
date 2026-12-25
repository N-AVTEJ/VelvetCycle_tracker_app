package com.example.screens

import android.widget.Toast
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.LocalAppLanguage
import com.example.components.NumberPad
import com.example.components.PinDots
import com.example.constants.Translations
import com.example.ui.theme.LocalVelvetColors
import com.example.utils.StorageHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun PinSetupScreen(
    storageHelper: StorageHelper,
    onFinished: () -> Unit,
    onCancel: () -> Unit
) {
    val colors = LocalVelvetColors.current
    val lang = LocalAppLanguage.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var step by remember { mutableStateOf(1) }
    var firstPin by remember { mutableStateOf("") }
    var enteredPin by remember { mutableStateOf("") }
    var isShaking by remember { mutableStateOf(false) }
    var flashSuccess by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }
    var enableBiometrics by remember { mutableStateOf(storageHelper.biometricEnabled) }

    val handleDigitClick: (String) -> Unit = { digit ->
        if (enteredPin.length < 4) {
            enteredPin += digit
            errorMessage = ""

            if (enteredPin.length == 4) {
                scope.launch {
                    delay(150)
                    val pin = enteredPin
                    enteredPin = ""

                    if (step == 2) {
                        firstPin = pin
                        step = 3
                    } else if (step == 3) {
                        if (firstPin == pin) {
                            flashSuccess = true
                            delay(400)
                            storageHelper.userPin = pin
                            flashSuccess = false
                            step = 4
                        } else {
                            errorMessage = Translations.t("pin_setup_mismatch", lang)
                            isShaking = true
                            delay(500)
                            isShaking = false
                            enteredPin = ""
                            step = 2 // Go back to step 2 to choose a PIN again
                        }
                    }
                }
            }
        }
    }

    val handleDeleteClick = {
        if (enteredPin.isNotEmpty()) {
            enteredPin = enteredPin.dropLast(1)
            errorMessage = ""
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = colors.background
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when (step) {
                1 -> {
                    // STEP 1: Privacy Pitch Screen
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp)
                            .testTag("setup_step_1"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Header
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(top = 40.dp)
                        ) {
                            Text(
                                text = Translations.t("app_name", lang),
                                fontSize = 32.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.pinkAccent,
                                letterSpacing = 1.sp,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                            Text(
                                text = Translations.t("pin_setup_protect_title", lang),
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = Translations.t("pin_setup_protect_body", lang),
                                fontSize = 15.sp,
                                color = colors.textSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }

                        // Bullets
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            BulletItem(
                                icon = "🔒",
                                text = Translations.t("pin_setup_bullet_1", lang)
                            )
                            BulletItem(
                                icon = "📵",
                                text = Translations.t("pin_setup_bullet_2", lang)
                            )
                            BulletItem(
                                icon = "🧮",
                                text = Translations.t("pin_setup_bullet_3", lang)
                            )
                        }

                        // Action Buttons
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Button(
                                onClick = { step = 2 },
                                colors = ButtonDefaults.buttonColors(containerColor = colors.pinkAccent),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .testTag("setup_set_pin_button")
                            ) {
                                Text(
                                    text = Translations.t("btn_set_pin", lang),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }

                            Text(
                                text = Translations.t("pin_setup_skip", lang),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.pinkAccent,
                                modifier = Modifier
                                    .clickable { onCancel() }
                                    .padding(8.dp)
                                    .testTag("setup_skip_button")
                            )
                        }
                    }
                }
                2, 3 -> {
                    // STEP 2 & 3: Create and Confirm PIN
                    val headerText = if (step == 2) {
                        Translations.t("pin_header_setup", lang)
                    } else {
                        Translations.t("pin_header_confirm", lang)
                    }

                    val subtext = if (step == 2) {
                        Translations.t("pin_setup_choose_sub", lang)
                    } else {
                        Translations.t("pin_setup_reenter_sub", lang)
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp)
                            .testTag("setup_step_$step"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(top = 40.dp)
                        ) {
                            Text(
                                text = headerText,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = subtext,
                                fontSize = 15.sp,
                                color = colors.textSecondary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(40.dp))

                            PinDots(
                                enteredLength = enteredPin.length,
                                isShaking = isShaking,
                                flashSuccess = flashSuccess,
                                modifier = Modifier.padding(bottom = 16.dp)
                            )

                            if (errorMessage.isNotEmpty()) {
                                Text(
                                    text = errorMessage,
                                    color = MaterialTheme.colorScheme.error,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(top = 8.dp)
                                )
                            }
                        }

                        NumberPad(
                            onDigitClick = handleDigitClick,
                            onDeleteClick = handleDeleteClick,
                            showBiometric = false,
                            modifier = Modifier.padding(bottom = 16.dp)
                        )
                    }
                }
                4 -> {
                    // STEP 4: Success Screen
                    val checkmarkScale = remember { Animatable(0f) }
                    LaunchedEffect(Unit) {
                        checkmarkScale.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessLow
                            )
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp)
                            .testTag("setup_step_4"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.Center
                        ) {
                            // Green check circle
                            Box(
                                modifier = Modifier
                                    .size(96.dp)
                                    .clip(CircleShape)
                                    .background(colors.successBannerBg)
                                    .testTag("success_checkmark_container"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = Translations.t("pin_success_desc", lang),
                                    tint = if (colors.isDark) colors.successBannerIcon else Color(0xFF4CAF50),
                                    modifier = Modifier
                                        .size(48.dp)
                                        .graphicsLayer {
                                            scaleX = checkmarkScale.value
                                            scaleY = checkmarkScale.value
                                        }
                                )
                            }

                            Spacer(modifier = Modifier.height(24.dp))

                            Text(
                                text = Translations.t("pin_setup_success_title", lang),
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                text = Translations.t("pin_setup_success_body", lang),
                                fontSize = 15.sp,
                                color = colors.textSecondary,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(40.dp))

                            // Biometrics Option Toggle
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth(0.9f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.cardBackground)
                                    .padding(16.dp)
                                    .testTag("biometric_setup_option"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = Translations.t("pin_setup_enable_bio_title", lang),
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.textPrimary
                                    )
                                    Text(
                                        text = Translations.t("pin_setup_enable_bio_sub", lang),
                                        fontSize = 12.sp,
                                        color = colors.textSecondary
                                    )
                                }
                                Switch(
                                    checked = enableBiometrics,
                                    onCheckedChange = { checked ->
                                        enableBiometrics = checked
                                        storageHelper.biometricEnabled = checked
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = colors.pinkAccent,
                                        uncheckedThumbColor = colors.textSecondary,
                                        uncheckedTrackColor = colors.border
                                    ),
                                    modifier = Modifier.testTag("biometric_setup_switch")
                                )
                            }
                        }

                        // Done Button
                        Button(
                            onClick = {
                                storageHelper.isOnboarded = true
                                onFinished()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.pinkAccent),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .testTag("setup_success_done_button")
                        ) {
                            Text(
                                text = Translations.t("btn_done", lang),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BulletItem(icon: String, text: String) {
    val colors = LocalVelvetColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(colors.pinkAccent.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center
        ) {
            Text(text = icon, fontSize = 20.sp)
        }
        Text(
            text = text,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = colors.textPrimary,
            modifier = Modifier.weight(1f)
        )
    }
}
