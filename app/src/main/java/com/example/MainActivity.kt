package com.example

import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.components.PrivacyOverlay
import com.example.constants.Translations
import com.example.screens.CalendarScreen
import com.example.utils.AppLock
import com.example.screens.HomeScreen
import com.example.screens.InsightsScreen
import com.example.screens.LogScreen
import com.example.screens.OnboardingScreen
import com.example.screens.SettingsScreen
import com.example.ui.theme.LocalVelvetColors
import com.example.ui.theme.MyApplicationTheme
import com.example.utils.StorageHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Provide a globally accessible composition local for translations
val LocalAppLanguage = staticCompositionLocalOf { "English" }

class MainActivity : androidx.fragment.app.FragmentActivity() {
    private lateinit var storageHelper: StorageHelper
    private var isUnlockedState by mutableStateOf(false)
    private var showPrivacyOverlay by mutableStateOf(false)
    private var inactivityJob: Job? = null
    
    var onPermissionResultListener: ((Int, Array<out String>, IntArray) -> Unit)? = null

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        onPermissionResultListener?.invoke(requestCode, permissions, grantResults)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        storageHelper = StorageHelper(this)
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
        
        // FLAG_SECURE for Android screenshot prevention
        // This only works in production APK build, not Expo Go
        // Will be enabled via MainActivity.java modification in Phase 46 EAS build
        // window.setFlags(
        //     WindowManager.LayoutParams.FLAG_SECURE,
        //     WindowManager.LayoutParams.FLAG_SECURE
        // )
        
        if (storageHelper.isOnboarded) {
            com.example.utils.NotificationHelper.scheduleAllNotifications(this, storageHelper)
        }
        
        isUnlockedState = storageHelper.userPin == null

        // App lifecycle observer:
        // 'background' or 'inactive' -> show PrivacyOverlay (showPrivacyOverlay = true)
        // 'active' -> hide overlay first (showPrivacyOverlay = false), then check shouldLock()
        lifecycle.addObserver(LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    // Instantly show PrivacyOverlay when app goes to background or inactive
                    showPrivacyOverlay = true
                    if (storageHelper.userPin != null) {
                        AppLock.saveBackgroundTime(storageHelper)
                    }
                }
                Lifecycle.Event.ON_RESUME, Lifecycle.Event.ON_START -> {
                    // Hide overlay first
                    showPrivacyOverlay = false
                    // Then check shouldLock()
                    if (storageHelper.userPin != null && isUnlockedState) {
                        val bgTime = storageHelper.backgroundedAt
                        if (AppLock.shouldLock(bgTime)) {
                            // Lock automatically after 2 minutes in background
                            isUnlockedState = false
                        }
                    }
                    resetInactivityTimer()
                }
                else -> {}
            }
        })
        
        setContent {
            var isDarkTheme by remember { mutableStateOf(storageHelper.isDarkMode) }
            var appLanguage by remember { mutableStateOf(storageHelper.appLanguage) }
            val view = LocalView.current

            SideEffect {
                val windowBg = if (isDarkTheme) 0xFF0D0D0D.toInt() else 0xFFFFF0F5.toInt()
                window.setBackgroundDrawable(ColorDrawable(windowBg))
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !isDarkTheme
                controller.isAppearanceLightNavigationBars = !isDarkTheme
            }

            MyApplicationTheme(darkTheme = isDarkTheme) {
                val rootColors = LocalVelvetColors.current
                CompositionLocalProvider(LocalAppLanguage provides appLanguage) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(rootColors.background)
                    ) {
                        if (!isUnlockedState) {
                            com.example.screens.PinScreen(
                                storageHelper = storageHelper,
                                initialMode = com.example.screens.PinMode.Verify,
                                onUnlocked = { 
                                    AppLock.clearBackgroundTime(storageHelper)
                                    isUnlockedState = true 
                                    resetInactivityTimer()
                                },
                                onEmergencyWipe = {
                                    com.example.utils.WipeData.wipeAllData(this@MainActivity, storageHelper)
                                    isUnlockedState = storageHelper.userPin == null
                                }
                            )
                        } else {
                            MainAppLayout(
                                storageHelper = storageHelper,
                                onLanguageChanged = { newLang -> appLanguage = newLang },
                                onThemeChanged = { isDark -> isDarkTheme = isDark }
                            )
                        }

                        if (showPrivacyOverlay) {
                            PrivacyOverlay(isDisguised = storageHelper.disguiseMode)
                        }
                    }
                }
            }
        }
    }

    override fun dispatchTouchEvent(ev: android.view.MotionEvent?): Boolean {
        resetInactivityTimer()
        return super.dispatchTouchEvent(ev)
    }

    private fun resetInactivityTimer() {
        inactivityJob?.cancel()
        if (storageHelper.userPin == null || !isUnlockedState) return
        
        inactivityJob = CoroutineScope(Dispatchers.Main).launch {
            delay(10 * 60 * 1000L) // Auto-lock after 10 minutes of complete touch inactivity
            isUnlockedState = false
        }
    }
}


