package com.example.auth

import android.content.Context
import android.content.SharedPreferences

/**
 * Pure-Kotlin security helpers for phone normalization, weak 6-digit PIN rejection,
 * synthetic email mapping, and persistent 5-attempt / 15-minute lockout state.
 * Never logs raw PINs, tokens, or full phone numbers.
 */
object PinSecurity {
    const val PIN_LENGTH = 6
    const val MAX_ATTEMPTS = 5
    const val LOCKOUT_DURATION_MS = 15L * 60L * 1000L // 15 minutes
    const val DEFAULT_AUTO_LOCK_MINUTES = 2

    private const val PREFS_NAME = "biashara_auth_prefs"
    private const val KEY_PHONE = "remembered_phone"
    private const val KEY_FULL_NAME = "display_name"
    private const val KEY_RECOVERY_EMAIL = "recovery_email"
    private const val KEY_FAILED_ATTEMPTS = "failed_attempts"
    private const val KEY_LOCKOUT_UNTIL = "lockout_until_ms"
    private const val KEY_LOCKOUT_CYCLE = "lockout_cycle"
    private const val KEY_BIOMETRIC_ENABLED = "biometric_enabled"
    private const val KEY_AUTO_LOCK_MINUTES = "auto_lock_minutes"
    private const val KEY_OFFERED_BIOMETRIC = "offered_biometric"

    /** Escalates lockout duration on repeated lockout cycles: 15m -> 30m -> 60m -> 120m (max 24h). */
    fun computeLockoutDurationMs(lockoutCycle: Int): Long {
        val multiplier = 1L shl (lockoutCycle - 1).coerceIn(0, 6)
        return (LOCKOUT_DURATION_MS * multiplier).coerceAtMost(24L * 60L * 60L * 1000L)
    }

    /**
     * Normalizes a 9-digit local Tanzanian subscriber number (or full 255/0-prefixed string)
     * into the canonical 12-digit form `255XXXXXXXXX`, or null if invalid.
     */
    fun normalizeTanzanianPhone(raw: String, prefix: String = "+255"): String? {
        val digits = raw.filter(Char::isDigit)
        val cleanPrefix = prefix.filter(Char::isDigit)
        val local9 = when {
            digits.length == 9 -> digits
            digits.length == 10 && digits.startsWith("0") -> digits.drop(1)
            digits.length == 12 && digits.startsWith("255") -> digits.drop(3)
            else -> return null
        }
        if (local9.length != 9) return null
        return "$cleanPrefix$local9"
    }

    /** Maps normalized phone number `255712345678` -> `255712345678@biasharayangu.app`. */
    fun phoneToSyntheticEmail(normalizedPhone: String): String =
        "${normalizedPhone.filter(Char::isDigit)}@biasharayangu.app"

    /** Returns true if a 6-digit PIN is considered weak (all same, repeated pairs, sequential). */
    fun isWeakPin(pin: String): Boolean {
        if (pin.length != PIN_LENGTH || !pin.all(Char::isDigit)) return true
        // All identical digits (e.g. 111111, 000000)
        if (pin.toSet().size == 1) return true
        // Repeated 2-digit or 3-digit blocks (e.g. 121212, 123123)
        if (pin.substring(0, 2).repeat(3) == pin) return true
        if (pin.substring(0, 3).repeat(2) == pin) return true
        // Strictly ascending or descending sequence (e.g. 123456, 654321, 345678)
        val asc = (0 until PIN_LENGTH - 1).all { (pin[it + 1] - pin[it]) == 1 }
        val desc = (0 until PIN_LENGTH - 1).all { (pin[it] - pin[it + 1]) == 1 }
        if (asc || desc) return true
        // Common blacklist
        val weakList = setOf("012345", "123456", "234567", "345678", "456789", "987654", "654321", "112233", "001122")
        return pin in weakList
    }

    fun isValidEmail(email: String): Boolean {
        val trimmed = email.trim()
        return trimmed.contains("@") && trimmed.contains(".") && !trimmed.contains(" ") && trimmed.length >= 6
    }

