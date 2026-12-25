package com.example.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.LocalAppLanguage
import com.example.constants.Translations
import com.example.ui.theme.LocalVelvetColors
import com.example.utils.NotificationHelper
import com.example.utils.StorageHelper

@Composable
fun PermissionsScreen(
    storageHelper: StorageHelper,
    onContinueClicked: () -> Unit
) {
    val colors = LocalVelvetColors.current
    val lang = LocalAppLanguage.current
    val context = LocalContext.current

    // Localized Strings
    val screenTitle = Translations.t("perm_title", lang)
    val notifTitle = Translations.t("perm_notif_title", lang)
    val notifSubtitle = Translations.t("perm_notif_sub", lang)
    val btnAllow = Translations.t("perm_btn_allow", lang)
    val btnSkip = Translations.t("perm_btn_skip", lang)
    val btnAllowedText = Translations.t("perm_btn_allowed", lang)
    val locTitle = Translations.t("perm_loc_title", lang)
    val locSubtitle = Translations.t("perm_loc_sub", lang)
    val btnNotAvailable = Translations.t("perm_btn_not_available", lang)
    val btnContinue = Translations.t("perm_btn_continue", lang)

    // Permission state handling
    var hasNotificationPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }

    var isRequestingPermission by remember { mutableStateOf(false) }

    val mainActivity = context as? com.example.MainActivity
    DisposableEffect(mainActivity) {
        if (mainActivity != null) {
            mainActivity.onPermissionResultListener = { reqCode, _, grantResults ->
                if (reqCode == 1001) {
                    try {
                        isRequestingPermission = false
                        val isGranted = grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED
                        hasNotificationPermission = isGranted
                        // Ensure state is committed instantly so that if the OS kills the process, the app state is preserved
                        storageHelper.permissionsAsked = true
                        if (isGranted) {
                            // First time permission granted -> create notification channel, schedule alarms & send test notification after 10s
                            NotificationHelper.createNotificationChannel(context)
                            NotificationHelper.scheduleAllNotifications(context, storageHelper)
                            NotificationHelper.scheduleTestNotificationIfNeeded(context, storageHelper)
                            Toast.makeText(context, Translations.t("perm_toast_granted", lang), Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, Translations.t("perm_toast_denied", lang), Toast.LENGTH_LONG).show()
                        }
                        // Auto-navigate to home screen on permission selection
                        onContinueClicked()
                    } catch (e: Exception) {
                        Log.e("PermissionsScreen", "Error in permissionLauncher callback", e)
                        Toast.makeText(context, Translations.t("perm_toast_error", lang, e.localizedMessage ?: ""), Toast.LENGTH_LONG).show()
                        // Even if scheduling fails, ensure we mark asked as true and navigate
                        storageHelper.permissionsAsked = true
                        onContinueClicked()
                    }
                }
            }
        }
        onDispose {
            if (mainActivity != null) {
                mainActivity.onPermissionResultListener = null
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = colors.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Section (Header)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = Translations.t("app_name", lang),
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.pinkAccent,
                    letterSpacing = 1.sp
                )
                
                Spacer(modifier = Modifier.height(16.dp))
                
                Text(
                    text = screenTitle,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center,
                    lineHeight = 28.sp
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Middle Section (Cards)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Row 1 — Notifications
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("permission_row_notifications"),
                    colors = CardDefaults.cardColors(containerColor = colors.cardBackground),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, colors.border),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.pinkAccent.copy(alpha = 0.1f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Notifications,
                                    contentDescription = Translations.t("perm_notif_icon_desc", lang),
                                    tint = colors.pinkAccent,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = notifTitle,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = notifSubtitle,
                                    fontSize = 13.sp,
                                    color = colors.textSecondary,
                                    lineHeight = 18.sp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (hasNotificationPermission) {
                                Text(
                                    text = btnAllowedText,
                                    color = Color(0xFF4CAF50),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    modifier = Modifier
                                        .padding(vertical = 8.dp, horizontal = 12.dp)
                                        .testTag("btn_allowed_indicator")
                                )
                            } else {
                                OutlinedButton(
                                    onClick = {
                                        // Mark permissions asked as true synchronously and show Toast
                                        storageHelper.permissionsAsked = true
                                        Toast.makeText(context, Translations.t("perm_toast_skipped", lang), Toast.LENGTH_SHORT).show()
                                        onContinueClicked()
                                    },
                                    border = BorderStroke(1.dp, colors.border),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.textSecondary),
                                    shape = RoundedCornerShape(8.dp),
                                    enabled = !isRequestingPermission,
                                    modifier = Modifier
                                        .padding(end = 8.dp)
                                        .testTag("btn_skip_notification")
                                ) {
                                    Text(btnSkip, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                                }

                                if (isRequestingPermission) {
                                    Button(
                                        onClick = {},
                                        enabled = false,
                                        colors = ButtonDefaults.buttonColors(
                                            disabledContainerColor = colors.border.copy(alpha = 0.5f),
                                            disabledContentColor = colors.textSecondary
                                        ),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.testTag("btn_requesting_notification")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                color = colors.textSecondary,
                                                strokeWidth = 2.dp
                                            )
                                            Text(
                                                text = Translations.t("perm_btn_requesting", lang),
                                                color = colors.textSecondary,
                                                fontWeight = FontWeight.Medium,
                                                fontSize = 13.sp
                                            )
                                        }
                                    }
                                } else {
                                    Button(
                                        onClick = {
                                            isRequestingPermission = true
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                val act = context as? android.app.Activity
                                                if (act != null) {
                                                    androidx.core.app.ActivityCompat.requestPermissions(
                                                        act,
                                                        arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                                                        1001
                                                     )
                                                } else {
                                                    isRequestingPermission = false
                                                }
                                            } else {
                                                isRequestingPermission = false
                                                hasNotificationPermission = true
                                                storageHelper.permissionsAsked = true
                                                NotificationHelper.createNotificationChannel(context)
                                                NotificationHelper.scheduleAllNotifications(context, storageHelper)
                                                NotificationHelper.scheduleTestNotificationIfNeeded(context, storageHelper)
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50)),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.testTag("btn_allow_notification")
                                    ) {
                                        Text(btnAllow, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                // Row 2 — Location (Disabled Placeholder)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("permission_row_location"),
                    colors = CardDefaults.cardColors(containerColor = colors.cardBackground.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, colors.border.copy(alpha = 0.5f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.textSecondary.copy(alpha = 0.08f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LocationOn,
                                    contentDescription = Translations.t("perm_loc_icon_desc", lang),
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = locTitle,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary.copy(alpha = 0.6f)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = locSubtitle,
                                    fontSize = 13.sp,
                                    color = colors.textSecondary.copy(alpha = 0.6f),
                                    lineHeight = 18.sp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Button(
                                onClick = { },
                                enabled = false,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.border,
                                    disabledContainerColor = colors.border.copy(alpha = 0.5f),
                                    disabledContentColor = colors.textSecondary.copy(alpha = 0.5f)
                                ),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.testTag("btn_disabled_location")
                            ) {
                                Text(
                                    text = btnNotAvailable,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(40.dp))

            // Bottom Section (Continue Button)
            Button(
                onClick = {
                    storageHelper.permissionsAsked = true
                    onContinueClicked()
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.pinkAccent),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("btn_continue_to_app")
            ) {
                Text(
                    text = btnContinue,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
    }
}
