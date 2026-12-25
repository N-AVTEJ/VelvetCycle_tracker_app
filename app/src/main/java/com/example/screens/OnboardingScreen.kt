package com.example.screens

import android.app.DatePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.LocalAppLanguage
import com.example.constants.Translations
import com.example.ui.theme.LocalVelvetColors
import com.example.utils.StorageHelper
import kotlinx.coroutines.delay
import java.time.LocalDate

enum class OnboardingDotState {
    COMPLETED,
    CURRENT,
    UPCOMING
}

object OnboardingNavigationHelper {
    const val STEP_WELCOME = 0
    const val STEP_NAME = 1
    const val STEP_LAST_PERIOD = 2
    const val STEP_PERIOD_DURATION = 3
    const val STEP_CYCLE_LENGTH = 4
    const val TOTAL_FORM_STEPS = 4

    const val SLIDE_DURATION_MS = 300
    const val CONTENT_FADE_DURATION_MS = 200

    fun initialStep(isOnboarded: Boolean): Int =
        if (isOnboarded) STEP_NAME else STEP_WELCOME

    fun shouldShowBackArrow(step: Int): Boolean =
        step in STEP_LAST_PERIOD..STEP_CYCLE_LENGTH

    fun progressForStep(step: Int): Float =
        (step.coerceIn(0, TOTAL_FORM_STEPS)).toFloat() / TOTAL_FORM_STEPS.toFloat()

