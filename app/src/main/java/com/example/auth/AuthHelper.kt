package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

enum class PasswordStrength {
    TOO_SHORT, WEAK, FAIR, STRONG
}

/** Pure-Kotlin password strength check (minimum 8 characters). */
fun evaluatePasswordStrength(password: String): PasswordStrength {
    if (password.length < 8) return PasswordStrength.TOO_SHORT
    val hasUpper = password.any { it.isUpperCase() }
    val hasLower = password.any { it.isLowerCase() }
    val hasDigit = password.any { it.isDigit() }
    val hasSymbol = password.any { !it.isLetterOrDigit() }
    val score = listOf(hasUpper, hasLower, hasDigit, hasSymbol).count { it }
    return when {
        score >= 3 && password.length >= 10 -> PasswordStrength.STRONG
        score >= 2 -> PasswordStrength.FAIR
        else -> PasswordStrength.WEAK
    }
}

/**
 * Interactive Google Sign-In using Credential Manager (GetSignInWithGoogleOption).
 * Always shows the account chooser and NEVER runs automatically on startup.
 */
fun signInWithGoogleInteractive(
    context: Context,
    isSwahili: Boolean,
    scope: CoroutineScope,
    onSuccess: () -> Unit,
    onCancelled: () -> Unit = {},
    onError: (String) -> Unit
) {
    val activity = context.findActivity() ?: run {
        onError(if (isSwahili) "Imeshindwa kufungua uthibitisho." else "Unable to launch sign-in without an Activity.")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onError(if (isSwahili) "Usanidi wa Google Sign-In haupatikani." else "Google Sign-In configuration missing.")
        return
    }
    val credentialManager = CredentialManager.create(context)
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                PinSecurity.clearLockout(context)
                onSuccess()
            } else {
                onError(if (isSwahili) "Aina ya kitambulisho haitambuliki." else "Unexpected credential type.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In cancelled or dismissed")
            onCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Auth", "Google Sign-In failed: ${e.javaClass.simpleName}")
            onError(mapAuthError(e, isSwahili))
        }
    }
}

/**
 * Maps Firebase Auth exceptions to clear Swahili/English messages without logging
 * passwords, PINs, tokens, or emails.
 */
fun mapAuthError(e: Exception, isSwahili: Boolean): String {
    return when (e) {
        is FirebaseNetworkException -> if (isSwahili)
            "Hakuna mtandao wa intaneti. Tafadhali angalia muunganisho wako na ujaribu tena."
        else
            "No internet connection. Please check your network and try again."

        is FirebaseAuthUserCollisionException -> if (isSwahili)
            "Barua pepe hii tayari inatumika. Tafadhali chagua Ingia."
        else
            "This email is already in use. Please sign in."

        is FirebaseAuthWeakPasswordException -> if (isSwahili)
            "Nenosiri ni dhaifu. Tumia angalau herufi 8 zenye namba au alama."
        else
            "Weak password. Use at least 8 characters with numbers or symbols."

        is FirebaseAuthInvalidCredentialsException, is FirebaseAuthInvalidUserException -> {
            val msg = e.message.orEmpty()
            if (msg.contains("malformed", ignoreCase = true) || msg.contains("invalid email", ignoreCase = true)) {
                if (isSwahili) "Barua pepe si sahihi. Tafadhali angalia na ujaribu tena."
                else "Invalid email address. Please check and try again."
            } else {
                if (isSwahili) "Barua pepe au nenosiri si sahihi. Tafadhali jaribu tena."
                else "Incorrect email or password. Please try again."
            }
        }

        else -> {
            val msg = e.message.orEmpty()
            when {
                msg.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) ||
                    msg.contains("sign-in provider is disabled", ignoreCase = true) -> if (isSwahili)
                    "Njia ya kuingia kwa Barua pepe/Nenosiri haijawashwa kwenye Firebase Console (Authentication → Sign-in method → Email/Password)."
                else
                    "Email/Password sign-in is disabled in Firebase Console (Authentication → Sign-in method → Email/Password)."

                msg.contains("TOO_MANY_REQUESTS", ignoreCase = true) ||
                    msg.contains("too many", ignoreCase = true) -> if (isSwahili)
                    "Akaunti imefungwa kwa muda kutokana na majaribio mengi. Subiri kidogo."
                else
                    "Account temporarily locked due to too many attempts. Please wait."

                msg.contains("network", ignoreCase = true) -> if (isSwahili)
                    "Hakuna mtandao wa intaneti. Tafadhali jaribu tena."
                else
                    "No internet connection. Please try again."

                else -> if (isSwahili)
                    "Hitilafu imetokea wakati wa kuingia. Tafadhali jaribu tena."
                else
                    "Authentication failed. Please try again."
            }
        }
    }
}

/** Sign in manually with email and password. */
fun signInWithEmail(
    context: Context,
    email: String,
    password: String,
    isSwahili: Boolean,
    scope: CoroutineScope,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    val cleanEmail = email.trim()
    if (!PinSecurity.isValidEmail(cleanEmail)) {
        onError(if (isSwahili) "Barua pepe si sahihi." else "Invalid email address.")
        return
    }
    if (password.isBlank()) {
        onError(if (isSwahili) "Tafadhali weka nenosiri." else "Please enter your password.")
        return
    }
    scope.launch {
        try {
            Firebase.auth.signInWithEmailAndPassword(cleanEmail, password).await()
            PinSecurity.saveRecoveryEmail(context, cleanEmail)
            PinSecurity.clearLockout(context)
            onSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Auth", "Email sign-in failed: ${e.javaClass.simpleName}")
            onError(mapAuthError(e, isSwahili))
        }
    }
}

