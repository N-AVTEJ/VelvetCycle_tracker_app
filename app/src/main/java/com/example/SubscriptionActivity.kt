package com.example

import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.example.constants.Translations
import com.example.ui.theme.LocalVelvetColors
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.VelvetColors
import com.example.utils.PaymentManager
import com.example.utils.StorageHelper
import com.razorpay.PaymentData
import com.razorpay.PaymentResultWithDataListener

class SubscriptionActivity : ComponentActivity(), PaymentResultWithDataListener {

    companion object {
        private const val TAG = "SubscriptionActivity"
    }

    private lateinit var storageHelper: StorageHelper
    private lateinit var paymentManager: PaymentManager

    private var paymentStatusMessage by mutableStateOf<String?>(null)
    private var isSuccessDialogVisible by mutableStateOf(false)
    private var isErrorDialogVisible by mutableStateOf(false)
    private var lastPaymentId by mutableStateOf("")

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        storageHelper = StorageHelper(this)
        paymentManager = PaymentManager(this)
        val initialBg = if (storageHelper.isDarkMode) 0xFF0D0D0D.toInt() else 0xFFFFF0F5.toInt()
        window.setBackgroundDrawable(ColorDrawable(initialBg))
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ) { storageHelper.isDarkMode },
            navigationBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ) { storageHelper.isDarkMode }
        )

        setContent {
            val lang = remember { storageHelper.appLanguage }
            val isDark = remember { storageHelper.isDarkMode }
            val view = LocalView.current
            SideEffect {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !isDark
                controller.isAppearanceLightNavigationBars = !isDark
            }
            CompositionLocalProvider(LocalAppLanguage provides lang) {
                MyApplicationTheme(darkTheme = isDark) {
                    val colors = LocalVelvetColors.current
                    Scaffold(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("subscription_screen"),
                        containerColor = colors.background,
                        topBar = {
                            TopAppBar(
                                title = {
                                    Text(
                                        text = Translations.t("sub_title", lang),
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.textPrimary
                                    )
                                },
                                navigationIcon = {
                                    IconButton(
                                        onClick = { finish() },
                                        modifier = Modifier.testTag("btn_back")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = Translations.t("sub_back_desc", lang),
                                            tint = colors.textPrimary
                                        )
                                    }
                                },
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = colors.cardBackground
                                )
                            )
                        }
                    ) { innerPadding ->
                        SubscriptionContent(
                            modifier = Modifier.padding(innerPadding),
                            storageHelper = storageHelper,
                            onSubscribeClicked = { planType, customKey, customPlanId ->
                                launchCheckout(planType, customKey, customPlanId)
                            }
                        )

                        // Success Dialog
                        if (isSuccessDialogVisible) {
                            AlertDialog(
                                onDismissRequest = { isSuccessDialogVisible = false },
                                containerColor = colors.cardBackground,
                                titleContentColor = colors.textPrimary,
                                textContentColor = colors.textSecondary,
                                icon = {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = if (colors.isDark) colors.successBannerIcon else Color(0xFF4CAF50),
                                        modifier = Modifier.size(48.dp)
                                    )
                                },
                                title = {
                                    Text(
                                        text = Translations.t("sub_active_title", lang),
                                        fontWeight = FontWeight.Bold,
                                        color = colors.textPrimary,
                                        textAlign = TextAlign.Center
                                    )
                                },
                                text = {
                                    Text(
                                        text = Translations.t(
                                            "sub_active_body",
                                            lang,
                                            lastPaymentId,
                                            storageHelper.subscriptionPlan.replaceFirstChar { it.uppercase() }
                                        ),
                                        color = colors.textSecondary,
                                        textAlign = TextAlign.Center
                                    )
                                },
                                confirmButton = {
                                    Button(
                                        onClick = {
                                            isSuccessDialogVisible = false
                                            finish()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = colors.pinkAccent),
                                        modifier = Modifier.testTag("btn_close_success_dialog")
                                    ) {
                                        Text(Translations.t("sub_done", lang), color = Color.White)
                                    }
                                }
                            )
                        }

                        // Failure Dialog
                        if (isErrorDialogVisible) {
                            AlertDialog(
                                onDismissRequest = { isErrorDialogVisible = false },
                                containerColor = colors.cardBackground,
                                titleContentColor = colors.textPrimary,
                                textContentColor = colors.textSecondary,
                                icon = {
                                    Icon(
                                        imageVector = Icons.Default.Star,
                                        contentDescription = null,
                                        tint = Color(0xFFE53935),
                                        modifier = Modifier.size(48.dp)
                                    )
                                },
                                title = {
                                    Text(
                                        text = Translations.t("sub_error_title", lang),
                                        fontWeight = FontWeight.Bold,
                                        color = colors.textPrimary,
                                        textAlign = TextAlign.Center
                                    )
                                },
                                text = {
                                    Text(
                                        text = paymentStatusMessage ?: Translations.t("sub_error_default", lang),
                                        color = colors.textSecondary,
                                        textAlign = TextAlign.Center
                                    )
                                },
                                confirmButton = {
                                    Button(
                                        onClick = { isErrorDialogVisible = false },
                                        colors = ButtonDefaults.buttonColors(containerColor = colors.pinkAccent),
                                        modifier = Modifier.testTag("btn_close_error_dialog")
                                    ) {
                                        Text(Translations.t("sub_try_again", lang), color = Color.White)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    private fun launchCheckout(planType: String, customKey: String?, customPlanId: String?) {
        val amount = if (planType == "yearly") PaymentManager.AMOUNT_YEARLY_PAISE else PaymentManager.AMOUNT_MONTHLY_PAISE
        val effectivePlanId = customPlanId ?: if (planType == "yearly") storageHelper.yearlyPlanId else storageHelper.monthlyPlanId
        val effectiveKey = customKey?.ifBlank { null } ?: storageHelper.razorpayKeyId.ifBlank { null }

        Log.d(TAG, "Initiating payment for $planType plan ($amount paise)...")
        paymentManager.openCheckout(
            activity = this,
            planType = planType,
            amountInPaise = amount,
            planId = effectivePlanId.ifBlank { null },
            customKeyId = effectiveKey
        )
    }

    override fun onPaymentSuccess(razorpayPaymentId: String?, paymentData: PaymentData?) {
        val pId = razorpayPaymentId ?: paymentData?.paymentId ?: "N/A"
        Log.d(TAG, "Payment Successful: $pId")

        storageHelper.isPremiumUser = true
        lastPaymentId = pId
        isSuccessDialogVisible = true
        Toast.makeText(
            this,
            Translations.t("sub_toast_unlocked", storageHelper.appLanguage),
            Toast.LENGTH_LONG
        ).show()
    }

    override fun onPaymentError(code: Int, response: String?, paymentData: PaymentData?) {
        Log.e(TAG, "Payment Error ($code): $response")
        paymentStatusMessage = response ?: Translations.t("sub_error_default", storageHelper.appLanguage)
        isErrorDialogVisible = true
    }
}

@Composable
private fun SubscriptionContent(
    modifier: Modifier = Modifier,
    storageHelper: StorageHelper,
    onSubscribeClicked: (planType: String, customKey: String?, customPlanId: String?) -> Unit
) {
    val colors = LocalVelvetColors.current
    val lang = LocalAppLanguage.current
    var selectedPlan by remember { mutableStateOf("yearly") } // "monthly" or "yearly"
    
    var showConfigSection by remember { mutableStateOf(false) }
    var razorpayKeyInput by remember { mutableStateOf(storageHelper.razorpayKeyId) }
    var monthlyPlanIdInput by remember { mutableStateOf(storageHelper.monthlyPlanId) }
    var yearlyPlanIdInput by remember { mutableStateOf(storageHelper.yearlyPlanId) }

    val isPremium = storageHelper.isPremiumUser

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Status Hero Banner
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = if (isPremium) colors.successBannerBg else colors.cardBackground
            ),
            shape = RoundedCornerShape(16.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(
                            if (isPremium) colors.successBannerIcon.copy(alpha = 0.16f)
                            else colors.pinkAccent.copy(alpha = 0.15f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.WorkspacePremium,
                        contentDescription = null,
                        tint = if (isPremium) colors.successBannerIcon else colors.pinkAccent,
                        modifier = Modifier.size(36.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = if (isPremium) Translations.t("sub_hero_active", lang) else Translations.t("sub_hero_unlock", lang),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isPremium) colors.successBannerText else colors.textPrimary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = if (isPremium)
                        Translations.t(
                            "sub_hero_active_sub",
                            lang,
                            storageHelper.subscriptionPlan.replaceFirstChar { it.uppercase() }
                        )
                    else
                        Translations.t("sub_hero_unlock_sub", lang),
                    fontSize = 13.sp,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Features Section
        Text(
            text = Translations.t("sub_features_header", lang),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = colors.textSecondary,
            letterSpacing = 1.sp,
            modifier = Modifier.padding(start = 4.dp, top = 8.dp)
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = colors.cardBackground),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FeatureRow(
                    icon = Icons.Default.Psychology,
                    title = Translations.t("sub_feat_1_title", lang),
                    subtitle = Translations.t("sub_feat_1_sub", lang)
                )
                HorizontalDivider(color = colors.border, thickness = 0.5.dp)
                FeatureRow(
                    icon = Icons.Default.Star,
                    title = Translations.t("sub_feat_2_title", lang),
                    subtitle = Translations.t("sub_feat_2_sub", lang)
                )
                HorizontalDivider(color = colors.border, thickness = 0.5.dp)
                FeatureRow(
                    icon = Icons.Default.Lock,
                    title = Translations.t("sub_feat_3_title", lang),
                    subtitle = Translations.t("sub_feat_3_sub", lang)
                )
                HorizontalDivider(color = colors.border, thickness = 0.5.dp)
                FeatureRow(
                    icon = Icons.Default.Notifications,
                    title = Translations.t("sub_feat_4_title", lang),
                    subtitle = Translations.t("sub_feat_4_sub", lang)
                )
            }
        }

        // Pricing Tiers
        Text(
            text = Translations.t("sub_select_plan", lang),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = colors.textSecondary,
            letterSpacing = 1.sp,
            modifier = Modifier.padding(start = 4.dp, top = 8.dp)
        )

        // Plan 1: Yearly (Recommended)
        PlanCard(
            title = Translations.t("sub_yearly_title", lang),
            priceText = Translations.t("sub_yearly_price", lang),
            subtext = Translations.t("sub_yearly_sub", lang),
            badgeText = Translations.t("sub_yearly_badge", lang),
            isSelected = selectedPlan == "yearly",
            colors = colors,
            onClick = { selectedPlan = "yearly" },
            testTag = "plan_yearly_card"
        )

        // Plan 2: Monthly
        PlanCard(
            title = Translations.t("sub_monthly_title", lang),
            priceText = Translations.t("sub_monthly_price", lang),
            subtext = Translations.t("sub_monthly_sub", lang),
            badgeText = null,
            isSelected = selectedPlan == "monthly",
            colors = colors,
            onClick = { selectedPlan = "monthly" },
            testTag = "plan_monthly_card"
        )

        // Razorpay API Credentials Config Accordion
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = colors.cardBackground),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showConfigSection = !showConfigSection }
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = null,
                            tint = colors.pinkAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = Translations.t("sub_rzp_config", lang),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary
                        )
                    }
                    Text(
                        text = if (showConfigSection) Translations.t("sub_hide", lang) else Translations.t("sub_edit", lang),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.pinkAccent
                    )
                }

                if (showConfigSection) {
                    val fieldColors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.pinkAccent,
                        unfocusedBorderColor = colors.border,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                        focusedLabelColor = colors.pinkAccent,
                        unfocusedLabelColor = colors.textSecondary,
                        focusedContainerColor = colors.inputBackground,
                        unfocusedContainerColor = colors.inputBackground,
                        cursorColor = colors.pinkAccent
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = razorpayKeyInput,
                        onValueChange = {
                            razorpayKeyInput = it
                            storageHelper.razorpayKeyId = it
                        },
                        label = { Text(Translations.t("sub_lbl_rzp_key", lang)) },
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_razorpay_key"),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = monthlyPlanIdInput,
                        onValueChange = {
                            monthlyPlanIdInput = it
                            storageHelper.monthlyPlanId = it
                        },
                        label = { Text(Translations.t("sub_lbl_monthly_id", lang)) },
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_monthly_plan_id"),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = yearlyPlanIdInput,
                        onValueChange = {
                            yearlyPlanIdInput = it
                            storageHelper.yearlyPlanId = it
                        },
                        label = { Text(Translations.t("sub_lbl_yearly_id", lang)) },
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_yearly_plan_id"),
                        singleLine = true
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // CTA Button
        Button(
            onClick = {
                val effectivePlanId = if (selectedPlan == "yearly") yearlyPlanIdInput else monthlyPlanIdInput
                onSubscribeClicked(selectedPlan, razorpayKeyInput, effectivePlanId)
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("btn_subscribe_now"),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.pinkAccent
            ),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(
                text = if (selectedPlan == "yearly") Translations.t("sub_cta_yearly", lang) else Translations.t("sub_cta_monthly", lang),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }

        Text(
            text = Translations.t("sub_disclaimer", lang),
            fontSize = 11.sp,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun FeatureRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    val colors = LocalVelvetColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(colors.pinkAccent.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.pinkAccent,
                modifier = Modifier.size(20.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = colors.textSecondary
            )
        }
    }
}

@Composable
private fun PlanCard(
    title: String,
    priceText: String,
    subtext: String,
    badgeText: String?,
    isSelected: Boolean,
    colors: VelvetColors,
    onClick: () -> Unit,
    testTag: String
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) colors.pinkAccent else colors.border,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable { onClick() }
            .testTag(testTag),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) colors.pinkAccent.copy(alpha = 0.08f) else colors.cardBackground
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            if (badgeText != null) {
                Surface(
                    color = colors.pinkAccent,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    Text(
                        text = badgeText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = title,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                    Text(
                        text = subtext,
                        fontSize = 12.sp,
                        color = colors.textSecondary
                    )
                }

                RadioButton(
                    selected = isSelected,
                    onClick = onClick,
                    colors = RadioButtonDefaults.colors(
                        selectedColor = colors.pinkAccent
                    )
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = priceText,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                color = colors.pinkAccent
            )
        }
    }
}
