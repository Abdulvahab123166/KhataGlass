package com.khataglass.offline.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khataglass.offline.R
import com.khataglass.offline.data.repository.SecurityManager
import com.khataglass.offline.ui.theme.AuroraBackground
import com.khataglass.offline.ui.theme.GlassIcons
import com.khataglass.offline.ui.theme.KhataTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class PinMode {
    UNLOCK,
    SETUP,
    VERIFY_TO_DISABLE
}

@Composable
fun LockScreen(
    mode: PinMode,
    securityManager: SecurityManager,
    biometricEnabled: Boolean,
    onSuccess: () -> Unit,
    onRequestBiometric: (() -> Unit)? = null,
    onCancel: (() -> Unit)? = null
) {
    val c = KhataTheme.colors
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var entered by remember { mutableStateOf("") }
    var firstPin by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var lockoutSeconds by remember { mutableIntStateOf(securityManager.remainingLockoutSeconds()) }
    val shakeOffset = remember { Animatable(0f) }

    val wrongMsg = stringResource(R.string.pin_wrong)
    val mismatchMsg = stringResource(R.string.pin_mismatch)
    val lockedMsgTemplate = stringResource(R.string.pin_locked_seconds)

    LaunchedEffect(lockoutSeconds) {
        if (lockoutSeconds > 0) {
            delay(1000L)
            lockoutSeconds = securityManager.remainingLockoutSeconds()
        }
    }

    LaunchedEffect(mode, biometricEnabled) {
        if (mode == PinMode.UNLOCK && biometricEnabled && lockoutSeconds == 0) {
            onRequestBiometric?.invoke()
        }
    }

    fun triggerError(msg: String) {
        errorMessage = msg
        entered = ""
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        scope.launch {
            listOf(-18f, 18f, -12f, 12f, -6f, 0f).forEach { target ->
                shakeOffset.animateTo(target, tween(45))
            }
        }
    }

    fun onDigit(digit: String) {
        if (lockoutSeconds > 0) return
        if (entered.length >= SecurityManager.PIN_LENGTH) return
        errorMessage = null
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        entered += digit

        if (entered.length == SecurityManager.PIN_LENGTH) {
            when (mode) {
                PinMode.UNLOCK, PinMode.VERIFY_TO_DISABLE -> {
                    when (val result = securityManager.verifyPin(entered)) {
                        is SecurityManager.PinVerifyResult.Success -> onSuccess()
                        is SecurityManager.PinVerifyResult.Wrong -> {
                            triggerError("$wrongMsg (${result.remainingAttempts})")
                        }
                        is SecurityManager.PinVerifyResult.LockedOut -> {
                            lockoutSeconds = result.secondsRemaining
                            triggerError(lockedMsgTemplate.format(result.secondsRemaining))
                        }
                    }
                }
                PinMode.SETUP -> {
                    val existing = firstPin
                    if (existing == null) {
                        firstPin = entered
                        entered = ""
                    } else if (existing == entered) {
                        securityManager.setPin(entered)
                        onSuccess()
                    } else {
                        firstPin = null
                        triggerError(mismatchMsg)
                    }
                }
            }
        }
    }

    AuroraBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 32.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Header
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 36.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(c.accentSoft)
                        .border(1.dp, c.accent.copy(alpha = 0.25f), RoundedCornerShape(20.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = GlassIcons.Lock,
                        contentDescription = null,
                        tint = c.accent,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    text = when {
                        mode == PinMode.SETUP && firstPin == null -> stringResource(R.string.pin_create_title)
                        mode == PinMode.SETUP && firstPin != null -> stringResource(R.string.pin_confirm_title)
                        mode == PinMode.VERIFY_TO_DISABLE -> stringResource(R.string.pin_disable_title)
                        else -> stringResource(R.string.pin_enter_title)
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    color = c.inkPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = when {
                        lockoutSeconds > 0 -> stringResource(R.string.pin_locked_seconds, lockoutSeconds)
                        errorMessage != null -> errorMessage!!
                        else -> stringResource(R.string.pin_subtitle)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (errorMessage != null || lockoutSeconds > 0) c.gave else c.inkTertiary,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(28.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    modifier = Modifier.offset { IntOffset(shakeOffset.value.roundToInt(), 0) }
                ) {
                    repeat(SecurityManager.PIN_LENGTH) { idx ->
                        val filled = idx < entered.length
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(if (filled) c.accent else c.glassSurface)
                                .border(
                                    1.5.dp,
                                    if (filled) c.accent else c.inkTertiary.copy(alpha = 0.45f),
                                    CircleShape
                                )
                        )
                    }
                }
            }

            // Apple-style frosted numpad
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9")
                )
                rows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                        row.forEach { digit ->
                            PinKeyButton(label = digit, onClick = { onDigit(digit) })
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (mode == PinMode.UNLOCK && biometricEnabled && onRequestBiometric != null) {
                        PinIconKey(
                            icon = GlassIcons.Fingerprint,
                            contentDescription = stringResource(R.string.biometric_unlock),
                            onClick = onRequestBiometric
                        )
                    } else {
                        Spacer(Modifier.size(72.dp))
                    }
                    PinKeyButton(label = "0", onClick = { onDigit("0") })
                    PinIconKey(
                        icon = GlassIcons.Backspace,
                        contentDescription = stringResource(R.string.backspace),
                        onClick = {
                            if (entered.isNotEmpty()) {
                                entered = entered.dropLast(1)
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                    )
                }

                if (onCancel != null) {
                    TextButton(onClick = onCancel) {
                        Text(stringResource(R.string.cancel), color = c.inkSecondary)
                    }
                } else {
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun PinKeyButton(label: String, onClick: () -> Unit) {
    val c = KhataTheme.colors
    Box(
        modifier = Modifier
            .size(72.dp)
            .clip(CircleShape)
            .background(c.glassSurface)
            .border(1.dp, c.glassBorderTop, CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 26.sp,
            fontWeight = FontWeight.Medium,
            color = c.inkPrimary
        )
    }
}

@Composable
private fun PinIconKey(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    val c = KhataTheme.colors
    Box(
        modifier = Modifier
            .size(72.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = c.inkPrimary,
            modifier = Modifier.size(26.dp)
        )
    }
}