@Composable
fun MainAppLayout(
    storageHelper: StorageHelper,
    onLanguageChanged: (String) -> Unit,
    onThemeChanged: (Boolean) -> Unit
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    
    val currentLanguage = LocalAppLanguage.current
    val colors = LocalVelvetColors.current
    
    val showBottomBar = currentRoute != "onboarding" && currentRoute != "permissions" && currentRoute != null
    val startDestination = remember(storageHelper.isOnboarded, storageHelper.permissionsAsked) {
        if (!storageHelper.isOnboarded) {
            "onboarding"
        } else if (!storageHelper.permissionsAsked) {
            "permissions"
        } else {
            "home"
        }
    }

    val translateLabel = { route: String ->
        Translations.t("tab_$route", currentLanguage)
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = colors.background,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = colors.tabBackground,
                    tonalElevation = 8.dp,
                    modifier = Modifier
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .testTag("bottom_navigation_bar")
                ) {
                    val tabs = listOf(
                        TabItem("home", translateLabel("home"), Icons.Filled.Home, Icons.Outlined.Home),
                        TabItem("calendar", translateLabel("calendar"), Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth),
                        TabItem("log", translateLabel("log"), Icons.Filled.Edit, Icons.Outlined.Edit),
                        TabItem("insights", translateLabel("insights"), Icons.Filled.BarChart, Icons.Outlined.BarChart),
                        TabItem("settings", translateLabel("settings"), Icons.Filled.Settings, Icons.Outlined.Settings)
                    )
                    
                    tabs.forEach { tab ->
                        val isSelected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = isSelected,
                            onClick = {
                                if (currentRoute != tab.route) {
                                    navController.navigate(tab.route) {
                                        popUpTo("home") { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (isSelected) tab.activeIcon else tab.inactiveIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = {
                                Text(
                                    text = tab.label,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = colors.pinkAccent,
                                selectedTextColor = colors.pinkAccent,
                                indicatorColor = colors.pinkAccent.copy(alpha = 0.1f),
                                unselectedIconColor = colors.textSecondary,
                                unselectedTextColor = colors.textSecondary
                            ),
                            modifier = Modifier.testTag("nav_tab_${tab.route}")
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background)
                .padding(innerPadding)
        ) {
            NavHost(
                navController = navController,
                startDestination = startDestination,
                enterTransition = { fadeIn(animationSpec = tween(150)) },
                exitTransition = { fadeOut(animationSpec = tween(150)) },
                popEnterTransition = { fadeIn(animationSpec = tween(150)) },
                popExitTransition = { fadeOut(animationSpec = tween(150)) },
                modifier = Modifier.fillMaxSize()
            ) {
            composable("onboarding") {
                OnboardingScreen(
                    storageHelper = storageHelper,
                    onOnboardingFinished = {
                        val nextDest = if (!storageHelper.permissionsAsked) "permissions" else "home"
                        navController.navigate(nextDest) {
                            popUpTo("onboarding") { inclusive = true }
                        }
                    }
                )
            }
            composable("permissions") {
                com.example.screens.PermissionsScreen(
                    storageHelper = storageHelper,
                    onContinueClicked = {
                        navController.navigate("home") {
                            popUpTo("permissions") { inclusive = true }
                        }
                    }
                )
            }
            composable("home") {
                HomeScreen(
                    storageHelper = storageHelper,
                    onNavigateToSettings = {
                        navController.navigate("settings") {
                            popUpTo("home") { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
            composable("calendar") {
                CalendarScreen(storageHelper = storageHelper)
            }
            composable("log") {
                LogScreen(storageHelper = storageHelper)
            }
            composable("insights") {
                InsightsScreen(
                    storageHelper = storageHelper,
                    onNavigateToLog = {
                        navController.navigate("log") {
                            popUpTo("home") { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
            composable("settings") {
                SettingsScreen(
                    storageHelper = storageHelper,
                    onLanguageChanged = onLanguageChanged,
                    onThemeChanged = onThemeChanged,
                    onNavigateToOnboarding = {
                        navController.navigate("onboarding") {
                            popUpTo("home") { inclusive = false }
                        }
                    }
                )
            }
        }
        }
    }
}

data class TabItem(
    val route: String,
    val label: String,
    val activeIcon: androidx.compose.ui.graphics.vector.ImageVector,
    val inactiveIcon: androidx.compose.ui.graphics.vector.ImageVector
)
