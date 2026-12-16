package com.anish18.classflow.core.data.repository

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppSettings @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs = context.getSharedPreferences("classflow_prefs", Context.MODE_PRIVATE)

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

    private val _showTasksOnTimetable = MutableStateFlow(true)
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

    // ─── Morning Digest Settings ──────────────────────────────
    private val _morningDigestEnabled = MutableStateFlow(prefs.getBoolean("morning_digest_enabled", true))
    val morningDigestEnabled: StateFlow<Boolean> = _morningDigestEnabled.asStateFlow()

    fun setMorningDigestEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("morning_digest_enabled", enabled).apply()
        _morningDigestEnabled.value = enabled
    }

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
        return if (raw.isEmpty()) emptyList() else raw.split("|").filter { it.isNotBlank() }
    }

    private val _recentRooms = MutableStateFlow(loadRecentRooms())
    val recentRooms: StateFlow<List<String>> = _recentRooms.asStateFlow()

    fun addRecentRoom(room: String) {
        val trimmed = room.trim()
        if (trimmed.isEmpty()) return
        val updated = (listOf(trimmed) + _recentRooms.value.filter { it != trimmed })
            .take(MAX_RECENT_ROOMS)
        prefs.edit().putString(RECENT_ROOMS_KEY, updated.joinToString("|")).apply()
        _recentRooms.value = updated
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
    private val _dailyDigestEnabled = MutableStateFlow(prefs.getBoolean("daily_digest_enabled", true))
    val dailyDigestEnabled: StateFlow<Boolean> = _dailyDigestEnabled.asStateFlow()

    fun setDailyDigestEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("daily_digest_enabled", enabled).apply()
        _dailyDigestEnabled.value = enabled
    }

    // ─── Gemini AI Settings ───────────────────────────────────────────────────────
    private val _geminiApiKey = MutableStateFlow(prefs.getString("gemini_api_key", null))
    val geminiApiKey: StateFlow<String?> = _geminiApiKey.asStateFlow()

    private val _geminiModel = run {
        val saved = prefs.getString("gemini_model", "gemini-2.5-flash") ?: "gemini-2.5-flash"
        val active = if (saved.contains("1.5") || saved.contains("2.0")) "gemini-2.5-flash" else saved
        MutableStateFlow(active)
    }
    val geminiModel: StateFlow<String> = _geminiModel.asStateFlow()

    fun setGeminiApiKey(apiKey: String?) {
        val clean = apiKey?.trim()?.ifBlank { null }
        if (clean == null) {
            prefs.edit().remove("gemini_api_key").apply()
        } else {
            prefs.edit().putString("gemini_api_key", clean).apply()
        }
        _geminiApiKey.value = clean
    }

    fun setGeminiModel(model: String) {
        val clean = if (model.contains("1.5") || model.contains("2.0")) "gemini-2.5-flash" else model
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
}
