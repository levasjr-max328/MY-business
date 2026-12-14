package com.example.auth

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class BiometricOutcome {
    SUCCESS,
    USER_CANCELLED,
    FAILED,
    LOCKOUT,
    KEY_INVALIDATED,
    UNAVAILABLE
}

/**
 * Hardware-backed Android Keystore biometric binding.
 * Protects a random revocable app-unlock secret (NEVER the user's PIN) using an AES-256-GCM
 * key configured with setUserAuthenticationRequired(true) and
 * setInvalidatedByBiometricEnrollment(true).
 * Never logs PINs, tokens, phone numbers, or biometric results.
 */
object BiometricCryptoManager {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "biashara_biometric_unlock_key_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128

    private const val PREFS_NAME = "biashara_biometric_vault"
    private const val KEY_CIPHERTEXT = "unlock_secret_ct"
    private const val KEY_IV = "unlock_secret_iv"
    private const val KEY_BIO_FAILS = "bio_failed_attempts"

    const val MAX_BIOMETRIC_ATTEMPTS = 3

    /** Returns true only when strong biometric hardware exists AND at least one biometric is enrolled. */
    fun isBiometricAvailable(context: Context): Boolean {
        return try {
            val manager = BiometricManager.from(context)
            manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
                BiometricManager.BIOMETRIC_SUCCESS
        } catch (_: Throwable) {
            false
        }
    }

