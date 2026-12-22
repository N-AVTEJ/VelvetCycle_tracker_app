package com.example.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.example.LocalAppLanguage
import com.example.constants.Translations
import com.example.ui.theme.LocalVelvetColors
import com.example.utils.LogData
import com.example.utils.StorageHelper
import com.example.utils.VoiceParser
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LogScreen(storageHelper: StorageHelper) {
    val context = LocalContext.current
    val colors = LocalVelvetColors.current
    val lang = LocalAppLanguage.current

    val today = LocalDate.now()
    val todayStr = today.toString()
    val formattedDate = Translations.formatDate(today, lang)

    // Load existing log
    val existingLog = remember(todayStr) { storageHelper.getLog(todayStr) }

    var selectedMood by remember { mutableStateOf(existingLog?.mood ?: "") }
    var selectedFlow by remember { mutableStateOf(existingLog?.flow ?: "") }
    var selectedSymptoms by remember { mutableStateOf(existingLog?.symptoms?.toSet() ?: emptySet()) }
    var notesText by remember { mutableStateOf(existingLog?.notes ?: "") }

    val scrollState = rememberScrollState()

    val lastPeriodStart = storageHelper.lastPeriodStart
    val cycleLength = storageHelper.cycleLength
    val isDayBefore = com.example.utils.CycleEngine.isDayBeforePeriod(lastPeriodStart, cycleLength)

    // Phase 24: Voice-to-Log transient in-memory state (never persisted to disk)
    val isSpeechAvailable = remember(context) { SpeechRecognizer.isRecognitionAvailable(context) }
    var isListening by remember { mutableStateOf(false) }
    var lastSpeechActivityMs by remember { mutableLongStateOf(0L) }
    var heardTranscript by remember { mutableStateOf<String?>(null) }
    var detectedSummary by remember { mutableStateOf<String?>(null) }
    var voiceErrorMessage by remember { mutableStateOf<String?>(null) }
    var showMicRationaleDialog by remember { mutableStateOf(false) }
    var showMicSettingsDialog by remember { mutableStateOf(false) }
    var hasShownSettingsRedirectThisSession by remember { mutableStateOf(false) }

    val speechRecognizer = remember(context, isSpeechAvailable) {
        if (isSpeechAvailable) SpeechRecognizer.createSpeechRecognizer(context) else null
    }

    val startVoiceListening: () -> Unit = {
        if (speechRecognizer != null) {
            voiceErrorMessage = null
            heardTranscript = null
            detectedSummary = null
            lastSpeechActivityMs = System.currentTimeMillis()
            val localeTag = when (lang) {
                "हिंदी" -> "hi-IN"
                "తెలుగు" -> "te-IN"
                else -> Locale.getDefault().toLanguageTag()
            }
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 5000L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 5000L)
            }
            speechRecognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isListening = true
                    lastSpeechActivityMs = System.currentTimeMillis()
                }

                override fun onBeginningOfSpeech() {
                    lastSpeechActivityMs = System.currentTimeMillis()
                }

                override fun onRmsChanged(rmsdB: Float) {
                    if (rmsdB > 2.5f) {
                        lastSpeechActivityMs = System.currentTimeMillis()
                    }
                }

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    isListening = false
                }

                override fun onError(error: Int) {
                    isListening = false
                    if (error != SpeechRecognizer.ERROR_CLIENT) {
                        voiceErrorMessage = Translations.t("voice_error_generic", lang)
                    }
                }

                override fun onResults(results: Bundle?) {
                    isListening = false
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val transcript = matches?.firstOrNull()?.trim().orEmpty()
                    if (transcript.isNotEmpty()) {
                        // Keep transcript strictly in memory for review — never auto-saved or written to storage
                        heardTranscript = transcript
                        val parsed = VoiceParser.parseVoiceToLog(transcript)
                        if (parsed.symptoms.isNotEmpty()) {
                            selectedSymptoms = selectedSymptoms + parsed.symptoms
                        }
                        parsed.mood?.let { selectedMood = it }
                        parsed.flow?.let { selectedFlow = it }
                        detectedSummary = if (parsed.hasMatches) {
                            VoiceParser.formatDetectedSummary(parsed, lang)
                        } else {
                            ""
                        }
                    } else {
                        voiceErrorMessage = Translations.t("voice_error_generic", lang)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                    if (!partial.isNullOrEmpty()) {
                        lastSpeechActivityMs = System.currentTimeMillis()
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            try {
                isListening = true
                speechRecognizer.startListening(intent)
            } catch (_: Exception) {
                isListening = false
                voiceErrorMessage = Translations.t("voice_error_generic", lang)
            }
        }
    }

    val stopVoiceListening: () -> Unit = {
        try {
            speechRecognizer?.stopListening()
        } catch (_: Exception) {
        }
        isListening = false
    }

    // 5-second silence auto-stop watchdog
    LaunchedEffect(isListening) {
        if (isListening) {
            while (isListening) {
                delay(500L)
                if (System.currentTimeMillis() - lastSpeechActivityMs >= 5000L) {
                    stopVoiceListening()
                    break
                }
            }
        }
    }

    DisposableEffect(speechRecognizer) {
        onDispose {
            try {
                speechRecognizer?.destroy()
            } catch (_: Exception) {
            }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        storageHelper.micPermissionAsked = true
        if (granted) {
            startVoiceListening()
        } else if (!hasShownSettingsRedirectThisSession) {
            hasShownSettingsRedirectThisSession = true
            showMicSettingsDialog = true
        }
    }

    val handleMicTap: () -> Unit = {
        if (isListening) {
            stopVoiceListening()
        } else if (isSpeechAvailable) {
            val hasMicPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED

            if (hasMicPermission) {
                startVoiceListening()
            } else {
                val activity = context as? Activity
                val isPermanentlyDenied = storageHelper.micPermissionAsked &&
                    activity != null &&
                    !ActivityCompat.shouldShowRequestPermissionRationale(
                        activity,
                        Manifest.permission.RECORD_AUDIO
                    )

                if (isPermanentlyDenied) {
                    if (!hasShownSettingsRedirectThisSession) {
                        hasShownSettingsRedirectThisSession = true
                        showMicSettingsDialog = true
                    }
                } else {
                    // Always explain in-context before triggering OS permission dialog
                    showMicRationaleDialog = true
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .verticalScroll(scrollState)
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (isDayBefore) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFFFF3E0))
                    .border(1.dp, Color(0xFFFFB74D), RoundedCornerShape(12.dp))
                    .padding(12.dp)
                    .testTag("day_before_banner_log")
            ) {
                Text(
                    text = Translations.t("period_expected_tomorrow_log", lang),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFFE65100),
                    lineHeight = 18.sp
                )
            }
        }

        // Header + Voice-to-Log Microphone Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = Translations.t("log_today", lang),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Text(
                    text = formattedDate,
                    fontSize = 14.sp,
                    color = colors.pinkAccent,
                    fontWeight = FontWeight.SemiBold
                )
            }

            val micDesc = if (isListening) {
                Translations.t("voice_log_stop_desc", lang)
            } else {
                Translations.t("voice_log_mic_desc", lang)
            }

            Surface(
                shape = CircleShape,
                color = when {
                    !isSpeechAvailable -> colors.border.copy(alpha = 0.4f)
                    isListening -> colors.pinkAccent
                    else -> colors.pinkAccent.copy(alpha = 0.12f)
                },
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isSpeechAvailable) colors.pinkAccent.copy(alpha = 0.45f) else colors.border
                ),
                modifier = Modifier.testTag("voice_log_mic_container")
            ) {
                IconButton(
                    onClick = handleMicTap,
                    enabled = isSpeechAvailable,
                    modifier = Modifier
                        .semantics { contentDescription = micDesc }
                        .testTag("voice_log_mic_button")
                ) {
                    Icon(
                        imageVector = if (isListening) Icons.Default.Stop else Icons.Default.Mic,
                        contentDescription = micDesc,
                        tint = when {
                            !isSpeechAvailable -> colors.textSecondary
                            isListening -> Color.White
                            else -> colors.pinkAccent
                        }
                    )
                }
            }
        }

        // Unavailable speech service tooltip
        if (!isSpeechAvailable) {
            Text(
                text = Translations.t("voice_unavailable_tooltip", lang),
                fontSize = 12.sp,
                color = colors.textSecondary,
                modifier = Modifier.testTag("voice_unavailable_tooltip")
            )
        }

        // Animated Listening Banner
        AnimatedVisibility(visible = isListening) {
            val infiniteTransition = rememberInfiniteTransition(label = "voice_pulse")
            val pulseScale by infiniteTransition.animateFloat(
                initialValue = 1f,
                targetValue = 1.35f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 700),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "pulse_scale"
            )
            val pulseAlpha by infiniteTransition.animateFloat(
                initialValue = 0.45f,
                targetValue = 0.12f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 700),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "pulse_alpha"
            )

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("voice_listening_banner"),
                colors = CardDefaults.cardColors(containerColor = colors.cardBackground),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.5.dp, colors.pinkAccent)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .scale(pulseScale)
                                .clip(CircleShape)
                                .background(colors.pinkAccent.copy(alpha = pulseAlpha))
                        )
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(colors.pinkAccent)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = Translations.t("voice_listening", lang),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.pinkAccent
                        )
                        Text(
                            text = Translations.t("voice_listening_hint", lang),
                            fontSize = 12.sp,
                            color = colors.textSecondary,
                            lineHeight = 16.sp
                        )
                    }

                    IconButton(
                        onClick = stopVoiceListening,
                        modifier = Modifier.testTag("voice_stop_listening_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Stop,
                            contentDescription = Translations.t("voice_log_stop_desc", lang),
                            tint = colors.pinkAccent
                        )
                    }
                }
            }
        }

        // Transient in-memory Heard & Detected review banner (never auto-saves or persists transcript)
        if (heardTranscript != null) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("voice_heard_banner"),
                colors = CardDefaults.cardColors(containerColor = colors.pinkAccent.copy(alpha = 0.08f)),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, colors.pinkAccent.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = Translations.t("voice_heard_prefix", lang, heardTranscript ?: ""),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.textPrimary,
                            lineHeight = 18.sp
                        )
                        val detectedText = detectedSummary
                        if (!detectedText.isNullOrEmpty()) {
                            Text(
                                text = Translations.t("voice_detected_prefix", lang, detectedText),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.pinkAccent,
                                lineHeight = 18.sp,
                                modifier = Modifier.testTag("voice_detected_banner")
                            )
                        } else if (detectedText != null) {
                            Text(
                                text = Translations.t("voice_nothing_detected", lang),
                                fontSize = 12.sp,
                                color = colors.textSecondary,
                                lineHeight = 17.sp,
                                modifier = Modifier.testTag("voice_nothing_detected_banner")
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            heardTranscript = null
                            detectedSummary = null
                        },
                        modifier = Modifier.testTag("voice_dismiss_banner_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = Translations.t("share_cancel_btn", lang),
                            tint = colors.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        if (voiceErrorMessage != null) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("voice_error_banner"),
                colors = CardDefaults.cardColors(containerColor = colors.cardBackground),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, colors.border)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = voiceErrorMessage ?: "",
                        fontSize = 13.sp,
                        color = colors.textSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { voiceErrorMessage = null }) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = Translations.t("share_cancel_btn", lang),
                            tint = colors.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Section 1: How are you feeling?
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("mood_section_card"),
            colors = CardDefaults.cardColors(containerColor = colors.cardBackground),
            shape = RoundedCornerShape(16.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Text(
                    text = Translations.t("how_feeling", lang),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val moods = listOf(
                        "😔" to "Sad",
                        "😐" to "Neutral",
                        "🙂" to "Happy",
                        "😄" to "Joyful"
                    )

                    moods.forEach { (emoji, label) ->
                        val isSelected = selectedMood == emoji
                        Box(
                            modifier = Modifier
                                .size(60.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (isSelected) colors.pinkAccent.copy(alpha = 0.1f) else androidx.compose.ui.graphics.Color.Transparent)
                                .clickable { selectedMood = emoji }
                                .padding(4.dp)
                                .testTag("mood_btn_$emoji"),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = androidx.compose.ui.graphics.Color.Transparent,
                                border = if (isSelected) BorderStroke(2.dp, colors.pinkAccent) else null,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    Text(
                                        text = emoji,
                                        fontSize = 28.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section 2: Flow intensity today
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("flow_section_card"),
            colors = CardDefaults.cardColors(containerColor = colors.cardBackground),
            shape = RoundedCornerShape(16.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Text(
                    text = Translations.t("flow_today", lang),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                val flows = listOf("None", "Spotting", "Light", "Medium", "Heavy")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    flows.forEach { flow ->
                        val isSelected = selectedFlow == flow
                        val translatedLabel = when (flow.lowercase().trim()) {
                            "spotting" -> Translations.t("flow_spotting", lang)
                            "light" -> Translations.t("flow_light", lang)
                            "medium" -> Translations.t("flow_medium", lang)
                            "heavy" -> Translations.t("flow_heavy", lang)
                            else -> Translations.t("flow_none", lang)
                        }

                        Button(
                            onClick = { selectedFlow = flow },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isSelected) colors.pinkAccent else colors.background,
                                contentColor = if (isSelected) colors.cardBackground else colors.textPrimary
                            ),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .testTag("flow_btn_$flow")
                        ) {
                            Text(
                                text = translatedLabel,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Section 3: Symptoms
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("symptoms_section_card"),
            colors = CardDefaults.cardColors(containerColor = colors.cardBackground),
            shape = RoundedCornerShape(16.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Text(
                    text = Translations.t("symptoms", lang),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                val symptoms = listOf(
                    "Cramps", "Headache", "Bloating", "Fatigue", "Acne",
                    "Back pain", "Nausea", "Breast tenderness", "Mood swings", "Insomnia",
                    "Heavy bleeding", "Severe cramps", "Severe pain"
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    symptoms.forEach { symptom ->
                        val isSelected = selectedSymptoms.contains(symptom)
                        val translatedSymptom = when (symptom.lowercase().trim()) {
                            "cramps" -> Translations.t("sym_cramps", lang)
                            "headache" -> Translations.t("sym_headache", lang)
                            "bloating" -> Translations.t("sym_bloating", lang)
                            "acne" -> Translations.t("sym_acne", lang)
                            "fatigue" -> Translations.t("sym_fatigue", lang)
                            "mood swings" -> Translations.t("sym_mood_swings", lang)
                            "back pain" -> Translations.t("sym_backache", lang)
                            "breast tenderness" -> Translations.t("sym_breast_tenderness", lang)
                            "insomnia" -> if (lang == "हिंदी") "अनिद्रा" else if (lang == "తెలుగు") "నిద్రలేమి" else "Insomnia"
                            "nausea" -> Translations.t("sym_nausea", lang)
                            "heavy bleeding" -> Translations.t("sym_heavy_bleeding", lang)
                            "severe cramps" -> Translations.t("sym_severe_cramps", lang)
                            "severe pain" -> Translations.t("sym_severe_pain", lang)
                            else -> symptom
                        }

                        Surface(
                            onClick = {
                                selectedSymptoms = if (isSelected) {
                                    selectedSymptoms - symptom
                                } else {
                                    selectedSymptoms + symptom
                                }
                            },
                            shape = RoundedCornerShape(20.dp),
                            color = if (isSelected) colors.pinkAccent.copy(alpha = 0.08f) else colors.background,
                            border = if (isSelected) BorderStroke(1.5.dp, colors.pinkAccent) else null,
                            modifier = Modifier
                                .height(36.dp)
                                .testTag("symptom_chip_$symptom")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = translatedSymptom,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (isSelected) colors.pinkAccent else colors.textPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Section 4: Notes
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("notes_section_card"),
            colors = CardDefaults.cardColors(containerColor = colors.cardBackground),
            shape = RoundedCornerShape(16.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Text(
                    text = Translations.t("notes", lang),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                val notesPlaceholder = if (lang == "हिंदी") "आप आज कैसा महसूस कर रहे हैं? कुछ लिखने के लिए..." else if (lang == "తెలుగు") "ఈ రోజు మీ అనుభూతి ఎలా ఉంది? ఏదైనా రాయండి..." else "How are you feeling today? Anything to note..."

                OutlinedTextField(
                    value = notesText,
                    onValueChange = { notesText = it },
                    placeholder = {
                        Text(
                            text = notesPlaceholder,
                            fontSize = 13.sp,
                            color = colors.textSecondary.copy(alpha = 0.7f)
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp)
                        .testTag("notes_text_field"),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.pinkAccent,
                        unfocusedBorderColor = colors.border,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary
                    ),
                    textStyle = TextStyle(fontSize = 13.sp)
                )
            }
        }

        // Save Button
        Button(
            onClick = {
                val logData = LogData(
                    mood = selectedMood,
                    flow = selectedFlow,
                    symptoms = selectedSymptoms.toList(),
                    notes = notesText
                )
                val previousStart = storageHelper.lastPeriodStart
                storageHelper.saveLog(todayStr, logData)
                if (storageHelper.lastPeriodStart != previousStart) {
                    com.example.utils.NotificationHelper.scheduleAllNotifications(context, storageHelper)
                }
                // Security: discard transient transcript from memory once structured log is saved
                heardTranscript = null
                detectedSummary = null
                voiceErrorMessage = null
                Toast.makeText(context, if (lang == "हिंदी") "रिकॉर्ड सहेजा गया!" else if (lang == "తెలుగు") "లాగ్ సేవ్ చేయబడింది!" else "Log saved!", Toast.LENGTH_SHORT).show()
            },
            colors = ButtonDefaults.buttonColors(containerColor = colors.pinkAccent),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("save_log_button")
        ) {
            Text(
                text = Translations.t("save_log", lang),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = colors.cardBackground
            )
        }
        
        Spacer(modifier = Modifier.height(24.dp))
    }

    // In-context microphone explanation dialog before OS prompt
    if (showMicRationaleDialog) {
        AlertDialog(
            onDismissRequest = { showMicRationaleDialog = false },
            containerColor = colors.cardBackground,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            modifier = Modifier.testTag("voice_mic_rationale_dialog"),
            title = {
                Text(
                    text = Translations.t("voice_perm_rationale_title", lang),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
            },
            text = {
                Text(
                    text = Translations.t("voice_perm_rationale_body", lang),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = colors.textSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showMicRationaleDialog = false
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.pinkAccent),
                    modifier = Modifier.testTag("voice_mic_rationale_continue_btn")
                ) {
                    Text(
                        text = Translations.t("voice_perm_continue", lang),
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showMicRationaleDialog = false },
                    modifier = Modifier.testTag("voice_mic_rationale_cancel_btn")
                ) {
                    Text(
                        text = Translations.t("voice_perm_not_now", lang),
                        color = colors.textSecondary
                    )
                }
            }
        )
    }

    // Settings-redirect AlertDialog (shown at most once per session when mic permission is denied)
    if (showMicSettingsDialog) {
        AlertDialog(
            onDismissRequest = { showMicSettingsDialog = false },
            containerColor = colors.cardBackground,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            modifier = Modifier.testTag("voice_mic_settings_dialog"),
            title = {
                Text(
                    text = Translations.t("voice_perm_denied_title", lang),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
            },
            text = {
                Text(
                    text = Translations.t("voice_perm_denied_body", lang),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = colors.textSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showMicSettingsDialog = false
                        val settingsIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        try {
                            context.startActivity(settingsIntent)
                        } catch (_: Exception) {
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.pinkAccent),
                    modifier = Modifier.testTag("voice_mic_open_settings_btn")
                ) {
                    Text(
                        text = Translations.t("voice_perm_open_settings", lang),
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showMicSettingsDialog = false },
                    modifier = Modifier.testTag("voice_mic_settings_dismiss_btn")
                ) {
                    Text(
                        text = Translations.t("voice_perm_not_now", lang),
                        color = colors.textSecondary
                    )
                }
            }
        )
    }
}
