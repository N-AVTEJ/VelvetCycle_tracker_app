package com.example.utils

import android.content.Context
import android.content.SharedPreferences
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class LogData(
    val mood: String,
    val flow: String,
    val symptoms: List<String>,
    val notes: String
)

data class CycleRecord(
    val cycleNo: Int,
    val startDate: LocalDate,
    val duration: Int,
    val notes: String = ""
)

/**
 * Main persistent storage manager for VelvetCycle.
 *
 * Architecture:
 * - Sensitive data (PIN, user profile, cycle history, biometrics, disguise mode, individual logs)
 *   is encrypted using SecureStore (AES-256-GCM hardware-backed keystore).
 * - Non-sensitive data (theme, language, pad inventory, notification permissions)
 *   is stored in regular SharedPreferences (AsyncStorage equivalent).
 * - Transparent migration guarantees existing unencrypted preferences transition automatically.
 */
class StorageHelper(private val context: Context) {
    // Non-sensitive regular preferences (AsyncStorage)
    private val regularPrefs: SharedPreferences = context.getSharedPreferences("VelvetCyclePrefs", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_IS_ONBOARDED = "is_onboarded"
        private const val KEY_USER_NAME = "user_name"
        private const val KEY_LAST_PERIOD_START = "last_period_start"
        private const val KEY_PERIOD_DURATION = "period_duration"
        private const val KEY_CYCLE_LENGTH = "cycle_length"
        private const val KEY_USER_PIN = "user_pin"
        private const val KEY_BIOMETRIC_ENABLED = "biometric_enabled"
        private const val KEY_DISGUISE_MODE = "disguise_mode"
        private const val KEY_DOCTOR_FLAG_DISMISSED_UNTIL = "doctor_flag_dismissed_until"
    }

    init {
        migrateSensitiveDataIfNeeded()
    }

    // --- SECURE STORE CORE API (Corresponds to expo-secure-store) ---

    fun saveSecure(key: String, value: Any?): Boolean {
        return SecureStore.saveSecure(context, key, value)
    }

    fun getSecure(key: String): String? {
        return SecureStore.getSecure(context, key)
    }

    fun deleteSecure(key: String): Boolean {
        return SecureStore.deleteSecure(context, key)
    }

    /**
     * Auto-migrates any legacy sensitive keys found in regularPrefs to SecureStore.
     */
    private fun migrateSensitiveDataIfNeeded() {
        val sensitiveKeys = listOf(
            KEY_USER_NAME,
            KEY_LAST_PERIOD_START,
            KEY_PERIOD_DURATION,
            KEY_CYCLE_LENGTH,
            KEY_USER_PIN,
            KEY_BIOMETRIC_ENABLED,
            KEY_DISGUISE_MODE,
            "lockout_duration",
            "lockout_expiration_time",
            "pin_attempts",
            "razorpay_key_id",
            "monthly_plan_id",
            "yearly_plan_id",
            "is_premium_user",
            "subscription_plan"
        )

        val editor = regularPrefs.edit()
        var changed = false

        for (key in sensitiveKeys) {
            if (regularPrefs.contains(key) && SecureStore.getSecure(context, key) == null) {
                val rawVal = regularPrefs.all[key]
                if (rawVal != null) {
                    val stringVal = if (rawVal is String && rawVal.contains(":")) {
                        CryptoHelper.decrypt(rawVal).ifEmpty { rawVal }
                    } else {
                        rawVal.toString()
                    }
                    SecureStore.saveSecure(context, key, stringVal)
                    editor.remove(key)
                    changed = true
                }
            }
        }

        // Migrate any existing daily logs (log_YYYY-MM-DD)
        for ((key, value) in regularPrefs.all) {
            if (key.startsWith("log_")) {
                if (SecureStore.getSecure(context, key) == null) {
                    val rawStr = value as? String ?: value.toString()
                    val decrypted = if (rawStr.contains(":")) {
                        CryptoHelper.decrypt(rawStr).ifEmpty { rawStr }
                    } else {
                        rawStr
                    }
                    SecureStore.saveSecure(context, key, decrypted)
                }
                editor.remove(key)
                changed = true
            }
        }

        if (changed) {
            editor.commit()
        }
    }