    /** Generates (or replaces) the biometric-bound Keystore key. */
    private fun generateBiometricKey(): SecretKey {
        deleteKeystoreKey()
        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val builder = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setUserAuthenticationRequired(true)
            .setInvalidatedByBiometricEnrollment(true)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
        }
        keyGenerator.init(builder.build())
        return keyGenerator.generateKey()
    }

    private fun getExistingKey(): SecretKey? {
        return try {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            ks.getKey(KEY_ALIAS, null) as? SecretKey
        } catch (_: Exception) {
            null
        }
    }

    private fun deleteKeystoreKey() {
        try {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (ks.containsAlias(KEY_ALIAS)) {
                ks.deleteEntry(KEY_ALIAS)
            }
        } catch (_: Exception) {
            // Safe ignore
        }
    }

    private fun vaultPrefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun hasStoredSecret(context: Context): Boolean {
        val prefs = vaultPrefs(context)
        return !prefs.getString(KEY_CIPHERTEXT, null).isNullOrBlank() &&
            !prefs.getString(KEY_IV, null).isNullOrBlank()
    }

    fun getBiometricFailedAttempts(context: Context): Int =
        vaultPrefs(context).getInt(KEY_BIO_FAILS, 0)

    fun resetBiometricFailedAttempts(context: Context) {
        vaultPrefs(context).edit().putInt(KEY_BIO_FAILS, 0).apply()
    }

    private fun recordBiometricFailedAttempt(context: Context): Int {
        val next = getBiometricFailedAttempts(context) + 1
        vaultPrefs(context).edit().putInt(KEY_BIO_FAILS, next).apply()
        return next
    }

    /** Clears stored encrypted unlock secret, deletes Keystore key, and disables biometric flag. */
    fun disableAndClear(context: Context) {
        deleteKeystoreKey()
        vaultPrefs(context).edit().clear().apply()
        PinSecurity.setBiometricEnabled(context, false)
    }

    /**
     * Enrolls biometric unlock by generating a fresh Keystore key and encrypting a random
     * revocable 32-byte unlock secret after successful biometric verification.
     */
    fun enrollWithPrompt(
        activity: FragmentActivity,
        isSwahili: Boolean,
        onResult: (BiometricOutcome, String?) -> Unit
    ) {
        if (!isBiometricAvailable(activity)) {
            onResult(BiometricOutcome.UNAVAILABLE, null)
            return
        }
        val cipher = try {
            val key = generateBiometricKey()
            Cipher.getInstance(TRANSFORMATION).apply {
                init(Cipher.ENCRYPT_MODE, key)
            }
        } catch (_: Exception) {
            disableAndClear(activity)
            onResult(
                BiometricOutcome.UNAVAILABLE,
                if (isSwahili) "Imeshindwa kuandaa alama ya kidole/uso." else "Unable to initialize biometric key."
            )
            return
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    try {
                        val encCipher = result.cryptoObject?.cipher ?: run {
                            disableAndClear(activity)
                            onResult(BiometricOutcome.FAILED, null)
                            return
                        }
                        val randomSecret = ByteArray(32).also { SecureRandom().nextBytes(it) }
                        val ciphertext = encCipher.doFinal(randomSecret)
                        val iv = encCipher.iv
                        vaultPrefs(activity).edit()
                            .putString(KEY_CIPHERTEXT, Base64.encodeToString(ciphertext, Base64.NO_WRAP))
                            .putString(KEY_IV, Base64.encodeToString(iv, Base64.NO_WRAP))
                            .putInt(KEY_BIO_FAILS, 0)
                            .apply()
                        PinSecurity.setBiometricEnabled(activity, true)
                        onResult(BiometricOutcome.SUCCESS, null)
                    } catch (_: Exception) {
                        disableAndClear(activity)
                        onResult(BiometricOutcome.FAILED, null)
                    }
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    when (errorCode) {
                        BiometricPrompt.ERROR_USER_CANCELED,
                        BiometricPrompt.ERROR_NEGATIVE_BUTTON,
                        BiometricPrompt.ERROR_CANCELED -> onResult(
                            BiometricOutcome.USER_CANCELLED,
                            if (isSwahili) "Umeghairi uthibitisho. Tumia PIN kuingia." else "Authentication cancelled. Use PIN to unlock."
                        )

                        BiometricPrompt.ERROR_LOCKOUT,
                        BiometricPrompt.ERROR_LOCKOUT_PERMANENT -> onResult(
                            BiometricOutcome.LOCKOUT,
                            if (isSwahili) "Alama ya kidole/uso imefungwa kwa muda. Tumia PIN kuingia." else "Biometrics locked out. Use PIN to unlock."
                        )

                        else -> onResult(BiometricOutcome.FAILED, errString.toString())
                    }
                }

                override fun onAuthenticationFailed() {
                    // Prompt stays open until error/cancel/success
                }
            }
        )

        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(if (isSwahili) "Washa alama ya kidole/uso" else "Enable Biometric Unlock")
            .setSubtitle(if (isSwahili) "Thibitisha ili kufungua Biashara Yangu kwa haraka" else "Verify to quickly unlock Biashara Yangu")
            .setNegativeButtonText(if (isSwahili) "Ghairi" else "Cancel")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .build()

        prompt.authenticate(info, BiometricPrompt.CryptoObject(cipher))
    }

    /**
     * Unlocks by decrypting the Keystore-bound random secret.
     * Automatically detects KeyPermanentlyInvalidatedException (e.g., new fingerprint added)
     * and wipes the biometric secret so the user must enter their PIN.
     */
    fun unlockWithPrompt(
        activity: FragmentActivity,
        isSwahili: Boolean,
        onResult: (BiometricOutcome, String?) -> Unit
    ) {
        if (!isBiometricAvailable(activity) || !PinSecurity.isBiometricEnabled(activity) || !hasStoredSecret(activity)) {
            onResult(BiometricOutcome.UNAVAILABLE, null)
            return
        }
        val prefs = vaultPrefs(activity)
        val ctB64 = prefs.getString(KEY_CIPHERTEXT, null)
        val ivB64 = prefs.getString(KEY_IV, null)
        if (ctB64.isNullOrBlank() || ivB64.isNullOrBlank()) {
            disableAndClear(activity)
            onResult(BiometricOutcome.UNAVAILABLE, null)
            return
        }

        val cipher = try {
            val key = getExistingKey() ?: run {
                disableAndClear(activity)
                onResult(
                    BiometricOutcome.KEY_INVALIDATED,
                    if (isSwahili) "Alama za kibaiolojia zimebadilishwa. Weka PIN kisha washa tena." else "Biometrics changed. Enter PIN and re-enable."
                )
                return
            }
            val iv = Base64.decode(ivB64, Base64.NO_WRAP)
            Cipher.getInstance(TRANSFORMATION).apply {
                init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            }
        } catch (_: KeyPermanentlyInvalidatedException) {
            disableAndClear(activity)
            onResult(
                BiometricOutcome.KEY_INVALIDATED,
                if (isSwahili) "Alama mpya ya kidole/uso imegunduliwa. Alama ya kidole imezimwa — weka PIN kuendelea." else "New biometric enrolled on this device. Biometric unlock disabled — enter PIN."
            )
            return
        } catch (_: Exception) {
            disableAndClear(activity)
            onResult(BiometricOutcome.UNAVAILABLE, null)
            return
        }

        val ciphertext = Base64.decode(ctB64, Base64.NO_WRAP)
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    try {
                        val decCipher = result.cryptoObject?.cipher ?: run {
                            onResult(BiometricOutcome.FAILED, null)
                            return
                        }
                        val decrypted = decCipher.doFinal(ciphertext)
                        if (decrypted.isNotEmpty()) {
                            resetBiometricFailedAttempts(activity)
                            onResult(BiometricOutcome.SUCCESS, null)
                        } else {
                            onResult(BiometricOutcome.FAILED, null)
                        }
                    } catch (_: KeyPermanentlyInvalidatedException) {
                        disableAndClear(activity)
                        onResult(
                            BiometricOutcome.KEY_INVALIDATED,
                            if (isSwahili) "Alama mpya ya kidole/uso imegunduliwa. Tumia PIN." else "Biometric key invalidated. Use PIN."
                        )
                    } catch (_: Exception) {
                        onResult(BiometricOutcome.FAILED, null)
                    }
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    when (errorCode) {
                        BiometricPrompt.ERROR_USER_CANCELED,
                        BiometricPrompt.ERROR_NEGATIVE_BUTTON,
                        BiometricPrompt.ERROR_CANCELED -> onResult(
                            BiometricOutcome.USER_CANCELLED,
                            if (isSwahili) "Umeghairi. Tafadhali weka PIN." else "Cancelled. Please enter your PIN."
                        )

                        BiometricPrompt.ERROR_LOCKOUT,
                        BiometricPrompt.ERROR_LOCKOUT_PERMANENT -> onResult(
                            BiometricOutcome.LOCKOUT,
                            if (isSwahili) "Alama ya kidole/uso imefungwa. Tumia PIN kuingia." else "Biometric locked out. Use PIN to unlock."
                        )

                        else -> {
                            val fails = recordBiometricFailedAttempt(activity)
                            val msg = if (fails >= MAX_BIOMETRIC_ATTEMPTS) {
                                if (isSwahili) "Majaribio 3 yameshindikana. Tumia PIN." else "3 failed attempts. Please use PIN."
                            } else {
                                if (isSwahili) "Imeshindwa kuthibitisha. Jaribu tena au tumia PIN." else "Verification failed. Try again or use PIN."
                            }
                            onResult(
                                if (fails >= MAX_BIOMETRIC_ATTEMPTS) BiometricOutcome.LOCKOUT else BiometricOutcome.FAILED,
                                msg
                            )
                        }
                    }
                }

                override fun onAuthenticationFailed() {
                    val fails = recordBiometricFailedAttempt(activity)
                    if (fails >= MAX_BIOMETRIC_ATTEMPTS) {
                        onResult(
                            BiometricOutcome.LOCKOUT,
                            if (isSwahili) "Majaribio 3 yameshindikana. Tumia PIN." else "3 failed attempts. Please use PIN."
                        )
                    }
                }
            }
        )

        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(if (isSwahili) "Fungua Biashara Yangu" else "Unlock Biashara Yangu")
            .setSubtitle(if (isSwahili) "Tumia alama ya kidole au uso" else "Use your fingerprint or face")
            .setNegativeButtonText(if (isSwahili) "Tumia PIN" else "Use PIN")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .build()

        prompt.authenticate(info, BiometricPrompt.CryptoObject(cipher))
    }
}