    /** Formats remaining lockout milliseconds as e.g. `14:32`. */
    fun formatRemainingTime(remainingMs: Long): String {
        val totalSec = (remainingMs.coerceAtLeast(0L) + 999L) / 1000L
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        return String.format("%02d:%02d", mins, secs)
    }

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveUserProfile(context: Context, normalizedPhone: String, fullName: String, recoveryEmail: String?) {
        prefs(context).edit()
            .putString(KEY_PHONE, normalizedPhone)
            .putString(KEY_FULL_NAME, fullName.trim())
            .apply {
                if (!recoveryEmail.isNullOrBlank()) putString(KEY_RECOVERY_EMAIL, recoveryEmail.trim())
            }
            .apply()
    }

    fun saveRememberedPhone(context: Context, normalizedPhone: String) {
        prefs(context).edit().putString(KEY_PHONE, normalizedPhone).apply()
    }

    fun getRememberedPhone(context: Context): String =
        prefs(context).getString(KEY_PHONE, "") ?: ""

    fun getDisplayName(context: Context): String =
        prefs(context).getString(KEY_FULL_NAME, "") ?: ""

    fun getRecoveryEmail(context: Context): String =
        prefs(context).getString(KEY_RECOVERY_EMAIL, "") ?: ""

    fun saveRecoveryEmail(context: Context, email: String) {
        prefs(context).edit().putString(KEY_RECOVERY_EMAIL, email.trim()).apply()
    }

    fun getRemainingLockoutMs(context: Context, nowMs: Long = System.currentTimeMillis()): Long {
        val until = prefs(context).getLong(KEY_LOCKOUT_UNTIL, 0L)
        return (until - nowMs).coerceAtLeast(0L)
    }

    fun getFailedAttempts(context: Context): Int =
        prefs(context).getInt(KEY_FAILED_ATTEMPTS, 0)

    /** Records a failed PIN attempt and returns escalating lockout ms if locked out, else 0. */
    fun recordFailedAttempt(context: Context, nowMs: Long = System.currentTimeMillis()): Long {
        val prefs = prefs(context)
        val next = getFailedAttempts(context) + 1
        val editor = prefs.edit()
        return if (next >= MAX_ATTEMPTS) {
            val cycle = prefs.getInt(KEY_LOCKOUT_CYCLE, 0) + 1
            val durationMs = computeLockoutDurationMs(cycle)
            val until = nowMs + durationMs
            editor
                .putInt(KEY_FAILED_ATTEMPTS, 0)
                .putInt(KEY_LOCKOUT_CYCLE, cycle)
                .putLong(KEY_LOCKOUT_UNTIL, until)
                .apply()
            durationMs
        } else {
            editor.putInt(KEY_FAILED_ATTEMPTS, next).apply()
            0L
        }
    }

    fun getLockoutCycle(context: Context): Int =
        prefs(context).getInt(KEY_LOCKOUT_CYCLE, 0)

    fun clearLockout(context: Context) {
        prefs(context).edit()
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putInt(KEY_LOCKOUT_CYCLE, 0)
            .putLong(KEY_LOCKOUT_UNTIL, 0L)
            .apply()
    }

    fun isBiometricEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_BIOMETRIC_ENABLED, false)

    fun setBiometricEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit()
            .putBoolean(KEY_BIOMETRIC_ENABLED, enabled)
            .putBoolean(KEY_OFFERED_BIOMETRIC, true)
            .apply()
    }

    fun hasOfferedBiometric(context: Context): Boolean =
        prefs(context).getBoolean(KEY_OFFERED_BIOMETRIC, false)

    fun markOfferedBiometric(context: Context) {
        prefs(context).edit().putBoolean(KEY_OFFERED_BIOMETRIC, true).apply()
    }

    fun getAutoLockMinutes(context: Context): Int =
        prefs(context).getInt(KEY_AUTO_LOCK_MINUTES, DEFAULT_AUTO_LOCK_MINUTES)

    fun setAutoLockMinutes(context: Context, minutes: Int) {
        prefs(context).edit().putInt(KEY_AUTO_LOCK_MINUTES, minutes.coerceIn(0, 60)).apply()
    }

    fun clearSessionPrefsOnDelete(context: Context) {
        prefs(context).edit().clear().apply()
    }
}
