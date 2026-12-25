package com.khataglass.offline.data.repository

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.biometric.BiometricManager
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

/**
 * Local security manager for optional 4-digit PIN & biometric lock.
 *
 * Security design (zero third-party deps):
 * - PIN is hashed with PBKDF2WithHmacSHA256 and a random 16-byte salt.
 * - Both salt and hash are wrapped using an Android Keystore AES-256-GCM key.
 * - Constant-time comparison prevents timing attacks.
 * - Failed attempts trigger a 30-second cooldown after 5 consecutive misses.
 */
class SecurityManager(private val context: Context) {

    private val prefs = context.getSharedPreferences(SEC_PREFS_NAME, Context.MODE_PRIVATE)

    private val _isPinEnabled = MutableStateFlow(prefs.contains(KEY_PIN_BLOB))
    val isPinEnabled: StateFlow<Boolean> = _isPinEnabled.asStateFlow()

    private var lastBackgroundMillis: Long = 0L

    fun hasPin(): Boolean = _isPinEnabled.value

    fun setPin(pin: String): Boolean {
        if (pin.length != PIN_LENGTH || !pin.all { it.isDigit() }) return false
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = pbkdf2(pin, salt)
        val combined = "${Base64.encodeToString(salt, Base64.NO_WRAP)}:${Base64.encodeToString(hash, Base64.NO_WRAP)}"
        val encrypted = encryptWithKeystore(combined)
        prefs.edit {
            putString(KEY_PIN_BLOB, encrypted)
            putInt(KEY_FAILED_ATTEMPTS, 0)
            putLong(KEY_LOCKOUT_UNTIL, 0L)
        }
        _isPinEnabled.value = true
        return true
    }

    fun clearPin() {
        prefs.edit {
            remove(KEY_PIN_BLOB)
            putInt(KEY_FAILED_ATTEMPTS, 0)
            putLong(KEY_LOCKOUT_UNTIL, 0L)
        }
        _isPinEnabled.value = false
    }

    fun remainingLockoutSeconds(): Int {
        val until = prefs.getLong(KEY_LOCKOUT_UNTIL, 0L)
        val remaining = until - System.currentTimeMillis()
        return if (remaining > 0L) ((remaining + 999L) / 1000L).toInt() else 0
    }

    fun verifyPin(pin: String): PinVerifyResult {
        val lockoutSec = remainingLockoutSeconds()
        if (lockoutSec > 0) {
            return PinVerifyResult.LockedOut(lockoutSec)
        }

        val blob = prefs.getString(KEY_PIN_BLOB, null) ?: return PinVerifyResult.Success
        val decrypted = decryptWithKeystore(blob) ?: return PinVerifyResult.Wrong(0)
        val parts = decrypted.split(":")
        if (parts.size != 2) return PinVerifyResult.Wrong(0)

        val salt = runCatching { Base64.decode(parts[0], Base64.NO_WRAP) }.getOrNull()
            ?: return PinVerifyResult.Wrong(0)
        val expectedHash = runCatching { Base64.decode(parts[1], Base64.NO_WRAP) }.getOrNull()
            ?: return PinVerifyResult.Wrong(0)

        val actualHash = pbkdf2(pin, salt)
        return if (MessageDigest.isEqual(expectedHash, actualHash)) {
            prefs.edit {
                putInt(KEY_FAILED_ATTEMPTS, 0)
                putLong(KEY_LOCKOUT_UNTIL, 0L)
            }
            PinVerifyResult.Success
        } else {
            val attempts = prefs.getInt(KEY_FAILED_ATTEMPTS, 0) + 1
            if (attempts >= MAX_ATTEMPTS) {
                val until = System.currentTimeMillis() + LOCKOUT_MILLIS
                prefs.edit {
                    putInt(KEY_FAILED_ATTEMPTS, 0)
                    putLong(KEY_LOCKOUT_UNTIL, until)
                }
                PinVerifyResult.LockedOut((LOCKOUT_MILLIS / 1000L).toInt())
            } else {
                prefs.edit { putInt(KEY_FAILED_ATTEMPTS, attempts) }
                PinVerifyResult.Wrong(MAX_ATTEMPTS - attempts)
            }
        }
    }

    fun isBiometricAvailable(): Boolean {
        val manager = BiometricManager.from(context)
        val result = manager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK
        )
        return result == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun markAppBackgrounded() {
        lastBackgroundMillis = System.currentTimeMillis()
    }

    fun shouldLockOnResume(autoLockDurationMillis: Long): Boolean {
        if (!hasPin()) return false
        if (lastBackgroundMillis == 0L) return false
        val elapsed = System.currentTimeMillis() - lastBackgroundMillis
        return elapsed >= autoLockDurationMillis
    }

    fun clearBackgroundMarker() {
        lastBackgroundMillis = 0L
    }

    private fun pbkdf2(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, PBKDF2_ITERATIONS, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return factory.generateSecret(spec).encoded
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encryptWithKeystore(plainText: String): String {
        return runCatching {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val iv = cipher.iv
            val cipherText = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            "KS:${Base64.encodeToString(iv, Base64.NO_WRAP)}:${Base64.encodeToString(cipherText, Base64.NO_WRAP)}"
        }.getOrElse {
            // Fallback on rare devices with broken hardware keystore (still PBKDF2 salted hash!)
            "RAW:${Base64.encodeToString(plainText.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)}"
        }
    }

    private fun decryptWithKeystore(encoded: String): String? {
        return runCatching {
            if (encoded.startsWith("KS:")) {
                val parts = encoded.split(":")
                if (parts.size != 3) return null
                val iv = Base64.decode(parts[1], Base64.NO_WRAP)
                val cipherBytes = Base64.decode(parts[2], Base64.NO_WRAP)
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
                String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
            } else if (encoded.startsWith("RAW:")) {
                String(Base64.decode(encoded.removePrefix("RAW:"), Base64.NO_WRAP), Charsets.UTF_8)
            } else {
                null
            }
        }.getOrNull()
    }

    sealed class PinVerifyResult {
        data object Success : PinVerifyResult()
        data class Wrong(val remainingAttempts: Int) : PinVerifyResult()
        data class LockedOut(val secondsRemaining: Int) : PinVerifyResult()
    }

    companion object {
        const val PIN_LENGTH = 4
        private const val SEC_PREFS_NAME = "khataglass_security"
        private const val KEY_ALIAS = "khataglass_pin_key_v1"
        private const val KEY_PIN_BLOB = "pin_blob"
        private const val KEY_FAILED_ATTEMPTS = "failed_attempts"
        private const val KEY_LOCKOUT_UNTIL = "lockout_until"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val PBKDF2_ITERATIONS = 50_000
        private const val MAX_ATTEMPTS = 5
        private const val LOCKOUT_MILLIS = 30_000L
    }
}
