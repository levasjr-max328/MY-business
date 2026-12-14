package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.example.auth.BiometricCryptoManager
import com.example.auth.BiometricOutcome
import com.example.auth.PinSecurity
import com.example.data.BiasharaStrings
import com.example.ui.components.PinDotsRow
import com.example.ui.components.PinNumericKeypad
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LossRed
import com.example.ui.theme.OceanSecondary
import kotlinx.coroutines.delay

@Composable
fun PinLockScreen(
    strings: BiasharaStrings,
    onVerifyPin: (String) -> Boolean,
    onBiometricUnlocked: () -> Unit = {}
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val isSw = strings.isSwahili

    var digits by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var lockoutRemainingMs by remember { mutableLongStateOf(PinSecurity.getRemainingLockoutMs(context)) }
    var biometricLockedOrInvalidated by remember { mutableStateOf(false) }
    var didAutoPrompt by remember { mutableStateOf(false) }

    val canUseBiometric = remember(biometricLockedOrInvalidated) {
        !biometricLockedOrInvalidated &&
            BiometricCryptoManager.isBiometricAvailable(context) &&
            PinSecurity.isBiometricEnabled(context) &&
            BiometricCryptoManager.hasStoredSecret(context)
    }

    fun triggerBiometric() {
        val act = activity ?: return
        if (!canUseBiometric) return
        BiometricCryptoManager.unlockWithPrompt(
            activity = act,
            isSwahili = isSw
        ) { outcome, msg ->
            when (outcome) {
                BiometricOutcome.SUCCESS -> onBiometricUnlocked()
                BiometricOutcome.KEY_INVALIDATED -> {
                    biometricLockedOrInvalidated = true
                    statusMessage = msg
                    isError = true
                }
                BiometricOutcome.LOCKOUT -> {
                    biometricLockedOrInvalidated = true
                    statusMessage = msg
                    isError = true
                }
                BiometricOutcome.USER_CANCELLED -> {
                    statusMessage = msg
                    isError = false
                }
                BiometricOutcome.FAILED -> {
                    statusMessage = msg
                    isError = true
                }
                BiometricOutcome.UNAVAILABLE -> {
                    biometricLockedOrInvalidated = true
                }
            }
        }
    }

    LaunchedEffect(canUseBiometric) {
        if (canUseBiometric && !didAutoPrompt && lockoutRemainingMs <= 0L) {
            didAutoPrompt = true
            delay(180L)
            triggerBiometric()
        }
    }

    LaunchedEffect(lockoutRemainingMs > 0L) {
        while (lockoutRemainingMs > 0L) {
            delay(1000L)
            lockoutRemainingMs = PinSecurity.getRemainingLockoutMs(context)
        }
    }

    fun pushDigit(d: String) {
        if (lockoutRemainingMs > 0L || digits.length >= PinSecurity.PIN_LENGTH) return
        isError = false
        statusMessage = null
        val next = digits + d
        digits = next
        if (next.length == PinSecurity.PIN_LENGTH) {
            if (onVerifyPin(next)) {
                PinSecurity.clearLockout(context)
            } else {
                isError = true
                digits = ""
                val lockMs = PinSecurity.recordFailedAttempt(context)
                if (lockMs > 0L) {
                    lockoutRemainingMs = lockMs
                    statusMessage = if (isSw)
                        "Umekosea PIN mara 5. Imefungwa kwa ${PinSecurity.formatRemainingTime(lockMs)}."
                    else
                        "5 wrong attempts. Locked for ${PinSecurity.formatRemainingTime(lockMs)}."
                } else {
                    val left = PinSecurity.MAX_ATTEMPTS - PinSecurity.getFailedAttempts(context)
                    statusMessage = if (isSw) "PIN si sahihi. Majaribio yaliyobaki: $left." else "Wrong PIN. Attempts left: $left."
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(24.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(EmeraldPrimary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = strings.pinLock,
                    tint = EmeraldPrimary,
                    modifier = Modifier.size(30.dp)
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(strings.pinLock, style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(6.dp))
            Text(
                text = when {
                    lockoutRemainingMs > 0L -> if (isSw)
                        "Imefungwa. Subiri ${PinSecurity.formatRemainingTime(lockoutRemainingMs)}"
                    else
                        "Locked. Wait ${PinSecurity.formatRemainingTime(lockoutRemainingMs)}"
                    statusMessage != null -> statusMessage ?: strings.enterPin
                    isError -> strings.wrongPin
                    else -> strings.enterPin
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (isError || lockoutRemainingMs > 0L) LossRed else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(24.dp))

            PinDotsRow(length = digits.length, isError = isError || lockoutRemainingMs > 0L)

            Spacer(Modifier.height(30.dp))

            PinNumericKeypad(
                enabled = lockoutRemainingMs <= 0L,
                onDigit = ::pushDigit,
                onBackspace = { if (digits.isNotEmpty()) digits = digits.dropLast(1) },
                leadingAction = if (canUseBiometric && lockoutRemainingMs <= 0L) {
                    {
                        Surface(
                            shape = CircleShape,
                            color = EmeraldPrimary.copy(alpha = 0.12f),
                            modifier = Modifier.size(66.dp)
                        ) {
                            IconButton(
                                onClick = ::triggerBiometric,
                                modifier = Modifier.testTag("biometric_unlock_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Fingerprint,
                                    contentDescription = if (isSw) "Alama ya kidole au uso" else "Biometric unlock",
                                    tint = EmeraldPrimary,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                    }
                } else null
            )

            Spacer(Modifier.height(12.dp))
            TextButton(
                onClick = { statusMessage = null; isError = false },
                modifier = Modifier.testTag("use_pin_fallback_button")
            ) {
                Text(
                    text = if (isSw) "Tumia PIN" else "Use PIN",
                    color = OceanSecondary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