/** Sign up with full name, email, and password (min 8 chars), and send email verification. */
fun signUpWithEmailAndVerify(
    context: Context,
    fullName: String,
    email: String,
    password: String,
    isSwahili: Boolean,
    scope: CoroutineScope,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    val cleanEmail = email.trim()
    if (fullName.trim().length < 2) {
        onError(if (isSwahili) "Tafadhali weka jina lako kamili." else "Please enter your full name.")
        return
    }
    if (!PinSecurity.isValidEmail(cleanEmail)) {
        onError(if (isSwahili) "Barua pepe si sahihi." else "Invalid email address.")
        return
    }
    if (password.length < 8) {
        onError(if (isSwahili) "Nenosiri lazima liwe na angalau herufi 8." else "Password must be at least 8 characters.")
        return
    }
    scope.launch {
        try {
            val result = Firebase.auth.createUserWithEmailAndPassword(cleanEmail, password).await()
            val user = result.user ?: run {
                onError(if (isSwahili) "Imeshindwa kuunda akaunti." else "Failed to create account.")
                return@launch
            }
            try {
                user.updateProfile(
                    UserProfileChangeRequest.Builder()
                        .setDisplayName(fullName.trim())
                        .build()
                ).await()
            } catch (_: Exception) {
                // Non-fatal
            }
            try {
                user.sendEmailVerification().await()
            } catch (_: Exception) {
                // Non-fatal
            }
            PinSecurity.saveUserProfile(context, "", fullName.trim(), cleanEmail)
            PinSecurity.clearLockout(context)
            onSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Auth", "Email sign-up failed: ${e.javaClass.simpleName}")
            onError(mapAuthError(e, isSwahili))
        }
    }
}

/** Sends a password reset email ("Umesahau nenosiri?"). */
fun sendPasswordResetEmail(
    email: String,
    isSwahili: Boolean,
    scope: CoroutineScope,
    onSuccess: (String) -> Unit,
    onError: (String) -> Unit
) {
    val clean = email.trim()
    if (!PinSecurity.isValidEmail(clean)) {
        onError(
            if (isSwahili) "Tafadhali weka barua pepe sahihi."
            else "Please enter a valid email address."
        )
        return
    }
    scope.launch {
        try {
            Firebase.auth.sendPasswordResetEmail(clean).await()
            onSuccess(
                if (isSwahili) "Kiungo cha kuweka upya nenosiri kimetumwa kwenye barua pepe yako."
                else "A password reset link has been sent to your email."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Auth", "Password reset failed: ${e.javaClass.simpleName}")
            onError(mapAuthError(e, isSwahili))
        }
    }
}

/** Changes the user's password/PIN after re-authenticating with the current password/PIN. */
fun changeUserPin(
    currentPin: String,
    newPin: String,
    isSwahili: Boolean,
    scope: CoroutineScope,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    val user = Firebase.auth.currentUser
    val email = user?.email
    if (user == null || email.isNullOrBlank()) {
        onError(if (isSwahili) "Tafadhali ingia tena kwanza." else "Please sign in again first.")
        return
    }
    if (newPin.length < 6) {
        onError(
            if (isSwahili) "Nenosiri/PIN lazima liwe na angalau tarakimu 6."
            else "Password/PIN must be at least 6 characters."
        )
        return
    }
    scope.launch {
        try {
            val cred = EmailAuthProvider.getCredential(email, currentPin)
            user.reauthenticate(cred).await()
            user.updatePassword(newPin).await()
            onSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            onError(
                if (e is FirebaseAuthInvalidCredentialsException) {
                    if (isSwahili) "Nenosiri/PIN ya sasa si sahihi." else "Current password/PIN is incorrect."
                } else mapAuthError(e, isSwahili)
            )
        }
    }
}

/** Deletes the currently authenticated Firebase Auth user after re-authenticating. */
fun deleteCurrentUserAccount(
    context: Context,
    currentPin: String,
    isSwahili: Boolean,
    scope: CoroutineScope,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    val user = Firebase.auth.currentUser
    val email = user?.email
    if (user == null || email.isNullOrBlank()) {
        onError(if (isSwahili) "Tafadhali ingia tena kwanza." else "Please sign in again first.")
        return
    }
    scope.launch {
        try {
            val cred = EmailAuthProvider.getCredential(email, currentPin)
            user.reauthenticate(cred).await()
            user.delete().await()
            BiometricCryptoManager.disableAndClear(context)
            PinSecurity.clearSessionPrefsOnDelete(context)
            onSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            onError(
                if (e is FirebaseAuthInvalidCredentialsException) {
                    if (isSwahili) "Nenosiri/PIN si sahihi. Akaunti haijafutwa." else "Incorrect password/PIN. Account not deleted."
                } else mapAuthError(e, isSwahili)
            )
        }
    }
}

/**
 * Signs out completely, clears Credential Manager state, removes biometric secret & Keystore key,
 * and wipes cached local profile data so another user can sign in cleanly with zero leftover state.
 */
fun signOut(
    context: Context,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            } catch (_: Exception) {
                // Non-fatal
            }
            try {
                BiometricCryptoManager.disableAndClear(context)
                PinSecurity.clearSessionPrefsOnDelete(context)
                Firebase.auth.signOut()
            } finally {
                onSignOutComplete()
            }
        }
    }
}
