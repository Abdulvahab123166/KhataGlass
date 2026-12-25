package com.khataglass.offline.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import com.khataglass.offline.BuildConfig
import com.khataglass.offline.R
import com.khataglass.offline.data.model.AppLanguage
import com.khataglass.offline.data.model.AutoLockDuration
import com.khataglass.offline.data.model.BackupPreview
import com.khataglass.offline.data.model.ThemeMode
import com.khataglass.offline.data.repository.BackupManager
import com.khataglass.offline.data.repository.PreferencesManager
import com.khataglass.offline.data.repository.ReceiptStorage
import com.khataglass.offline.data.repository.SecurityManager
import com.khataglass.offline.domain.TimeUtils
import com.khataglass.offline.ui.components.ConfirmActionDialog
import com.khataglass.offline.ui.components.glassTextFieldColors
import com.khataglass.offline.ui.theme.GlassCard
import com.khataglass.offline.ui.theme.GlassIcons
import com.khataglass.offline.ui.theme.GlassPrimaryButton
import com.khataglass.offline.ui.theme.GlassSegmentedControl
import com.khataglass.offline.ui.theme.KhataTheme
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    preferences: PreferencesManager,
    securityManager: SecurityManager,
    backupManager: BackupManager,
    receiptStorage: ReceiptStorage,
    onOpenPinSetup: () -> Unit,
    onOpenPinDisable: () -> Unit,
    onHideScreenshotsChanged: (Boolean) -> Unit
) {
    val c = KhataTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val bookName by preferences.bookName.collectAsState()
    val themeMode by preferences.themeMode.collectAsState()
    val isPinEnabled by securityManager.isPinEnabled.collectAsState()
    val biometricEnabled by preferences.biometricEnabled.collectAsState()
    val hideScreenshots by preferences.hideScreenshots.collectAsState()
    val autoLock by preferences.autoLockDuration.collectAsState()
    val lastBackupMillis by preferences.lastBackupMillis.collectAsState()

    val biometricAvailable = remember { securityManager.isBiometricAvailable() }
    val storageKb = remember(lastBackupMillis) { (receiptStorage.totalStorageBytes() / 1024L) }

    val currentLocaleTag = AppCompatDelegate.getApplicationLocales().toLanguageTags()
    val currentLanguage = remember(currentLocaleTag) { AppLanguage.fromTag(currentLocaleTag) }

    var showBookNameDialog by remember { mutableStateOf(false) }
    var isBackingUp by remember { mutableStateOf(false) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var pendingRestorePreview by remember { mutableStateOf<BackupPreview?>(null) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri: Uri? ->
        if (uri != null) {
            isBackingUp = true
            scope.launch {
                backupManager.exportBackup(uri).onSuccess { preview ->
                    Toast.makeText(
                        context,
                        context.getString(
                            R.string.backup_success,
                            preview.partyCount,
                            preview.transactionCount,
                            preview.receiptCount
                        ),
                        Toast.LENGTH_LONG
                    ).show()
                }.onFailure { err ->
                    Toast.makeText(
                        context,
                        err.localizedMessage ?: context.getString(R.string.backup_failed),
                        Toast.LENGTH_LONG
                    ).show()
                }
                isBackingUp = false
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            isBackingUp = true
            scope.launch {
                backupManager.inspectBackup(uri).onSuccess { preview ->
                    pendingRestoreUri = uri
                    pendingRestorePreview = preview
                }.onFailure { err ->
                    Toast.makeText(
                        context,
                        err.localizedMessage ?: context.getString(R.string.restore_invalid),
                        Toast.LENGTH_LONG
                    ).show()
                }
                isBackingUp = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Text(
            text = stringResource(R.string.nav_settings),
            style = MaterialTheme.typography.headlineMedium,
            color = c.inkPrimary,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Book Name Card
            item(key = "book_name") {
                GlassCard(
                    shape = RoundedCornerShape(22.dp),
                    contentPadding = PaddingValues(16.dp),
                    onClick = { showBookNameDialog = true }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SettingsIconBadge(GlassIcons.Book, c.accent, c.accentSoft)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.khata_book_name),
                                style = MaterialTheme.typography.labelMedium,
                                color = c.inkTertiary
                            )
                            Text(
                                text = bookName.ifBlank { stringResource(R.string.default_book_name) },
                                style = MaterialTheme.typography.titleMedium,
                                color = c.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(GlassIcons.Edit, null, tint = c.inkTertiary, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Appearance Card (Light / Dark / System)
            item(key = "appearance") {
                GlassCard(
                    shape = RoundedCornerShape(22.dp),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SettingsIconBadge(GlassIcons.Moon, c.accent, c.accentSoft)
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = stringResource(R.string.appearance),
                                style = MaterialTheme.typography.titleMedium,
                                color = c.inkPrimary
                            )
                        }
                        val modes = listOf(ThemeMode.LIGHT, ThemeMode.DARK, ThemeMode.SYSTEM)
                        GlassSegmentedControl(
                            options = listOf(
                                stringResource(R.string.theme_light),
                                stringResource(R.string.theme_dark),
                                stringResource(R.string.theme_system)
                            ),
                            selectedIndex = modes.indexOf(themeMode).coerceAtLeast(0),
                            onSelect = { preferences.setThemeMode(modes[it]) }
                        )
                    }
                }
            }

            // Language Card (English / हिन्दी / اردو with live RTL)
            item(key = "language") {
                GlassCard(
                    shape = RoundedCornerShape(22.dp),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SettingsIconBadge(GlassIcons.Globe, c.got, c.gotSoft)
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = stringResource(R.string.language),
                                style = MaterialTheme.typography.titleMedium,
                                color = c.inkPrimary
                            )
                        }
                        val langs = listOf(AppLanguage.ENGLISH, AppLanguage.HINDI, AppLanguage.URDU)
                        GlassSegmentedControl(
                            options = langs.map { it.nativeLabel },
                            selectedIndex = langs.indexOf(currentLanguage).coerceAtLeast(0),
                            onSelect = { idx ->
                                val tag = langs[idx].tag
                                AppCompatDelegate.setApplicationLocales(
                                    LocaleListCompat.forLanguageTags(tag)
                                )
                            }
                        )
                    }
                }
            }

            // Security & Privacy Card
            item(key = "security") {
                GlassCard(
                    shape = RoundedCornerShape(22.dp),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SettingsIconBadge(GlassIcons.Shield, c.accent, c.accentSoft)
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = stringResource(R.string.security_and_lock),
                                style = MaterialTheme.typography.titleMedium,
                                color = c.inkPrimary
                            )
                        }

                        // PIN toggle
                        SettingsToggleRow(
                            icon = GlassIcons.Lock,
                            title = stringResource(R.string.app_pin_lock),
                            subtitle = if (isPinEnabled) stringResource(R.string.pin_enabled_hint)
                            else stringResource(R.string.pin_disabled_hint),
                            checked = isPinEnabled,
                            onCheckedChange = { enable ->
                                if (enable) onOpenPinSetup() else onOpenPinDisable()
                            }
                        )

                        if (isPinEnabled) {
                            TextButton(
                                onClick = onOpenPinSetup,
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                            ) {
                                Text(stringResource(R.string.change_pin), color = c.accent)
                            }

                            if (biometricAvailable) {
                                SettingsToggleRow(
                                    icon = GlassIcons.Fingerprint,
                                    title = stringResource(R.string.biometric_unlock),
                                    subtitle = stringResource(R.string.biometric_hint),
                                    checked = biometricEnabled,
                                    onCheckedChange = { preferences.setBiometricEnabled(it) }
                                )
                            }

                            Text(
                                text = stringResource(R.string.auto_lock_after),
                                style = MaterialTheme.typography.labelMedium,
                                color = c.inkTertiary
                            )
                            val durations = listOf(
                                AutoLockDuration.IMMEDIATELY,
                                AutoLockDuration.ONE_MINUTE,
                                AutoLockDuration.FIVE_MINUTES
                            )
                            GlassSegmentedControl(
                                options = listOf(
                                    stringResource(R.string.lock_now_option),
                                    stringResource(R.string.lock_1_min),
                                    stringResource(R.string.lock_5_min)
                                ),
                                selectedIndex = durations.indexOf(autoLock).coerceAtLeast(0),
                                onSelect = { preferences.setAutoLockDuration(durations[it]) }
                            )
                        }

                        Box(Modifier.fillMaxWidth().height(1.dp).background(c.glassDivider))

                        SettingsToggleRow(
                            icon = GlassIcons.EyeOff,
                            title = stringResource(R.string.hide_screenshots),
                            subtitle = stringResource(R.string.hide_screenshots_hint),
                            checked = hideScreenshots,
                            onCheckedChange = {
                                preferences.setHideScreenshots(it)
                                onHideScreenshotsChanged(it)
                            }
                        )
                    }
                }
            }

            // Local Backup & Restore Card
            item(key = "backup") {
                GlassCard(
                    shape = RoundedCornerShape(22.dp),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SettingsIconBadge(GlassIcons.Backup, c.got, c.gotSoft)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.local_backup_restore),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = c.inkPrimary
                                )
                                Text(
                                    text = if (lastBackupMillis > 0L) {
                                        stringResource(R.string.last_backup_at, TimeUtils.formatDateTime(lastBackupMillis))
                                    } else {
                                        stringResource(R.string.no_backup_yet)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.inkTertiary
                                )
                            }
                        }

                        Text(
                            text = stringResource(R.string.backup_includes_receipts, storageKb),
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.inkSecondary
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            GlassPrimaryButton(
                                text = stringResource(R.string.backup_now),
                                icon = GlassIcons.Backup,
                                enabled = !isBackingUp,
                                height = 46.dp,
                                onClick = {
                                    val fileName = "KhataGlass_Backup_${TimeUtils.formatFileTimestamp()}.zip"
                                    exportBackupLauncher.launch(fileName)
                                },
                                modifier = Modifier.weight(1f)
                            )
                            GlassPrimaryButton(
                                text = stringResource(R.string.restore),
                                icon = GlassIcons.Restore,
                                containerColor = c.got,
                                enabled = !isBackingUp,
                                height = 46.dp,
                                onClick = {
                                    importBackupLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Offline Privacy Guarantee / About Card
            item(key = "about") {
                GlassCard(
                    shape = RoundedCornerShape(22.dp),
                    elevation = 0.dp,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SettingsIconBadge(GlassIcons.Info, c.inkSecondary, c.neutralBadge)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${stringResource(R.string.app_name)} v${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.titleMedium,
                                color = c.inkPrimary
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.privacy_promise),
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.inkTertiary
                            )
                        }
                    }
                }
            }
        }
    }

    if (showBookNameDialog) {
        var draft by remember { mutableStateOf(bookName) }
        AlertDialog(
            onDismissRequest = { showBookNameDialog = false },
            containerColor = if (c.isDark) Color(0xFF151E2E) else Color.White,
            title = { Text(stringResource(R.string.khata_book_name), color = c.inkPrimary) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.default_book_name)) },
                    shape = RoundedCornerShape(14.dp),
                    colors = glassTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    preferences.setBookName(draft)
                    showBookNameDialog = false
                }) {
                    Text(stringResource(R.string.save), color = c.accent, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBookNameDialog = false }) {
                    Text(stringResource(R.string.cancel), color = c.inkSecondary)
                }
            },
            shape = RoundedCornerShape(24.dp)
        )
    }

    val preview = pendingRestorePreview
    val restoreUri = pendingRestoreUri
    if (preview != null && restoreUri != null) {
        val statusText = if (preview.checksumValid) {
            stringResource(R.string.checksum_ok)
        } else {
            stringResource(R.string.checksum_warn)
        }
        ConfirmActionDialog(
            title = stringResource(R.string.restore_confirm_title),
            message = stringResource(
                R.string.restore_confirm_message,
                preview.partyCount,
                preview.transactionCount,
                preview.receiptCount,
                TimeUtils.formatDateTime(preview.createdAtMillis),
                statusText
            ),
            confirmText = stringResource(R.string.restore),
            destructive = true,
            onConfirm = {
                pendingRestorePreview = null
                pendingRestoreUri = null
                isBackingUp = true
                scope.launch {
                    backupManager.restoreBackup(restoreUri).onSuccess { restored ->
                        Toast.makeText(
                            context,
                            context.getString(
                                R.string.restore_success,
                                restored.partyCount,
                                restored.transactionCount
                            ),
                            Toast.LENGTH_LONG
                        ).show()
                    }.onFailure { err ->
                        Toast.makeText(
                            context,
                            err.localizedMessage ?: context.getString(R.string.restore_invalid),
                            Toast.LENGTH_LONG
                        ).show()
                    }
                    isBackingUp = false
                }
            },
            onDismiss = {
                pendingRestorePreview = null
                pendingRestoreUri = null
            }
        )
    }
}

@Composable
private fun SettingsIconBadge(icon: ImageVector, tint: Color, bg: Color) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(19.dp))
    }
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val c = KhataTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = c.inkSecondary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = c.inkPrimary)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = c.inkTertiary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = c.accent
            )
        )
    }
}