    fun dotStateFor(dotIndex: Int, currentStep: Int): OnboardingDotState = when {
        dotIndex < currentStep -> OnboardingDotState.COMPLETED
        dotIndex == currentStep -> OnboardingDotState.CURRENT
        else -> OnboardingDotState.UPCOMING
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    storageHelper: StorageHelper,
    onOnboardingFinished: () -> Unit
) {
    val colors = LocalVelvetColors.current
    val lang = LocalAppLanguage.current

    val minStep = remember { OnboardingNavigationHelper.initialStep(storageHelper.isOnboarded) }
    var step by remember { mutableIntStateOf(minStep) }
    var hasNavigated by remember { mutableStateOf(false) }

    // Onboarding form state
    var name by remember { mutableStateOf(storageHelper.userName) }
    var lastPeriodStart by remember { mutableStateOf(storageHelper.lastPeriodStart) }
    var periodDuration by remember { mutableIntStateOf(storageHelper.periodDuration.coerceIn(1, 9)) }
    var cycleLength by remember { mutableIntStateOf(storageHelper.cycleLength.coerceIn(21, 35)) }

    val context = LocalContext.current

    val navigateToStep: (Int) -> Unit = { target ->
        if (target != step) {
            hasNavigated = true
            step = target
        }
    }

    BackHandler(enabled = step > minStep) {
        navigateToStep(step - 1)
    }

    // Localized Strings
    val backButtonLabel = Translations.t("btn_back", lang)
    val nextButtonLabel = Translations.t("btn_next", lang)
    val finishButtonLabel = Translations.t("btn_finish", lang)

    val step1Title = Translations.t("onboarding_q1", lang)
    val step1Placeholder = Translations.t("onboarding_name_placeholder", lang)

    val step2Title = Translations.t("onboarding_q2", lang)
    val step2Subtitle = Translations.t("onboarding_last_period_sub", lang)

    val step3Title = Translations.t("onboarding_q3", lang)
    val step4Title = Translations.t("onboarding_q4", lang)

    val animatedProgress by animateFloatAsState(
        targetValue = OnboardingNavigationHelper.progressForStep(step),
        animationSpec = tween(durationMillis = OnboardingNavigationHelper.SLIDE_DURATION_MS),
        label = "onboarding_progress_bar"
    )

    Scaffold(
        containerColor = colors.background
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar + step indicator dots + thin progress bar (shown on steps 1..4)
            if (step >= OnboardingNavigationHelper.STEP_NAME) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        if (OnboardingNavigationHelper.shouldShowBackArrow(step)) {
                            IconButton(
                                onClick = { navigateToStep(step - 1) },
                                modifier = Modifier.testTag("onboarding_back_arrow")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = backButtonLabel,
                                    tint = colors.textPrimary
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.size(48.dp))
                        }

                        Text(
                            text = Translations.t("app_name", lang),
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.pinkAccent,
                            letterSpacing = 0.8.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )

                        Spacer(modifier = Modifier.size(48.dp))
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = Translations.t("onboarding_welcome_subtitle", lang),
                        fontSize = 14.sp,
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    // Step Indicator Dots:
                    // current -> larger pink filled
                    // completed -> smaller pink filled
                    // upcoming -> small grey outline
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_step_dots")
                    ) {
                        for (i in OnboardingNavigationHelper.STEP_NAME..OnboardingNavigationHelper.TOTAL_FORM_STEPS) {
                            val dotState = OnboardingNavigationHelper.dotStateFor(i, step)
                            val targetSize = if (dotState == OnboardingDotState.CURRENT) 14.dp else 8.dp
                            val dotSize by animateDpAsState(
                                targetValue = targetSize,
                                animationSpec = tween(durationMillis = OnboardingNavigationHelper.SLIDE_DURATION_MS),
                                label = "dot_size_$i"
                            )
                            val upcomingColor = colors.textSecondary.copy(alpha = 0.45f)

                            Box(
                                modifier = Modifier
                                    .size(dotSize)
                                    .clip(CircleShape)
                                    .background(
                                        when (dotState) {
                                            OnboardingDotState.CURRENT,
                                            OnboardingDotState.COMPLETED -> colors.pinkAccent
                                            OnboardingDotState.UPCOMING -> Color.Transparent
                                        }
                                    )
                                    .then(
                                        if (dotState == OnboardingDotState.UPCOMING) {
                                            Modifier.border(
                                                width = 1.5.dp,
                                                color = upcomingColor,
                                                shape = CircleShape
                                            )
                                        } else {
                                            Modifier
                                        }
                                    )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Thin pink progress bar below dots filling left to right
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.72f)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(colors.border.copy(alpha = 0.45f))
                            .testTag("onboarding_progress_bar")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animatedProgress.coerceIn(0f, 1f))
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(2.dp))
                                .background(colors.pinkAccent)
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(12.dp))
            }

            // Main animated step container
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        val isForward = targetState > initialState
                        val slideDuration = OnboardingNavigationHelper.SLIDE_DURATION_MS
                        if (isForward) {
                            (slideInHorizontally(animationSpec = tween(slideDuration)) { fullWidth -> fullWidth } togetherWith
                                slideOutHorizontally(animationSpec = tween(slideDuration)) { fullWidth -> -fullWidth })
                                .using(SizeTransform(clip = false))
                        } else {
                            (slideInHorizontally(animationSpec = tween(slideDuration)) { fullWidth -> -fullWidth } togetherWith
                                slideOutHorizontally(animationSpec = tween(slideDuration)) { fullWidth -> fullWidth })
                                .using(SizeTransform(clip = false))
                        }
                    },
                    label = "onboarding_step_slide"
                ) { targetStep ->
                    // Step content fades in (0 -> 1 over 200ms) right after the 300ms slide completes
                    val contentAlpha = remember(targetStep) {
                        Animatable(if (hasNavigated) 0f else 1f)
                    }
                    LaunchedEffect(targetStep) {
                        if (contentAlpha.value < 1f) {
                            delay(OnboardingNavigationHelper.SLIDE_DURATION_MS.toLong())
                            contentAlpha.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(durationMillis = OnboardingNavigationHelper.CONTENT_FADE_DURATION_MS)
                            )
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { alpha = contentAlpha.value }
                    ) {
                        when (targetStep) {
                            OnboardingNavigationHelper.STEP_WELCOME -> {
                                Box(
                                    modifier = Modifier
                                        .size(124.dp)
                                        .clip(CircleShape)
                                        .background(colors.pinkAccent.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "🪷",
                                        fontSize = 64.sp,
                                        textAlign = TextAlign.Center
                                    )
                                }

                                Spacer(modifier = Modifier.height(28.dp))

                                Text(
                                    text = Translations.t("onboarding_welcome_title", lang),
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary,
                                    textAlign = TextAlign.Center,
                                    lineHeight = 32.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                )

                                Spacer(modifier = Modifier.height(12.dp))

                                Text(
                                    text = Translations.t("onboarding_welcome_subtitle", lang),
                                    fontSize = 16.sp,
                                    color = colors.textSecondary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )

                                Spacer(modifier = Modifier.height(36.dp))

                                Button(
                                    onClick = { navigateToStep(OnboardingNavigationHelper.STEP_NAME) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.pinkAccent,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .widthIn(max = 320.dp)
                                        .height(54.dp)
                                        .testTag("onboarding_get_started_btn")
                                ) {
                                    Text(
                                        text = Translations.t("onboarding_get_started", lang),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.Default.ChevronRight,
                                        contentDescription = null
                                    )
                                }
                            }

                            OnboardingNavigationHelper.STEP_NAME -> {
                                Text(
                                    text = step1Title,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(24.dp))
                                OutlinedTextField(
                                    value = name,
                                    onValueChange = { name = it },
                                    placeholder = {
                                        Text(
                                            text = step1Placeholder,
                                            color = colors.textSecondary.copy(alpha = 0.6f)
                                        )
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Words,
                                        imeAction = ImeAction.Done
                                    ),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = colors.pinkAccent,
                                        unfocusedBorderColor = colors.border,
                                        focusedTextColor = colors.textPrimary,
                                        unfocusedTextColor = colors.textPrimary,
                                        focusedContainerColor = colors.inputBackground,
                                        unfocusedContainerColor = colors.inputBackground,
                                        cursorColor = colors.pinkAccent
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("username_input")
                                        .padding(horizontal = 8.dp),
                                    shape = RoundedCornerShape(16.dp)
                                )
                            }

                            OnboardingNavigationHelper.STEP_LAST_PERIOD -> {
                                Text(
                                    text = step2Title,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(24.dp))

                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp)
                                        .clickable {
                                            val dialogTheme = if (colors.isDark) {
                                                android.R.style.Theme_DeviceDefault_Dialog_Alert
                                            } else {
                                                android.R.style.Theme_DeviceDefault_Light_Dialog_Alert
                                            }
                                            DatePickerDialog(
                                                context,
                                                dialogTheme,
                                                { _, year, month, dayOfMonth ->
                                                    lastPeriodStart = LocalDate.of(year, month + 1, dayOfMonth)
                                                },
                                                lastPeriodStart.year,
                                                lastPeriodStart.monthValue - 1,
                                                lastPeriodStart.dayOfMonth
                                            ).show()
                                        },
                                    colors = CardDefaults.cardColors(containerColor = colors.cardBackground),
                                    shape = RoundedCornerShape(16.dp),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(20.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column {
                                            Text(
                                                text = step2Subtitle,
                                                fontSize = 12.sp,
                                                color = colors.textSecondary
                                            )
                                            Text(
                                                text = Translations.formatDate(lastPeriodStart, lang),
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = colors.textPrimary,
                                                modifier = Modifier.padding(top = 4.dp)
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.Default.CalendarMonth,
                                            contentDescription = Translations.t("onboarding_pick_date_desc", lang),
                                            tint = colors.pinkAccent,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }
                            }

                            OnboardingNavigationHelper.STEP_PERIOD_DURATION -> {
                                Text(
                                    text = step3Title,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                                Spacer(modifier = Modifier.height(24.dp))

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp)
                                ) {
                                    (1..9).forEach { num ->
                                        val isSelected = periodDuration == num
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .size(48.dp)
                                                .clip(CircleShape)
                                                .background(if (isSelected) colors.pinkAccent else colors.inputBackground)
                                                .border(
                                                    width = 1.dp,
                                                    color = if (isSelected) colors.pinkAccent else colors.border,
                                                    shape = CircleShape
                                                )
                                                .semantics {
                                                    stateDescription = Translations.t(if (isSelected) "comfort_selected_state" else "comfort_not_selected_state", lang)
                                                }
                                                .clickable { periodDuration = num }
                                        ) {
                                            Text(
                                                text = num.toString(),
                                                fontSize = 16.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isSelected) Color.White else colors.textPrimary
                                            )
                                        }
                                    }
                                }
                            }

                            OnboardingNavigationHelper.STEP_CYCLE_LENGTH -> {
                                Text(
                                    text = step4Title,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                                Spacer(modifier = Modifier.height(24.dp))

                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(5),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                ) {
                                    items(15) { index ->
                                        val num = 21 + index
                                        val isSelected = cycleLength == num
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .aspectRatio(1f)
                                                .clip(CircleShape)
                                                .background(if (isSelected) colors.pinkAccent else colors.inputBackground)
                                                .border(
                                                    width = 1.dp,
                                                    color = if (isSelected) colors.pinkAccent else colors.border,
                                                    shape = CircleShape
                                                )
                                                .semantics {
                                                    stateDescription = Translations.t(if (isSelected) "comfort_selected_state" else "comfort_not_selected_state", lang)
                                                }
                                                .clickable { cycleLength = num }
                                        ) {
                                            Text(
                                                text = num.toString(),
                                                fontSize = 16.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isSelected) Color.White else colors.textPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom controls bar (shown on steps 1..4)
            if (step >= OnboardingNavigationHelper.STEP_NAME) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (OnboardingNavigationHelper.shouldShowBackArrow(step)) {
                        OutlinedButton(
                            onClick = { navigateToStep(step - 1) },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.pinkAccent),
                            border = BorderStroke(1.dp, colors.pinkAccent),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .padding(end = 8.dp)
                                .testTag("back_button")
                        ) {
                            Icon(imageVector = Icons.Default.ChevronLeft, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(backButtonLabel, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                    }

                    Button(
                        onClick = {
                            if (step < OnboardingNavigationHelper.STEP_CYCLE_LENGTH) {
                                navigateToStep(step + 1)
                            } else {
                                // Save user cycle data
                                storageHelper.userName = name.trim()
                                storageHelper.lastPeriodStart = lastPeriodStart
                                storageHelper.periodDuration = periodDuration
                                storageHelper.cycleLength = cycleLength
                                storageHelper.isOnboarded = true

                                // Reschedule alerts
                                com.example.utils.NotificationHelper.scheduleAllNotifications(context, storageHelper)

                                onOnboardingFinished()
                            }
                        },
                        enabled = step != OnboardingNavigationHelper.STEP_NAME || name.trim().isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.pinkAccent,
                            disabledContainerColor = colors.pinkAccent.copy(alpha = 0.4f),
                            contentColor = Color.White,
                            disabledContentColor = Color.White.copy(alpha = 0.6f)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .padding(start = if (OnboardingNavigationHelper.shouldShowBackArrow(step)) 8.dp else 0.dp)
                            .testTag(
                                if (step == OnboardingNavigationHelper.STEP_CYCLE_LENGTH) "submit_button" else "next_button"
                            )
                    ) {
                        Text(
                            text = if (step == OnboardingNavigationHelper.STEP_CYCLE_LENGTH) finishButtonLabel else nextButtonLabel,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        if (step < OnboardingNavigationHelper.STEP_CYCLE_LENGTH) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(imageVector = Icons.Default.ChevronRight, contentDescription = null)
                        }
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}
