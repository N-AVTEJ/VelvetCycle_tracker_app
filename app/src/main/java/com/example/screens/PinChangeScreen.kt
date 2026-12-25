package com.example.screens

import android.widget.Toast
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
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
fun PinChangeScreen(
    storageHelper: StorageHelper,
    onFinished: () -> Unit,
    onCancel: () -> Unit
) {
    val colors = LocalVelvetColors.current
    val lang = LocalAppLanguage.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var step by remember { mutableStateOf(1) } // 1: Verify Old, 2: Enter New, 3: Confirm New, 4: Success
    var oldPinEntered by remember { mutableStateOf("") }
    var newPin1 by remember { mutableStateOf("") }
    var currentPinInput by remember { mutableStateOf("") }

    var localWrongTries by remember { mutableStateOf(0) }
    var isShaking by remember { mutableStateOf(false) }
    var flashSuccess by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }

    val handleDigitClick: (String) -> Unit = { digit ->
        if (localWrongTries >= 3) {
            errorMessage = Translations.t("pin_change_too_many", lang)
        } else if (currentPinInput.length < 4) {
            currentPinInput += digit
            errorMessage = ""

            if (currentPinInput.length == 4) {
                scope.launch {
                    delay(150)
                    val input = currentPinInput
                    currentPinInput = ""

                    when (step) {
                        1 -> {
                            // Verify current PIN
                            val savedPin = storageHelper.userPin
                            if (savedPin == input) {
                                flashSuccess = true
                                delay(300)
                                flashSuccess = false
                                step = 2
                            } else {
                                localWrongTries++
                                isShaking = true
                                if (localWrongTries >= 3) {
                                    errorMessage = Translations.t("pin_change_too_many", lang)
                                } else {
                                    val remaining = 3 - localWrongTries
                                    errorMessage = Translations.t("pin_err_remaining", lang, remaining)
                                }
                                delay(500)
                                isShaking = false
                            }
                        }
                        2 -> {
                            newPin1 = input
                            step = 3
                        }
                        3 -> {
                            if (newPin1 == input) {
                                flashSuccess = true
                                delay(400)
                                storageHelper.userPin = input
                                flashSuccess = false
                                step = 4
                            } else {
                                errorMessage = Translations.t("pin_err_mismatch_restart", lang)
                                isShaking = true
                                delay(500)
                                isShaking = false
                                step = 2 // back to enter new
                            }
                        }
                    }
                }
            }
        }
    }

    val handleDeleteClick = {
        if (localWrongTries < 3 && currentPinInput.isNotEmpty()) {
            currentPinInput = currentPinInput.dropLast(1)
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
            if (step < 4) {
                val headerText = when (step) {
                    1 -> Translations.t("pin_header_change", lang)
                    2 -> Translations.t("pin_change_new_header", lang)
                    else -> Translations.t("pin_change_confirm_header", lang)
                }

                val subtext = when (step) {
                    1 -> Translations.t("pin_change_sub_1", lang)
                    2 -> Translations.t("pin_change_sub_2", lang)
                    else -> Translations.t("pin_change_sub_3", lang)
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp)
                        .testTag("change_step_$step"),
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
                            enteredLength = currentPinInput.length,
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

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(bottom = 16.dp)
                    ) {
                        NumberPad(
                            onDigitClick = handleDigitClick,
                            onDeleteClick = handleDeleteClick,
                            showBiometric = false,
                            modifier = Modifier.padding(bottom = 16.dp)
                        )

                        TextButton(
                            onClick = onCancel,
                            modifier = Modifier.testTag("change_cancel_button")
                        ) {
                            Text(
                                text = Translations.t("share_cancel_btn", lang),
                                color = colors.pinkAccent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }
                    }
                }
            } else {
                // Success step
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
                        .testTag("change_step_4"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(96.dp)
                                .clip(CircleShape)
                                .background(colors.successBannerBg)
                                .testTag("change_success_checkmark_container"),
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
                            text = Translations.t("pin_change_success_title", lang),
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = Translations.t("pin_change_success_body", lang),
                            fontSize = 15.sp,
                            color = colors.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }

                    Button(
                        onClick = onFinished,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.pinkAccent),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("change_success_done_button")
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
