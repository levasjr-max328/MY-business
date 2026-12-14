package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.auth.PasswordStrength
import com.example.auth.PinSecurity
import com.example.auth.evaluatePasswordStrength
import com.example.auth.sendPasswordResetEmail
import com.example.auth.signInWithEmail
import com.example.auth.signInWithGoogleInteractive
import com.example.auth.signUpWithEmailAndVerify
import com.example.data.AppLanguage
import com.example.data.stringsFor
import com.example.ui.theme.EmeraldLight
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LossRed
import com.example.ui.theme.OceanSecondary
import com.example.ui.theme.WarningAmber

private enum class AuthMode {
    WELCOME, SIGN_IN, SIGN_UP, SIGN_UP_SUCCESS
}

@Composable
fun AuthScreen(
    language: AppLanguage,
    onToggleLanguage: () -> Unit,
    onAuthSuccess: (initialBusinessName: String?) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val strings = remember(language) { stringsFor(language) }
    val isSw = strings.isSwahili

    var mode by remember { mutableStateOf(AuthMode.WELCOME) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showForgotDialog by remember { mutableStateOf(false) }
    var forgotMessage by remember { mutableStateOf<String?>(null) }

    // Sign In fields
    var signInEmail by remember { mutableStateOf("") }
    var signInPassword by remember { mutableStateOf("") }
    var showSignInPassword by remember { mutableStateOf(false) }

    // Sign Up fields
    var fullName by remember { mutableStateOf("") }
    var businessName by remember { mutableStateOf("") }
    var signUpEmail by remember { mutableStateOf("") }
    var signUpPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showSignUpPassword by remember { mutableStateOf(false) }

    // Never auto-sign-in on startup! Always show Welcome/Sign-in manually.

    if (mode == AuthMode.SIGN_IN || mode == AuthMode.SIGN_UP) {
        BackHandler {
            errorMsg = null
            mode = AuthMode.WELCOME
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(EmeraldPrimary, Color(0xFF0A4D48), OceanSecondary)
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .widthIn(max = 480.dp)
                .align(Alignment.TopCenter),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar: back button (when in Sign In / Sign Up) + language toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (mode == AuthMode.SIGN_IN || mode == AuthMode.SIGN_UP) {
                    IconButton(onClick = { errorMsg = null; mode = AuthMode.WELCOME }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                } else {
                    Spacer(Modifier.size(48.dp))
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White.copy(alpha = 0.16f)
                ) {
                    TextButton(
                        onClick = onToggleLanguage,
                        modifier = Modifier.testTag("auth_language_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Language,
                            contentDescription = strings.language,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (language == AppLanguage.SW) "EN" else "SW",
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            when (mode) {
                AuthMode.WELCOME -> {
                    Spacer(Modifier.height(20.dp))
                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .background(EmeraldPrimary),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_biashara_icon_1797115793467),
                            contentDescription = strings.appName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = strings.appName,
                        style = MaterialTheme.typography.displaySmall,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = strings.tagline,
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White.copy(alpha = 0.88f),
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(28.dp))

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(26.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 4.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            TrustRow(
                                icon = Icons.Rounded.Lock,
                                title = if (isSw) "Akaunti Salama & PIN/Biometric" else "Secure Account & PIN/Biometric",
                                subtitle = if (isSw) "Unachagua akaunti yako mwenyewe — hakuna kuingia otomatiki" else "You choose your own account — no automatic sign-in"
                            )
                            TrustRow(
                                icon = Icons.Rounded.AccountBalanceWallet,
                                title = if (isSw) "Mapato, Gharama & Faida (TZS)" else "Income, Expenses & Profit (TZS)",
                                subtitle = if (isSw) "Mtaji, mali, madeni na malipo ya kiotomatiki" else "Capital, stock, debts & automatic payments"
                            )
                            TrustRow(
                                icon = Icons.Rounded.CloudDone,
                                title = if (isSw) "Salama na Inafanya Kazi Offline" else "Secure & Offline-Ready",
                                subtitle = if (isSw) "Data zinasawazishwa mtandao ukirudi" else "Syncs automatically when online"
                            )

                            Spacer(Modifier.height(6.dp))

                            Button(
                                onClick = { errorMsg = null; mode = AuthMode.SIGN_IN },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("welcome_sign_in_button"),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldPrimary,
                                    contentColor = Color.White
                                )
                            ) {
                                Text(
                                    text = if (isSw) "Ingia" else "Sign In",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            OutlinedButton(
                                onClick = { errorMsg = null; mode = AuthMode.SIGN_UP },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("welcome_sign_up_button"),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Text(
                                    text = if (isSw) "Jisajili" else "Sign Up",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = EmeraldPrimary
                                )
                            }
                        }
                    }
                }

                AuthMode.SIGN_IN -> {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (isSw) "Ingia" else "Sign In",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isSw) "Tumia barua pepe na nenosiri lako au Google" else "Use your email and password or Google",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.85f),
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(18.dp))

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(26.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 4.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            ErrorBanner(errorMsg)

                            OutlinedTextField(
                                value = signInEmail,
                                onValueChange = { signInEmail = it; errorMsg = null },
                                label = { Text(if (isSw) "Barua pepe" else "Email") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                modifier = Modifier.fillMaxWidth().testTag("sign_in_email_input")
                            )

                            OutlinedTextField(
                                value = signInPassword,
                                onValueChange = { signInPassword = it; errorMsg = null },
                                label = { Text(if (isSw) "Nenosiri" else "Password") },
                                singleLine = true,
                                visualTransformation = if (showSignInPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                trailingIcon = {
                                    IconButton(onClick = { showSignInPassword = !showSignInPassword }) {
                                        Icon(
                                            imageVector = if (showSignInPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = if (showSignInPassword) "Hide password" else "Show password"
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().testTag("sign_in_password_input")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(
                                    onClick = { forgotMessage = null; showForgotDialog = true },
                                    modifier = Modifier.testTag("forgot_password_button")
                                ) {
                                    Text(
                                        text = if (isSw) "Umesahau nenosiri?" else "Forgot password?",
                                        color = OceanSecondary,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    errorMsg = null
                                    isLoading = true
                                    signInWithEmail(
                                        context = context,
                                        email = signInEmail,
                                        password = signInPassword,
                                        isSwahili = isSw,
                                        scope = scope,
                                        onSuccess = {
                                            isLoading = false
                                            onAuthSuccess(null)
                                        },
                                        onError = { msg ->
                                            isLoading = false
                                            errorMsg = msg
                                        }
                                    )
                                },
                                enabled = !isLoading,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("email_sign_in_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                                } else {
                                    Text(
                                        text = if (isSw) "Ingia" else "Sign In",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                HorizontalDivider(modifier = Modifier.weight(1f))
                                Text(
                                    text = if (isSw) "au" else "or",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                HorizontalDivider(modifier = Modifier.weight(1f))
                            }

                            OutlinedButton(
                                onClick = {
                                    errorMsg = null
                                    isLoading = true
                                    signInWithGoogleInteractive(
                                        context = context,
                                        isSwahili = isSw,
                                        scope = scope,
                                        onSuccess = {
                                            isLoading = false
                                            onAuthSuccess(null)
                                        },
                                        onCancelled = { isLoading = false },
                                        onError = { msg ->
                                            isLoading = false
                                            errorMsg = msg
                                        }
                                    )
                                },
                                enabled = !isLoading,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("google_sign_in_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(
                                    text = if (isSw) "Endelea na Google" else "Continue with Google",
                                    fontWeight = FontWeight.SemiBold,
                                    color = EmeraldPrimary
                                )
                            }

                            TextButton(
                                onClick = { errorMsg = null; mode = AuthMode.SIGN_UP },
                                modifier = Modifier.testTag("go_to_sign_up_link")
                            ) {
                                Text(
                                    text = if (isSw) "Huna akaunti? Jisajili" else "Don't have an account? Sign Up",
                                    color = OceanSecondary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                AuthMode.SIGN_UP -> {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (isSw) "Jisajili" else "Sign Up",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isSw) "Fungua akaunti ya biashara yako" else "Create your business account",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                    Spacer(Modifier.height(16.dp))

                    val strength = evaluatePasswordStrength(signUpPassword)
                    val strengthProgress = when (strength) {
                        PasswordStrength.TOO_SHORT -> 0.2f
                        PasswordStrength.WEAK -> 0.4f
                        PasswordStrength.FAIR -> 0.7f
                        PasswordStrength.STRONG -> 1f
                    }
                    val strengthColor = when (strength) {
                        PasswordStrength.TOO_SHORT -> LossRed
                        PasswordStrength.WEAK -> WarningAmber
                        PasswordStrength.FAIR -> OceanSecondary
                        PasswordStrength.STRONG -> EmeraldPrimary
                    }
                    val strengthLabel = when (strength) {
                        PasswordStrength.TOO_SHORT -> if (isSw) "Angalau herufi 8" else "Minimum 8 characters"
                        PasswordStrength.WEAK -> if (isSw) "Dhaifu — ongeza namba au alama" else "Weak — add numbers or symbols"
                        PasswordStrength.FAIR -> if (isSw) "Wastani" else "Fair"
                        PasswordStrength.STRONG -> if (isSw) "Imara" else "Strong"
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(26.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 4.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            ErrorBanner(errorMsg)
                            if (errorMsg?.contains("tayari inatumika", ignoreCase = true) == true ||
                                errorMsg?.contains("already in use", ignoreCase = true) == true
                            ) {
                                TextButton(
                                    onClick = {
                                        signInEmail = signUpEmail.trim()
                                        errorMsg = null
                                        mode = AuthMode.SIGN_IN
                                    },
                                    modifier = Modifier.testTag("switch_to_signin_existing_email")
                                ) {
                                    Text(
                                        text = if (isSw) "Tumia barua pepe hii Kuingia →" else "Sign in with this email →",
                                        color = OceanSecondary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = fullName,
                                onValueChange = { fullName = it; errorMsg = null },
                                label = { Text(if (isSw) "Jina kamili" else "Full name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("signup_full_name")
                            )

                            OutlinedTextField(
                                value = businessName,
                                onValueChange = { businessName = it; errorMsg = null },
                                label = { Text(strings.businessName) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("signup_business_name")
                            )

                            OutlinedTextField(
                                value = signUpEmail,
                                onValueChange = { signUpEmail = it; errorMsg = null },
                                label = { Text(if (isSw) "Barua pepe" else "Email") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                modifier = Modifier.fillMaxWidth().testTag("signup_email_input")
                            )

                            OutlinedTextField(
                                value = signUpPassword,
                                onValueChange = { signUpPassword = it; errorMsg = null },
                                label = { Text(if (isSw) "Nenosiri (angalau herufi 8)" else "Password (min 8 chars)") },
                                singleLine = true,
                                visualTransformation = if (showSignUpPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                trailingIcon = {
                                    IconButton(onClick = { showSignUpPassword = !showSignUpPassword }) {
                                        Icon(
                                            imageVector = if (showSignUpPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = if (showSignUpPassword) "Hide password" else "Show password"
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().testTag("signup_password_input")
                            )

                            if (signUpPassword.isNotEmpty()) {
                                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    LinearProgressIndicator(
                                        progress = { strengthProgress },
                                        color = strengthColor,
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
                                    )
                                    Text(
                                        text = strengthLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = strengthColor
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = confirmPassword,
                                onValueChange = { confirmPassword = it; errorMsg = null },
                                label = { Text(if (isSw) "Thibitisha nenosiri" else "Confirm password") },
                                singleLine = true,
                                visualTransformation = if (showSignUpPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                modifier = Modifier.fillMaxWidth().testTag("signup_confirm_password_input")
                            )

                            Button(
                                onClick = {
                                    when {
                                        fullName.trim().length < 2 || businessName.trim().length < 2 ->
                                            errorMsg = if (isSw) "Jaza jina kamili na jina la biashara." else "Enter full name and business name."
                                        !PinSecurity.isValidEmail(signUpEmail) ->
                                            errorMsg = if (isSw) "Barua pepe si sahihi." else "Invalid email address."
                                        signUpPassword.length < 8 ->
                                            errorMsg = if (isSw) "Nenosiri lazima liwe na angalau herufi 8." else "Password must be at least 8 characters."
                                        signUpPassword != confirmPassword ->
                                            errorMsg = if (isSw) "Nenosiri hazifanani." else "Passwords do not match."
                                        else -> {
                                            errorMsg = null
                                            isLoading = true
                                            signUpWithEmailAndVerify(
                                                context = context,
                                                fullName = fullName.trim(),
                                                email = signUpEmail.trim(),
                                                password = signUpPassword,
                                                isSwahili = isSw,
                                                scope = scope,
                                                onSuccess = {
                                                    isLoading = false
                                                    mode = AuthMode.SIGN_UP_SUCCESS
                                                },
                                                onError = { msg ->
                                                    isLoading = false
                                                    errorMsg = msg
                                                }
                                            )
                                        }
                                    }
                                },
                                enabled = !isLoading,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("finish_signup_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                                } else {
                                    Text(if (isSw) "Jisajili" else "Create Account", fontWeight = FontWeight.Bold)
                                }
                            }

                            TextButton(onClick = { errorMsg = null; mode = AuthMode.SIGN_IN }) {
                                Text(
                                    text = if (isSw) "Una akaunti tayari? Ingia" else "Already have an account? Sign In",
                                    color = OceanSecondary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                AuthMode.SIGN_UP_SUCCESS -> {
                    Spacer(Modifier.height(48.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(26.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 4.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = EmeraldPrimary,
                                modifier = Modifier.size(64.dp)
                            )
                            Text(
                                text = if (isSw) "Karibu, ${fullName.trim()}!" else "Welcome, ${fullName.trim()}!",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = if (isSw)
                                    "Akaunti yako imeundwa na tumekutumia barua pepe ya uthibitisho kwenye ${signUpEmail.trim()}."
                                else
                                    "Your account is created and we sent a verification email to ${signUpEmail.trim()}.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = { onAuthSuccess(businessName.trim()) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("start_using_app_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                            ) {
                                Text(if (isSw) "Anza Kutumia App" else "Start Using App", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    if (showForgotDialog) {
        var resetEmail by remember { mutableStateOf(signInEmail) }
        AlertDialog(
            onDismissRequest = { showForgotDialog = false },
            title = { Text(if (isSw) "Umesahau nenosiri?" else "Forgot password?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        if (isSw) "Weka barua pepe yako ili kupokea kiungo cha kuweka nenosiri jipya."
                        else "Enter your email to receive a password reset link.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = resetEmail,
                        onValueChange = { resetEmail = it },
                        label = { Text(if (isSw) "Barua pepe" else "Email") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (forgotMessage != null) {
                        Text(
                            text = forgotMessage ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (forgotMessage?.contains("kimetumwa") == true || forgotMessage?.contains("sent") == true) EmeraldPrimary else LossRed
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        sendPasswordResetEmail(
                            email = resetEmail,
                            isSwahili = isSw,
                            scope = scope,
                            onSuccess = { forgotMessage = it },
                            onError = { forgotMessage = it }
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                ) { Text(if (isSw) "Tuma Kiungo" else "Send Link") }
            },
            dismissButton = {
                TextButton(onClick = { showForgotDialog = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun ErrorBanner(errorMsg: String?) {
    if (errorMsg == null) return
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = errorMsg,
            color = MaterialTheme.colorScheme.onErrorContainer,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(12.dp)
        )
    }
}

@Composable
private fun TrustRow(icon: ImageVector, title: String, subtitle: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(EmeraldLight.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = EmeraldPrimary,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
