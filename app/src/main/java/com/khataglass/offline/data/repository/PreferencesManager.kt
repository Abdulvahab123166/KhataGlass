package com.khataglass.offline.data.repository

import android.content.Context
import androidx.core.content.edit
import com.khataglass.offline.data.model.AutoLockDuration
import com.khataglass.offline.data.model.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Lightweight SharedPreferences wrapper exposing reactive StateFlows.
 */
class PreferencesManager(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _bookName = MutableStateFlow(prefs.getString(KEY_BOOK_NAME, "") ?: "")
    val bookName: StateFlow<String> = _bookName.asStateFlow()

    private val _themeMode = MutableStateFlow(
        runCatching { ThemeMode.valueOf(prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)!!) }
            .getOrDefault(ThemeMode.SYSTEM)
    )
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _biometricEnabled = MutableStateFlow(prefs.getBoolean(KEY_BIOMETRIC_ENABLED, false))
    val biometricEnabled: StateFlow<Boolean> = _biometricEnabled.asStateFlow()

    private val _hideScreenshots = MutableStateFlow(prefs.getBoolean(KEY_HIDE_SCREENSHOTS, false))
    val hideScreenshots: StateFlow<Boolean> = _hideScreenshots.asStateFlow()

    private val _autoLockDuration = MutableStateFlow(
        runCatching {
            AutoLockDuration.valueOf(
                prefs.getString(KEY_AUTO_LOCK, AutoLockDuration.IMMEDIATELY.name)!!
            )
        }.getOrDefault(AutoLockDuration.IMMEDIATELY)
    )
    val autoLockDuration: StateFlow<AutoLockDuration> = _autoLockDuration.asStateFlow()

    private val _lastBackupMillis = MutableStateFlow(prefs.getLong(KEY_LAST_BACKUP, 0L))
    val lastBackupMillis: StateFlow<Long> = _lastBackupMillis.asStateFlow()

    fun setBookName(name: String) {
        val trimmed = name.trim()
        prefs.edit { putString(KEY_BOOK_NAME, trimmed) }
        _bookName.value = trimmed
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit { putString(KEY_THEME_MODE, mode.name) }
        _themeMode.value = mode
    }

    fun setBiometricEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_BIOMETRIC_ENABLED, enabled) }
        _biometricEnabled.value = enabled
    }

    fun setHideScreenshots(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_HIDE_SCREENSHOTS, enabled) }
        _hideScreenshots.value = enabled
    }

    fun setAutoLockDuration(duration: AutoLockDuration) {
        prefs.edit { putString(KEY_AUTO_LOCK, duration.name) }
        _autoLockDuration.value = duration
    }

    fun setLastBackupMillis(millis: Long) {
        prefs.edit { putLong(KEY_LAST_BACKUP, millis) }
        _lastBackupMillis.value = millis
    }

    companion object {
        private const val PREFS_NAME = "khataglass_prefs"
        private const val KEY_BOOK_NAME = "book_name"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_BIOMETRIC_ENABLED = "biometric_enabled"
        private const val KEY_HIDE_SCREENSHOTS = "hide_screenshots"
        private const val KEY_AUTO_LOCK = "auto_lock_duration"
        private const val KEY_LAST_BACKUP = "last_backup_millis"
    }
}
