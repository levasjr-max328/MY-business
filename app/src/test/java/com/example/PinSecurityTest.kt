package com.example

import com.example.auth.PinSecurity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PinSecurityTest {

    @Test
    fun normalizeTanzanianPhoneHandlesValidAndInvalidFormats() {
        assertEquals("255712345678", PinSecurity.normalizeTanzanianPhone("712345678"))
        assertEquals("255712345678", PinSecurity.normalizeTanzanianPhone("0712345678"))
        assertEquals("255712345678", PinSecurity.normalizeTanzanianPhone("255712345678"))
        assertNull(PinSecurity.normalizeTanzanianPhone("12345"))
        assertNull(PinSecurity.normalizeTanzanianPhone("71234567890"))
    }

    @Test
    fun phoneMapsToSyntheticEmail() {
        assertEquals(
            "255712345678@biasharayangu.app",
            PinSecurity.phoneToSyntheticEmail("255712345678")
        )
    }

    @Test
    fun weakPinRejectionWorks() {
        assertTrue(PinSecurity.isWeakPin("111111"))
        assertTrue(PinSecurity.isWeakPin("000000"))
        assertTrue(PinSecurity.isWeakPin("123456"))
        assertTrue(PinSecurity.isWeakPin("654321"))
        assertTrue(PinSecurity.isWeakPin("121212"))
        assertTrue(PinSecurity.isWeakPin("123123"))
        assertTrue(PinSecurity.isWeakPin("12345"))
        assertFalse(PinSecurity.isWeakPin("482917"))
        assertFalse(PinSecurity.isWeakPin("739204"))
    }

    @Test
    fun lockoutTimeFormattingWorks() {
        assertEquals("15:00", PinSecurity.formatRemainingTime(15L * 60L * 1000L))
        assertEquals("00:05", PinSecurity.formatRemainingTime(5000L))
        assertEquals("00:00", PinSecurity.formatRemainingTime(0L))
    }

    @Test
    fun escalatingLockoutDurationsDoubleEachCycle() {
        val m = 60L * 1000L
        assertEquals(15L * m, PinSecurity.computeLockoutDurationMs(1))
        assertEquals(30L * m, PinSecurity.computeLockoutDurationMs(2))
        assertEquals(60L * m, PinSecurity.computeLockoutDurationMs(3))
        assertEquals(120L * m, PinSecurity.computeLockoutDurationMs(4))
        assertTrue(PinSecurity.computeLockoutDurationMs(20) <= 24L * 60L * m)
    }

    @Test
    fun biometricMaxAttemptsIsThree() {
        assertEquals(3, com.example.auth.BiometricCryptoManager.MAX_BIOMETRIC_ATTEMPTS)
    }

    @Test
    fun passwordStrengthEvaluatesCorrectly() {
        assertEquals(com.example.auth.PasswordStrength.TOO_SHORT, com.example.auth.evaluatePasswordStrength("abc123"))
        assertEquals(com.example.auth.PasswordStrength.WEAK, com.example.auth.evaluatePasswordStrength("abcdefgh"))
        assertEquals(com.example.auth.PasswordStrength.FAIR, com.example.auth.evaluatePasswordStrength("Abcdef12"))
        assertEquals(com.example.auth.PasswordStrength.STRONG, com.example.auth.evaluatePasswordStrength("Biashara@2026!"))
    }

    @Test
    fun emailValidationWorks() {
        assertTrue(PinSecurity.isValidEmail("owner@biashara.co.tz"))
        assertFalse(PinSecurity.isValidEmail("not-an-email"))
        assertFalse(PinSecurity.isValidEmail("a@b"))
        assertFalse(PinSecurity.isValidEmail("a b@c.com"))
    }
}