    // --- CONVENTIONAL NON-SENSITIVE PROPERTIES (AsyncStorage) ---

    var isOnboarded: Boolean
        get() = regularPrefs.getBoolean(KEY_IS_ONBOARDED, false)
        set(value) { regularPrefs.edit().putBoolean(KEY_IS_ONBOARDED, value).commit() }

    var isDarkMode: Boolean
        get() = regularPrefs.getBoolean("dark_mode", false)
        set(value) { regularPrefs.edit().putBoolean("dark_mode", value).commit() }

    var appLanguage: String
        get() = regularPrefs.getString("app_language", "English") ?: "English"
        set(value) { regularPrefs.edit().putString("app_language", value).commit() }

    var padStore: String
        get() = regularPrefs.getString("pad_store", "") ?: ""
        set(value) { regularPrefs.edit().putString("pad_store", value).commit() }

    var permissionsAsked: Boolean
        get() = regularPrefs.getBoolean("permissions_asked", false)
        set(value) { regularPrefs.edit().putBoolean("permissions_asked", value).commit() }

    var notificationTestSent: Boolean
        get() = regularPrefs.getBoolean("notification_test_sent", false)
        set(value) { regularPrefs.edit().putBoolean("notification_test_sent", value).commit() }

    var backgroundedAt: Long
        get() = regularPrefs.getLong("backgrounded_at", 0L)
        set(value) { regularPrefs.edit().putLong("backgrounded_at", value).commit() }

    fun clearBackgroundTime() {
        regularPrefs.edit().remove("backgrounded_at").commit()
    }

    // --- NON-SENSITIVE PARTNER SHARE-A-DAY PREFERENCES ---

    var showShareButtonOnHome: Boolean
        get() = regularPrefs.getBoolean("show_share_button_home", true)
        set(value) { regularPrefs.edit().putBoolean("show_share_button_home", value).commit() }

