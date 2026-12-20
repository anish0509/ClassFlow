package com.anish18.classflow.core.data.repository

import android.content.Context
import android.util.Log
import com.anish18.classflow.core.auth.GeminiKeyCrypto
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppSettings @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs = context.getSharedPreferences("classflow_prefs", Context.MODE_PRIVATE)
    private val recentRoomsLock = Any()
    private val geminiKeyLock = Any()
    private val settingsScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    @Volatile
    private var geminiKeyModifiedByUser = false

    private val _keyStoreError = MutableStateFlow<String?>(null)
    val keyStoreError: StateFlow<String?> = _keyStoreError.asStateFlow()

    private fun loadAndMigrateGeminiApiKey(): String? {
        val encrypted = prefs.getString("gemini_api_key_enc", null)
        if (!encrypted.isNullOrBlank()) {
            val result = GeminiKeyCrypto.decryptWithError(encrypted)
            val decrypted = result.getOrNull()?.trim()?.ifBlank { null }
            if (decrypted != null) {
                if (prefs.contains("gemini_api_key")) {
                    prefs.edit().remove("gemini_api_key").apply()
                }
                _keyStoreError.value = null
                return decrypted
            }
            // Preserve existing ciphertext instead of silently destroying it on transient Keystore errors.
            _keyStoreError.value = "Unable to unlock saved API key from Android Keystore. Please re-enter it if needed."
            Log.w("AppSettings", "Failed to decrypt stored Gemini API key; preserving ciphertext")
            return null
        }
        val legacy = prefs.getString("gemini_api_key", null)?.trim()?.ifBlank { null }
        if (legacy != null) {
            val encResult = GeminiKeyCrypto.encryptWithError(legacy)
            val newlyEncrypted = encResult.getOrNull()
            if (newlyEncrypted != null) {
                prefs.edit()
                    .putString("gemini_api_key_enc", newlyEncrypted)
                    .remove("gemini_api_key")
                    .apply()
                _keyStoreError.value = null
            } else {
                // Keep legacy entry intact until encryption succeeds instead of deleting it.
                _keyStoreError.value = "Android Keystore unavailable; legacy API key migration deferred."
                Log.w("AppSettings", "Could not encrypt legacy Gemini API key during migration")
            }
        }
        return legacy
    }

    private val _backgroundStyle = MutableStateFlow(prefs.getString("background_style", "Dark") ?: "Dark")
    val backgroundStyle: StateFlow<String> = _backgroundStyle.asStateFlow()


    private val _wallpaperType = MutableStateFlow(prefs.getString("wallpaper_type", "default") ?: "default")
    val wallpaperType: StateFlow<String> = _wallpaperType.asStateFlow()

    private val _wallpaperColorHex = MutableStateFlow(prefs.getString("wallpaper_color_hex", "#000000") ?: "#000000")
    val wallpaperColorHex: StateFlow<String> = _wallpaperColorHex.asStateFlow()

    private val _wallpaperGradientId = MutableStateFlow(prefs.getString("wallpaper_gradient_id", "aurora") ?: "aurora")
    val wallpaperGradientId: StateFlow<String> = _wallpaperGradientId.asStateFlow()

    private val _wallpaperImageUri = MutableStateFlow(prefs.getString("wallpaper_image_uri", null))
    val wallpaperImageUri: StateFlow<String?> = _wallpaperImageUri.asStateFlow()

    private val _wallpaperDimLevel = MutableStateFlow(prefs.getFloat("wallpaper_dim_level", 0.35f))
    val wallpaperDimLevel: StateFlow<Float> = _wallpaperDimLevel.asStateFlow()

    private val _showTasksOnTimetable = MutableStateFlow(prefs.getBoolean("show_tasks_on_timetable", true))
    val showTasksOnTimetable: StateFlow<Boolean> = _showTasksOnTimetable.asStateFlow()

    // Persistent notification states
    private val _notificationsEnabled = MutableStateFlow(prefs.getBoolean("notifications_enabled", true))
    val notificationsEnabled: StateFlow<Boolean> = _notificationsEnabled.asStateFlow()

    private val _classReminderBuffer = MutableStateFlow(prefs.getInt("class_reminder_buffer", 10))
    val classReminderBuffer: StateFlow<Int> = _classReminderBuffer.asStateFlow()

    private val _taskReminderEnabled = MutableStateFlow(prefs.getBoolean("task_reminder_enabled", true))
    val taskReminderEnabled: StateFlow<Boolean> = _taskReminderEnabled.asStateFlow()

    private val _taskReminderBuffer = MutableStateFlow(prefs.getInt("task_reminder_buffer", 30))
    val taskReminderBuffer: StateFlow<Int> = _taskReminderBuffer.asStateFlow()

    private val _examReminderEnabled = MutableStateFlow(prefs.getBoolean("exam_reminder_enabled", true))
    val examReminderEnabled: StateFlow<Boolean> = _examReminderEnabled.asStateFlow()

    private val _liveClassNotificationEnabled = MutableStateFlow(
        prefs.getBoolean("live_class_notification_enabled", true)
    )
    val liveClassNotificationEnabled: StateFlow<Boolean> = _liveClassNotificationEnabled.asStateFlow()

    fun setLiveClassNotificationEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("live_class_notification_enabled", enabled).apply()
        _liveClassNotificationEnabled.value = enabled
    }

    fun setBackgroundStyle(style: String) {
        prefs.edit().putString("background_style", style).apply()
        _backgroundStyle.value = style
    }


    fun setWallpaperType(type: String) {
        prefs.edit().putString("wallpaper_type", type).apply()
        _wallpaperType.value = type
    }

    fun setWallpaperColorHex(hex: String) {
        prefs.edit().putString("wallpaper_color_hex", hex).apply()
        _wallpaperColorHex.value = hex
    }

    fun setWallpaperGradientId(id: String) {
        prefs.edit().putString("wallpaper_gradient_id", id).apply()
        _wallpaperGradientId.value = id
    }

    fun setWallpaperImageUri(uriStr: String?) {
        if (uriStr == null) {
            prefs.edit().remove("wallpaper_image_uri").apply()
        } else {
            prefs.edit().putString("wallpaper_image_uri", uriStr).apply()
        }
        _wallpaperImageUri.value = uriStr
    }

    fun setWallpaperDimLevel(level: Float) {
        prefs.edit().putFloat("wallpaper_dim_level", level).apply()
        _wallpaperDimLevel.value = level
    }

    fun setShowTasksOnTimetable(show: Boolean) {
        prefs.edit().putBoolean("show_tasks_on_timetable", show).apply()
        _showTasksOnTimetable.value = show
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("notifications_enabled", enabled).apply()
        _notificationsEnabled.value = enabled
    }

    fun setClassReminderBuffer(buffer: Int) {
        prefs.edit().putInt("class_reminder_buffer", buffer).apply()
        _classReminderBuffer.value = buffer
    }

    fun setTaskReminderEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("task_reminder_enabled", enabled).apply()
        _taskReminderEnabled.value = enabled
    }

    fun setTaskReminderBuffer(buffer: Int) {
        prefs.edit().putInt("task_reminder_buffer", buffer).apply()
        _taskReminderBuffer.value = buffer
    }

    fun setExamReminderEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("exam_reminder_enabled", enabled).apply()
        _examReminderEnabled.value = enabled
    }

    private val _studyModeEnabled = MutableStateFlow(prefs.getBoolean("study_mode_enabled", false))
    val studyModeEnabled: StateFlow<Boolean> = _studyModeEnabled.asStateFlow()

    fun setStudyModeEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("study_mode_enabled", enabled).apply()
        _studyModeEnabled.value = enabled
    }

    private val _studyModeType = MutableStateFlow(prefs.getString("study_mode_type", "vibrate") ?: "vibrate")
    val studyModeType: StateFlow<String> = _studyModeType.asStateFlow()

    fun setStudyModeType(type: String) {
        prefs.edit().putString("study_mode_type", type).apply()
        _studyModeType.value = type
    }

    // ─── Morning / Daily Digest Settings (single backing StateFlow) ───
    private val initialDigestEnabled = prefs.getBoolean(
        "daily_digest_enabled",
        prefs.getBoolean("morning_digest_enabled", false)
    )
    private val _digestEnabled = MutableStateFlow(initialDigestEnabled)
    val morningDigestEnabled: StateFlow<Boolean> = _digestEnabled.asStateFlow()
    val dailyDigestEnabled: StateFlow<Boolean> = _digestEnabled.asStateFlow()

    fun setMorningDigestEnabled(enabled: Boolean) = setDailyDigestEnabled(enabled)

    private val _morningDigestTime = MutableStateFlow(prefs.getString("morning_digest_time", "07:30") ?: "07:30")
    val morningDigestTime: StateFlow<String> = _morningDigestTime.asStateFlow()

    fun setMorningDigestTime(time: String) {
        prefs.edit().putString("morning_digest_time", time).apply()
        _morningDigestTime.value = time
    }

    // ─── DND Advanced Settings (Buffer) ──────────────────────────────
    private val _dndBufferMinutes = MutableStateFlow(prefs.getInt("dnd_buffer_minutes", 5))
    val dndBufferMinutes: StateFlow<Int> = _dndBufferMinutes.asStateFlow()

    fun setDndBufferMinutes(minutes: Int) {
        prefs.edit().putInt("dnd_buffer_minutes", minutes).apply()
        _dndBufferMinutes.value = minutes
    }

    fun getSavedRingerMode(): Int {
        return prefs.getInt("saved_ringer_mode", -1)
    }

    fun saveRingerMode(mode: Int) {
        prefs.edit().putInt("saved_ringer_mode", mode).apply()
    }



    // ─── Recent Rooms ────────────────────────────────────────────────────────────
    private val RECENT_ROOMS_KEY = "recent_rooms"
    private val MAX_RECENT_ROOMS = 5

    private fun loadRecentRooms(): List<String> {
        val raw = prefs.getString(RECENT_ROOMS_KEY, "") ?: ""
        if (raw.isEmpty()) return emptyList()
        if (raw.trimStart().startsWith("[")) {
            val parsed = runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val item = arr.optString(i).trim()
                        if (item.isNotEmpty()) add(item)
                    }
                }
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return raw.split("|").map { it.trim() }.filter { it.isNotEmpty() }
    }

    private val _recentRooms = MutableStateFlow(loadRecentRooms())
    val recentRooms: StateFlow<List<String>> = _recentRooms.asStateFlow()

    fun addRecentRoom(room: String) {
        val trimmed = room.trim()
        if (trimmed.isEmpty()) return
        synchronized(recentRoomsLock) {
            val updated = (listOf(trimmed) + _recentRooms.value.filter { it != trimmed })
                .take(MAX_RECENT_ROOMS)
            val json = JSONArray(updated).toString()
            prefs.edit().putString(RECENT_ROOMS_KEY, json).apply()
            _recentRooms.value = updated
        }
    }

    // ─── Onboarding & Tutorial ───────────────────────────────────────────────────
    private val _hasSeenOnboarding = MutableStateFlow(prefs.getBoolean("has_seen_onboarding", false))
    val hasSeenOnboarding: StateFlow<Boolean> = _hasSeenOnboarding.asStateFlow()

    fun setHasSeenOnboarding(seen: Boolean) {
        prefs.edit().putBoolean("has_seen_onboarding", seen).apply()
        _hasSeenOnboarding.value = seen
    }

    private val _hasSeenTutorial = MutableStateFlow(prefs.getBoolean("has_seen_tutorial", false))
    val hasSeenTutorial: StateFlow<Boolean> = _hasSeenTutorial.asStateFlow()

    fun setHasSeenTutorial(seen: Boolean) {
        prefs.edit().putBoolean("has_seen_tutorial", seen).apply()
        _hasSeenTutorial.value = seen
    }

    // ─── Daily Digest ─────────────────────────────────────────────────────────────
    fun setDailyDigestEnabled(enabled: Boolean) {
        prefs.edit()
            .putBoolean("daily_digest_enabled", enabled)
            .putBoolean("morning_digest_enabled", enabled)
            .apply()
        _digestEnabled.value = enabled
    }

    // ─── Gemini AI Settings ───────────────────────────────────────────────────────
    private val _geminiApiKey = MutableStateFlow<String?>(null)
    val geminiApiKey: StateFlow<String?> = _geminiApiKey.asStateFlow()

    private val _geminiModel = run {
        val saved = prefs.getString("gemini_model", DEFAULT_GEMINI_MODEL) ?: DEFAULT_GEMINI_MODEL
        val active = normalizeGeminiModel(saved)
        if (active != saved) {
            prefs.edit().putString("gemini_model", active).apply()
        }
        MutableStateFlow(active)
    }
    val geminiModel: StateFlow<String> = _geminiModel.asStateFlow()

    init {
        if (prefs.contains("gemini_api_key_enc") || prefs.contains("gemini_api_key")) {
            settingsScope.launch {
                val loaded = synchronized(geminiKeyLock) {
                    if (geminiKeyModifiedByUser) return@synchronized null
                    loadAndMigrateGeminiApiKey()
                }
                if (!geminiKeyModifiedByUser && loaded != null) {
                    _geminiApiKey.value = loaded
                }
            }
        }
    }

    /**
     * Encrypts and persists the API key via Android Keystore.
     * Returns false without deleting any previously persisted key or updating [geminiApiKey]
     * if encryption fails.
     */
    fun setGeminiApiKeySafe(apiKey: String?): Boolean {
        val clean = apiKey?.trim()?.ifBlank { null }
        synchronized(geminiKeyLock) {
            geminiKeyModifiedByUser = true
            if (clean == null) {
                prefs.edit()
                    .remove("gemini_api_key_enc")
                    .remove("gemini_api_key")
                    .apply()
                _keyStoreError.value = null
                _geminiApiKey.value = null
                return true
            }
            val encResult = GeminiKeyCrypto.encryptWithError(clean)
            val encrypted = encResult.getOrNull()
            return if (encrypted != null) {
                prefs.edit()
                    .putString("gemini_api_key_enc", encrypted)
                    .remove("gemini_api_key")
                    .apply()
                _keyStoreError.value = null
                _geminiApiKey.value = clean
                true
            } else {
                _keyStoreError.value = "Failed to encrypt API key with Android Keystore; previous key preserved."
                Log.w("AppSettings", "Refused to overwrite persisted Gemini API key after encryption failure")
                false
            }
        }
    }

    fun setGeminiApiKey(apiKey: String?) {
        setGeminiApiKeySafe(apiKey)
    }

    fun setGeminiModel(model: String) {
        val clean = normalizeGeminiModel(model)
        prefs.edit().putString("gemini_model", clean).apply()
        _geminiModel.value = clean
    }

    // ─── Auto-Backup Settings ─────────────────────────────────────────────────────
    private val _autoBackupEnabled = MutableStateFlow(prefs.getBoolean("auto_backup_enabled", true))
    val autoBackupEnabled: StateFlow<Boolean> = _autoBackupEnabled.asStateFlow()

    private val _autoBackupFolderUri = MutableStateFlow(prefs.getString("auto_backup_folder_uri", null))
    val autoBackupFolderUri: StateFlow<String?> = _autoBackupFolderUri.asStateFlow()

    private val _lastAutoBackupAt = MutableStateFlow(prefs.getLong("last_auto_backup_at", 0L))
    val lastAutoBackupAt: StateFlow<Long> = _lastAutoBackupAt.asStateFlow()

    private val _lastLocalAutoBackupFailureAt = MutableStateFlow(prefs.getLong("last_local_auto_backup_failure_at", 0L))
    val lastLocalAutoBackupFailureAt: StateFlow<Long> = _lastLocalAutoBackupFailureAt.asStateFlow()

    private val _lastSafAutoBackupAt = MutableStateFlow(prefs.getLong("last_saf_auto_backup_at", 0L))
    val lastSafAutoBackupAt: StateFlow<Long> = _lastSafAutoBackupAt.asStateFlow()

    private val _lastSafAutoBackupFailureAt = MutableStateFlow(prefs.getLong("last_saf_auto_backup_failure_at", 0L))
    val lastSafAutoBackupFailureAt: StateFlow<Long> = _lastSafAutoBackupFailureAt.asStateFlow()

    fun setAutoBackupEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("auto_backup_enabled", enabled).apply()
        _autoBackupEnabled.value = enabled
    }

    fun setAutoBackupFolderUri(uri: String?) {
        if (uri.isNullOrBlank()) {
            prefs.edit().remove("auto_backup_folder_uri").apply()
            _autoBackupFolderUri.value = null
        } else {
            prefs.edit().putString("auto_backup_folder_uri", uri).apply()
            _autoBackupFolderUri.value = uri
        }
    }

    fun setLastAutoBackupAt(timestampMillis: Long) {
        prefs.edit().putLong("last_auto_backup_at", timestampMillis).apply()
        _lastAutoBackupAt.value = timestampMillis
    }

    fun setLastLocalAutoBackupFailureAt(timestampMillis: Long) {
        prefs.edit().putLong("last_local_auto_backup_failure_at", timestampMillis).apply()
        _lastLocalAutoBackupFailureAt.value = timestampMillis
    }

    fun setLastSafAutoBackupAt(timestampMillis: Long) {
        prefs.edit().putLong("last_saf_auto_backup_at", timestampMillis).apply()
        _lastSafAutoBackupAt.value = timestampMillis
    }

    fun setLastSafAutoBackupFailureAt(timestampMillis: Long) {
        prefs.edit().putLong("last_saf_auto_backup_failure_at", timestampMillis).apply()
        _lastSafAutoBackupFailureAt.value = timestampMillis
    }

    // ─── Flow AI Chat History Persistence ────────────────────────────────────────
    fun getFlowAiChatHistoryJson(): String? = prefs.getString("flow_ai_chat_history_v1", null)

    fun setFlowAiChatHistoryJson(json: String?) {
        if (json.isNullOrBlank()) {
            prefs.edit().remove("flow_ai_chat_history_v1").apply()
        } else {
            prefs.edit().putString("flow_ai_chat_history_v1", json).apply()
        }
    }

    companion object {
        const val DEFAULT_GEMINI_MODEL = "gemini-2.5-flash"

        fun normalizeGeminiModel(model: String?): String {
            val clean = model?.trim().orEmpty()
            return if (clean.isEmpty() || clean.contains("1.5") || clean.contains("2.0")) {
                DEFAULT_GEMINI_MODEL
            } else {
                clean
            }
        }
    }
}