    /**
     * Reads user-authored custom partner share messages per phase from AsyncStorage-equivalent SharedPreferences.
     * Never logs custom text content.
     */
    fun getCustomShareMessages(): Map<String, String> {
        val raw = regularPrefs.getString("custom_share_messages", null) ?: return emptyMap()
        return try {
            val json = org.json.JSONObject(raw)
            val result = mutableMapOf<String, String>()
            val keys = json.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = json.optString(key, "")
                if (value.isNotBlank()) {
                    result[key] = value
                }
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun getCustomShareMessage(phase: String): String? {
        val normalized = ShareMessages.normalizePhase(phase)
        return getCustomShareMessages()[normalized]
    }

    /**
     * Saves or removes a custom partner share message for a given phase under 'custom_share_messages'.
     * Passing blank text removes the override so the default phase template is restored.
     */
    fun saveCustomShareMessage(phase: String, message: String) {
        val normalized = ShareMessages.normalizePhase(phase)
        val current = getCustomShareMessages().toMutableMap()
        val trimmed = message.trim()
        if (trimmed.isEmpty()) {
            current.remove(normalized)
        } else {
            current[normalized] = trimmed
        }
        val json = org.json.JSONObject()
        current.forEach { (k, v) -> json.put(k, v) }
        regularPrefs.edit().putString("custom_share_messages", json.toString()).commit()
    }

    // --- NON-SENSITIVE COMFORT MODE UI PREFERENCE (Resets daily & when period ends) ---

    fun getComfortModeActive(eligible: Boolean, today: LocalDate = LocalDate.now()): Boolean {
        if (!eligible) {
            if (regularPrefs.contains(ComfortModeHelper.PREF_KEY_COMFORT_MODE_ACTIVE)) {
                regularPrefs.edit().remove(ComfortModeHelper.PREF_KEY_COMFORT_MODE_ACTIVE).commit()
            }
            return false
        }
        val raw = regularPrefs.getString(ComfortModeHelper.PREF_KEY_COMFORT_MODE_ACTIVE, null)
        return ComfortModeHelper.resolveActiveState(eligible = true, savedRaw = raw, today = today)
    }

    fun setComfortModeActive(active: Boolean, today: LocalDate = LocalDate.now()) {
        val encoded = ComfortModeHelper.encodePreference(active = active, date = today)
        regularPrefs.edit().putString(ComfortModeHelper.PREF_KEY_COMFORT_MODE_ACTIVE, encoded).commit()
    }

    var micPermissionAsked: Boolean
        get() = regularPrefs.getBoolean("mic_permission_asked", false)
        set(value) { regularPrefs.edit().putBoolean("mic_permission_asked", value).commit() }

    // --- NON-SENSITIVE PROFILE PHOTO / AVATAR PREFERENCES (Local-only, never uploaded) ---

    var profilePhotoPath: String?
        get() = regularPrefs.getString(ProfileAvatarHelper.KEY_PROFILE_PHOTO_PATH, null)
        set(value) {
            val editor = regularPrefs.edit()
            if (value.isNullOrBlank()) {
                editor.remove(ProfileAvatarHelper.KEY_PROFILE_PHOTO_PATH)
            } else {
                editor.putString(ProfileAvatarHelper.KEY_PROFILE_PHOTO_PATH, value)
                editor.remove(ProfileAvatarHelper.KEY_PROFILE_AVATAR_EMOJI)
            }
            editor.putLong(ProfileAvatarHelper.KEY_PROFILE_PHOTO_VERSION, System.currentTimeMillis())
            editor.commit()
        }

    var profileAvatarEmoji: String?
        get() = regularPrefs.getString(ProfileAvatarHelper.KEY_PROFILE_AVATAR_EMOJI, null)
        set(value) {
            val editor = regularPrefs.edit()
            if (value.isNullOrBlank()) {
                editor.remove(ProfileAvatarHelper.KEY_PROFILE_AVATAR_EMOJI)
            } else {
                editor.putString(ProfileAvatarHelper.KEY_PROFILE_AVATAR_EMOJI, value)
                editor.remove(ProfileAvatarHelper.KEY_PROFILE_PHOTO_PATH)
            }
            editor.putLong(ProfileAvatarHelper.KEY_PROFILE_PHOTO_VERSION, System.currentTimeMillis())
            editor.commit()
        }

    val profilePhotoVersion: Long
        get() = regularPrefs.getLong(ProfileAvatarHelper.KEY_PROFILE_PHOTO_VERSION, 0L)

    var cameraPermissionDenied: Boolean
        get() = regularPrefs.getBoolean(ProfileAvatarHelper.KEY_CAMERA_PERMISSION_DENIED, false)
        set(value) { regularPrefs.edit().putBoolean(ProfileAvatarHelper.KEY_CAMERA_PERMISSION_DENIED, value).commit() }

    fun clearProfileAvatarAndPhoto() {
        ProfileAvatarHelper.deleteProfilePhotoFile(context)
        regularPrefs.edit()
            .remove(ProfileAvatarHelper.KEY_PROFILE_PHOTO_PATH)
            .remove(ProfileAvatarHelper.KEY_PROFILE_AVATAR_EMOJI)
            .putLong(ProfileAvatarHelper.KEY_PROFILE_PHOTO_VERSION, System.currentTimeMillis())
            .commit()
    }

    // --- NON-SENSITIVE LOGGING STREAK & MILESTONES (AsyncStorage equivalent, never in medical exports) ---

    fun updateStreak(today: LocalDate = LocalDate.now()): Int {
        val lastLogDate = regularPrefs.getString(StreakHelper.KEY_LAST_LOG_DATE, null)
        val current = regularPrefs.getInt(StreakHelper.KEY_LOG_STREAK, 0)
        val longest = regularPrefs.getInt(StreakHelper.KEY_LONGEST_STREAK, 0)

        val result = StreakHelper.computeUpdatedStreak(
            lastLogDateStr = lastLogDate,
            currentStreak = current,
            longestStreak = longest,
            today = today
        )

        regularPrefs.edit()
            .putInt(StreakHelper.KEY_LOG_STREAK, result.currentStreak)
            .putInt(StreakHelper.KEY_LONGEST_STREAK, result.longestStreak)
            .putString(StreakHelper.KEY_LAST_LOG_DATE, result.updatedLastLogDate)
            .commit()

        return result.currentStreak
    }

    fun getStreak(today: LocalDate = LocalDate.now()): Int {
        val lastLogDate = regularPrefs.getString(StreakHelper.KEY_LAST_LOG_DATE, null)
        val stored = regularPrefs.getInt(StreakHelper.KEY_LOG_STREAK, 0)
        val active = StreakHelper.resolveActiveStreak(lastLogDate, stored, today)
        if (active == 0 && stored != 0) {
            // Silent reset without guilt messaging
            regularPrefs.edit().putInt(StreakHelper.KEY_LOG_STREAK, 0).commit()
        }
        return active
    }

    fun getLongestStreak(): Int {
        return regularPrefs.getInt(StreakHelper.KEY_LONGEST_STREAK, 0)
    }

    fun getShownMilestones(): Set<Int> {
        val raw = regularPrefs.getString(StreakHelper.KEY_SHOWN_MILESTONES, null) ?: return emptySet()
        return try {
            val arr = org.json.JSONArray(raw)
            val set = mutableSetOf<Int>()
            for (i in 0 until arr.length()) {
                set.add(arr.getInt(i))
            }
            set
        } catch (_: Exception) {
            emptySet()
        }
    }

    fun markMilestoneShown(milestone: Int) {
        val updated = getShownMilestones().toMutableSet()
        if (updated.add(milestone)) {
            val arr = org.json.JSONArray()
            updated.sorted().forEach { arr.put(it) }
            regularPrefs.edit().putString(StreakHelper.KEY_SHOWN_MILESTONES, arr.toString()).commit()
        }
    }

    // --- NON-SENSITIVE NOTIFICATION SETTINGS ---

    var periodReminderEnabled: Boolean
        get() = regularPrefs.getBoolean("notif_period_reminder", true)
        set(value) { regularPrefs.edit().putBoolean("notif_period_reminder", value).commit() }

    var periodReminderDaysBefore: Int
        get() = regularPrefs.getInt("notif_period_days_before", 1)
        set(value) { regularPrefs.edit().putInt("notif_period_days_before", value).commit() }

    var periodReminderTime: String
        get() = regularPrefs.getString("notif_period_time", "08:00") ?: "08:00"
        set(value) { regularPrefs.edit().putString("notif_period_time", value).commit() }

    var ovulationAlertEnabled: Boolean
        get() = regularPrefs.getBoolean("notif_ovulation_alert", true)
        set(value) { regularPrefs.edit().putBoolean("notif_ovulation_alert", value).commit() }

    var dailyLogReminderEnabled: Boolean
        get() = regularPrefs.getBoolean("notif_daily_log", true)
        set(value) { regularPrefs.edit().putBoolean("notif_daily_log", value).commit() }

    var dailyLogReminderTime: String
        get() = regularPrefs.getString("notif_daily_log_time", "21:00") ?: "21:00"
        set(value) { regularPrefs.edit().putString("notif_daily_log_time", value).commit() }

    var padReminderEnabled: Boolean
        get() = regularPrefs.getBoolean("notif_pad_reminder", true)
        set(value) { regularPrefs.edit().putBoolean("notif_pad_reminder", value).commit() }

    // --- SENSITIVE DATA STORED IN SECURESTORE ---

    var userPin: String?
        get() {
            val pin = getSecure(KEY_USER_PIN)
            return if (pin.isNullOrEmpty()) null else pin
        }
        set(value) {
            if (value == null) {
                deleteSecure(KEY_USER_PIN)
            } else {
                saveSecure(KEY_USER_PIN, value)
            }
        }

    var userName: String
        get() = getSecure(KEY_USER_NAME) ?: ""
        set(value) { saveSecure(KEY_USER_NAME, value) }

    var lastPeriodStart: LocalDate
        get() {
            val dateStr = getSecure(KEY_LAST_PERIOD_START) ?: ""
            return if (dateStr.isNotEmpty()) {
                try {
                    LocalDate.parse(dateStr)
                } catch (e: Exception) {
                    LocalDate.now()
                }
            } else {
                LocalDate.now()
            }
        }
        set(value) { saveSecure(KEY_LAST_PERIOD_START, value.toString()) }

    var periodDuration: Int
        get() = getSecure(KEY_PERIOD_DURATION)?.toIntOrNull() ?: 5
        set(value) { saveSecure(KEY_PERIOD_DURATION, value) }

    var cycleLength: Int
        get() = getSecure(KEY_CYCLE_LENGTH)?.toIntOrNull() ?: 28
        set(value) { saveSecure(KEY_CYCLE_LENGTH, value) }

    var biometricEnabled: Boolean
        get() = getSecure(KEY_BIOMETRIC_ENABLED)?.toBooleanStrictOrNull() ?: false
        set(value) { saveSecure(KEY_BIOMETRIC_ENABLED, value) }

    var disguiseMode: Boolean
        get() = getSecure(KEY_DISGUISE_MODE)?.toBooleanStrictOrNull() ?: false
        set(value) { saveSecure(KEY_DISGUISE_MODE, value) }

    // Health-pattern-derived dismissal timestamp stored strictly in encrypted SecureStore
    var doctorFlagDismissedUntil: Long
        get() = getSecure(KEY_DOCTOR_FLAG_DISMISSED_UNTIL)?.toLongOrNull() ?: 0L
        set(value) { saveSecure(KEY_DOCTOR_FLAG_DISMISSED_UNTIL, value) }

    fun dismissDoctorFlagFor30Days(nowMs: Long = System.currentTimeMillis()) {
        doctorFlagDismissedUntil = nowMs + InsightsEngine.THIRTY_DAYS_MS
    }

    // --- INDIVIDUAL DAILY LOG ENTRIES IN SECURESTORE (log_YYYY-MM-DD) ---

    /**
     * Stores each daily log as an individual encrypted key in SecureStore: log_YYYY-MM-DD
     * Adheres to SecureStore's 2KB maximum per-key size limit.
     */
    fun saveLog(dateStr: String, logData: LogData) {
        val jsonObject = org.json.JSONObject()
        jsonObject.put("mood", logData.mood)
        jsonObject.put("flow", logData.flow)
        val symptomsArray = org.json.JSONArray()
        logData.symptoms.forEach { symptomsArray.put(it) }
        jsonObject.put("symptoms", symptomsArray)
        jsonObject.put("notes", logData.notes)

        saveSecure("log_$dateStr", jsonObject.toString())

        val parsedLogDate = try { LocalDate.parse(dateStr) } catch (_: Exception) { null }
        if (parsedLogDate != null && CycleHistoryHelper.shouldAutoRecordNewPeriodStart(
                lastPeriodStart = lastPeriodStart,
                logDate = parsedLogDate,
                flow = logData.flow
            )
        ) {
            recordNewPeriodStart(parsedLogDate)
        }

        if (dateStr == LocalDate.now().toString()) {
            updateStreak()
        }
    }

    /**
     * Retrieves an individual daily log from SecureStore by date.
     */
    fun getLog(dateStr: String): LogData? {
        val jsonStr = getSecure("log_$dateStr") ?: return null
        if (jsonStr.isEmpty()) return null
        return try {
            val jsonObject = org.json.JSONObject(jsonStr)
            val mood = jsonObject.optString("mood", "")
            val flow = jsonObject.optString("flow", "")
            val symptomsArray = jsonObject.optJSONArray("symptoms")
            val symptoms = mutableListOf<String>()
            if (symptomsArray != null) {
                for (i in 0 until symptomsArray.length()) {
                    symptoms.add(symptomsArray.getString(i))
                }
            }
            val notes = jsonObject.optString("notes", "")
            LogData(mood, flow, symptoms, notes)
        } catch (e: Exception) {
            null
        }
    }

    fun deleteLog(dateStr: String): Boolean {
        return deleteSecure("log_$dateStr")
    }

    /**
     * Returns all individual daily logs stored in SecureStore.
     */
    fun getAllLogs(): Map<String, LogData> {
        val result = mutableMapOf<String, LogData>()
        val allSecureKeys = SecureStore.getAllKeys(context)
        for (key in allSecureKeys) {
            if (key.startsWith("log_")) {
                val dateStr = key.removePrefix("log_")
                val logData = getLog(dateStr)
                if (logData != null) {
                    result[dateStr] = logData
                }
            }
        }
        return result
    }

    // --- PAST CYCLE HISTORY ('cycle_history' encrypted in SecureStore, max 12) ---

    fun getStoredCycleHistory(): List<PastCycleEntry> {
        val raw = getSecure(CycleHistoryHelper.KEY_CYCLE_HISTORY)
        return CycleHistoryHelper.deserializeHistory(raw)
    }

    fun saveStoredCycleHistory(entries: List<PastCycleEntry>) {
        val serialized = CycleHistoryHelper.serializeHistory(entries)
        saveSecure(CycleHistoryHelper.KEY_CYCLE_HISTORY, serialized)
    }

    /**
     * Records a newly logged period start date:
     * - If after current lastPeriodStart, saves the previous completed cycle to 'cycle_history'
     *   and updates lastPeriodStart.
     * - If before current lastPeriodStart, inserts the historical cycle into 'cycle_history'
     *   without regressing current lastPeriodStart.
     */
    fun recordNewPeriodStart(newStartDate: LocalDate) {
        val currentStart = lastPeriodStart
        if (newStartDate == currentStart) return

        val allLogs = getAllLogs()
        val stored = getStoredCycleHistory()

        if (newStartDate.isAfter(currentStart)) {
            val completed = CycleHistoryHelper.buildCompletedCycle(
                previousStart = currentStart,
                nextStart = newStartDate,
                defaultPeriodDuration = periodDuration,
                allLogs = allLogs
            )
            if (completed != null) {
                saveStoredCycleHistory(CycleHistoryHelper.upsertCompletedCycle(stored, completed))
            }
            lastPeriodStart = newStartDate
        } else {
            val nextBoundary = stored
                .map { it.startDate }
                .plus(currentStart)
                .filter { it.isAfter(newStartDate) }
                .minOrNull() ?: currentStart

            val completed = CycleHistoryHelper.buildCompletedCycle(
                previousStart = newStartDate,
                nextStart = nextBoundary,
                defaultPeriodDuration = periodDuration,
                allLogs = allLogs
            )
            if (completed != null) {
                saveStoredCycleHistory(CycleHistoryHelper.upsertCompletedCycle(stored, completed))
            }
        }
    }

    fun getPastCyclesForDisplay(): List<PastCycleEntry> {
        return CycleHistoryHelper.resolvePastCyclesForDisplay(
            storedHistory = getStoredCycleHistory(),
            lastPeriodStart = lastPeriodStart,
            defaultPeriodDuration = periodDuration,
            allLogs = getAllLogs()
        )
    }

    fun getCycleHistory(): List<CycleRecord> {
        val logs = getAllLogs()
        val storedHistory = getStoredCycleHistory()
        val flowDates = logs.filter {
            it.value.flow == "Light" || it.value.flow == "Medium" || it.value.flow == "Heavy"
        }.keys.mapNotNull {
            try { LocalDate.parse(it) } catch (e: Exception) { null }
        }.sorted()

        val detectedPeriods = mutableListOf<LocalDate>()
        var lastDate: LocalDate? = null
        for (date in flowDates) {
            if (lastDate == null || ChronoUnit.DAYS.between(lastDate, date) > 14) {
                detectedPeriods.add(date)
            }
            lastDate = date
        }

        storedHistory.forEach { entry ->
            if (!detectedPeriods.contains(entry.startDate)) {
                detectedPeriods.add(entry.startDate)
            }
        }

        val onboardingStart = lastPeriodStart
        if (!detectedPeriods.contains(onboardingStart)) {
            detectedPeriods.add(onboardingStart)
        }
        detectedPeriods.sort()

        val records = mutableListOf<CycleRecord>()
        for (i in 0 until detectedPeriods.size) {
            val start = detectedPeriods[i]
            val duration = if (i < detectedPeriods.size - 1) {
                ChronoUnit.DAYS.between(start, detectedPeriods[i + 1]).toInt()
            } else {
                storedHistory.firstOrNull { it.startDate == start }?.cycleLengthDays ?: cycleLength
            }
            val notesStr = logs[start.toString()]?.notes ?: ""
            records.add(CycleRecord(
                cycleNo = i + 1,
                startDate = start,
                duration = duration,
                notes = notesStr.ifEmpty { "Regular Cycle" }
            ))
        }

        return records.sortedByDescending { it.startDate }
    }

    // --- SENSITIVE LOCKOUT & PIN ATTEMPTS (DELEGATED TO PINAUTH) ---

    var lockoutDuration: Long
        get() = PinAuth.getLockoutTotalDuration(context)
        set(value) { saveSecure("lockout_duration", value) }

    fun getLockoutTimeRemaining(): Long {
        return PinAuth.getRemainingMs(context)
    }

    fun setLockout(durationMs: Long) {
        saveSecure("lockout_duration", durationMs)
        saveSecure(PinAuth.KEY_PIN_LOCKOUT_UNTIL, System.currentTimeMillis() + durationMs)
        saveSecure("lockout_expiration_time", System.currentTimeMillis() + durationMs)
    }

    fun clearLockout() {
        PinAuth.resetAttempts(context)
    }

    var wrongAttempts: Int
        get() = PinAuth.getAttempts(context)
        set(value) { saveSecure(PinAuth.KEY_PIN_ATTEMPTS, value) }

    // --- SENSITIVE SUBSCRIPTION & RAZORPAY PREFERENCES ---

    var razorpayKeyId: String
        get() = getSecure("razorpay_key_id") ?: ""
        set(value) { saveSecure("razorpay_key_id", value) }

    var monthlyPlanId: String
        get() = getSecure("monthly_plan_id") ?: ""
        set(value) { saveSecure("monthly_plan_id", value) }

    var yearlyPlanId: String
        get() = getSecure("yearly_plan_id") ?: ""
        set(value) { saveSecure("yearly_plan_id", value) }

    var isPremiumUser: Boolean
        get() = getSecure("is_premium_user")?.toBooleanStrictOrNull() ?: false
        set(value) { saveSecure("is_premium_user", value) }

    var subscriptionPlan: String
        get() = getSecure("subscription_plan") ?: "none"
        set(value) { saveSecure("subscription_plan", value) }

    // --- CLEAR EVERYTHING ---

    fun clear() {
        ProfileAvatarHelper.deleteProfilePhotoFile(context)
        regularPrefs.edit().clear().commit()
        SecureStore.clear(context)
    }
}
