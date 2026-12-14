package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AddBusiness
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.example.auth.BiometricCryptoManager
import com.example.auth.BiometricOutcome
import com.example.auth.PinSecurity
import com.example.auth.changeUserPin
import com.example.auth.deleteCurrentUserAccount
import com.example.data.AppLanguage
import com.example.data.BiasharaStrings
import com.example.data.Business
import com.example.data.BusinessSettings
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LossRed

@Composable
fun SettingsScreen(
    businesses: List<Business>,
    activeBusiness: Business?,
    settings: BusinessSettings?,
    language: AppLanguage,
    userPhone: String?,
    strings: BiasharaStrings,
    onSelectBusiness: (String) -> Unit,
    onAddBusiness: (String) -> Unit,
    onToggleLanguage: () -> Unit,
    onSavePin: (enabled: Boolean, pin: String?, lowStockAlert: Boolean) -> Unit,
    onLockNow: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isSw = strings.isSwahili

    var showAddBiz by remember { mutableStateOf(false) }
    var showSetPin by remember { mutableStateOf(false) }
    var showChangeAccountPin by remember { mutableStateOf(false) }
    var showDeleteAccount by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val biometricAvailable = remember { BiometricCryptoManager.isBiometricAvailable(context) }
    var biometricEnabled by remember {
        mutableStateOf(
            biometricAvailable &&
                PinSecurity.isBiometricEnabled(context) &&
                BiometricCryptoManager.hasStoredSecret(context)
        )
    }
    var autoLockMinutes by remember { mutableIntStateOf(PinSecurity.getAutoLockMinutes(context)) }

    val pinEnabled = settings?.pinEnabled ?: false
    val lowStockEnabled = settings?.lowStockAlertEnabled ?: true

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Text(strings.settings, style = MaterialTheme.typography.headlineMedium) }

        if (statusMessage != null) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Text(
                        text = statusMessage ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        // Businesses switcher
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Business, contentDescription = null, tint = EmeraldPrimary)
                        Text(strings.businessName, style = MaterialTheme.typography.titleMedium)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        businesses.forEach { biz ->
                            FilterChip(
                                selected = biz.id == activeBusiness?.id,
                                onClick = { onSelectBusiness(biz.id) },
                                label = { Text(biz.name) }
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { showAddBiz = true },
                        modifier = Modifier.testTag("add_business_button")
                    ) {
                        Icon(Icons.Rounded.AddBusiness, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(strings.addBusiness)
                    }
                }
            }
        }

        // Language toggle
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.Language, contentDescription = null, tint = EmeraldPrimary)
                        Column {
                            Text(strings.language, style = MaterialTheme.typography.titleSmall)
                            Text(if (language == AppLanguage.SW) "Kiswahili" else "English", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    OutlinedButton(
                        onClick = onToggleLanguage,
                        modifier = Modifier.testTag("settings_language_toggle")
                    ) {
                        Text(if (language == AppLanguage.SW) "Switch to EN" else "Badili SW")
                    }
                }
            }
        }

        // Security: 6-digit PIN Lock, Biometric, Auto-lock timeout & Low Stock alerts
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = EmeraldPrimary)
                            Text(strings.pinLock, style = MaterialTheme.typography.titleSmall)
                        }
                        Switch(
                            checked = pinEnabled,
                            onCheckedChange = { enable ->
                                if (enable) showSetPin = true
                                else onSavePin(false, null, lowStockEnabled)
                            }
                        )
                    }
                    if (pinEnabled) {
                        OutlinedButton(onClick = onLockNow) {
                            Text(if (isSw) "Funga App Sasa" else "Lock App Now")
                        }
                    }

                    if (biometricAvailable) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = EmeraldPrimary)
                                Text(if (isSw) "Alama ya Kidole / Uso" else "Fingerprint / Face Unlock", style = MaterialTheme.typography.titleSmall)
                            }
                            Switch(
                                checked = biometricEnabled,
                                onCheckedChange = { enable ->
                                    if (enable) {
                                        val act = context as? FragmentActivity
                                        if (act != null) {
                                            BiometricCryptoManager.enrollWithPrompt(act, isSw) { outcome, msg ->
                                                biometricEnabled = outcome == BiometricOutcome.SUCCESS
                                                if (!msg.isNullOrBlank()) statusMessage = msg
                                            }
                                        }
                                    } else {
                                        BiometricCryptoManager.disableAndClear(context)
                                        biometricEnabled = false
                                    }
                                }
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Timer, contentDescription = null, tint = EmeraldPrimary)
                            Text(
                                if (isSw) "Jifunge baada ya" else "Auto-lock after",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                0 to (if (isSw) "Mara moja" else "Now"),
                                1 to "1m",
                                2 to "2m",
                                5 to "5m"
                            ).forEach { (mins, label) ->
                                FilterChip(
                                    selected = autoLockMinutes == mins,
                                    onClick = {
                                        autoLockMinutes = mins
                                        PinSecurity.setAutoLockMinutes(context, mins)
                                    },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = EmeraldPrimary)
                            Text(strings.lowStock, style = MaterialTheme.typography.titleSmall)
                        }
                        Switch(
                            checked = lowStockEnabled,
                            onCheckedChange = { enabled -> onSavePin(pinEnabled, null, enabled) }
                        )
                    }
                }
            }
        }

        // Account, Change PIN, Privacy Policy, Sign Out & Delete Account
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (!userPhone.isNullOrBlank()) {
                        Text(
                            text = if (userPhone.startsWith("255")) "+$userPhone" else userPhone,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    OutlinedButton(
                        onClick = { showChangeAccountPin = true },
                        modifier = Modifier.fillMaxWidth().testTag("change_pin_button")
                    ) {
                        Icon(Icons.Rounded.Key, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (isSw) "Badili PIN ya Akaunti" else "Change Account PIN")
                    }

                    OutlinedButton(
                        onClick = onOpenPrivacyPolicy,
                        modifier = Modifier.fillMaxWidth().testTag("privacy_policy_button")
                    ) {
                        Icon(Icons.Rounded.Shield, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.privacyPolicy)
                    }

                    Button(
                        onClick = onSignOut,
                        colors = ButtonDefaults.buttonColors(containerColor = LossRed),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.signOut)
                    }

                    TextButton(
                        onClick = { showDeleteAccount = true },
                        modifier = Modifier.fillMaxWidth().testTag("delete_account_button")
                    ) {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = LossRed)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (isSw) "Futa Akaunti na Data" else "Delete Account & Data",
                            color = LossRed
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showAddBiz) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddBiz = false },
            title = { Text(strings.addBusiness) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(strings.businessName) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            onAddBusiness(name.trim())
                            showAddBiz = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                ) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showAddBiz = false }) { Text(strings.cancel) } }
        )
    }

    if (showSetPin) {
        var pin by remember { mutableStateOf("") }
        var pinErr by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showSetPin = false },
            title = { Text(strings.enterPin) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { pin = it.filter(Char::isDigit).take(6); pinErr = null },
                        label = { Text(if (isSw) "PIN (tarakimu 6)" else "PIN (6 digits)") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (pinErr != null) {
                        Text(pinErr ?: "", color = LossRed, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        when {
                            pin.length != 6 -> pinErr = if (isSw) "Weka tarakimu 6." else "Enter 6 digits."
                            PinSecurity.isWeakPin(pin) -> pinErr = if (isSw) "PIN ni dhaifu. Epuka zinazojirudia/zinazofuatana." else "PIN is weak. Avoid repeated/sequential digits."
                            else -> {
                                onSavePin(true, pin, lowStockEnabled)
                                showSetPin = false
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                ) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showSetPin = false }) { Text(strings.cancel) } }
        )
    }

    if (showChangeAccountPin) {
        var curPin by remember { mutableStateOf("") }
        var newPin by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showChangeAccountPin = false },
            title = { Text(if (isSw) "Badili PIN ya Akaunti" else "Change Account PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = curPin,
                        onValueChange = { curPin = it.filter(Char::isDigit).take(6); err = null },
                        label = { Text(if (isSw) "PIN ya Sasa" else "Current PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { newPin = it.filter(Char::isDigit).take(6); err = null },
                        label = { Text(if (isSw) "PIN Mpya (tarakimu 6)" else "New PIN (6 digits)") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (err != null) Text(err ?: "", color = LossRed, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        changeUserPin(
                            currentPin = curPin,
                            newPin = newPin,
                            isSwahili = isSw,
                            scope = scope,
                            onSuccess = {
                                statusMessage = if (isSw) "PIN imebadilishwa kikamilifu." else "PIN changed successfully."
                                showChangeAccountPin = false
                            },
                            onError = { err = it }
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                ) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showChangeAccountPin = false }) { Text(strings.cancel) } }
        )
    }

    if (showDeleteAccount) {
        var curPin by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showDeleteAccount = false },
            title = { Text(if (isSw) "Futa Akaunti?" else "Delete Account?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (isSw) "Hatua hii haiwezi kurudishwa. Weka PIN yako kuthibitisha kufuta akaunti."
                        else "This cannot be undone. Enter your PIN to confirm deleting your account.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = curPin,
                        onValueChange = { curPin = it.filter(Char::isDigit).take(6); err = null },
                        label = { Text("PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (err != null) Text(err ?: "", color = LossRed, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        deleteCurrentUserAccount(
                            context = context,
                            currentPin = curPin,
                            isSwahili = isSw,
                            scope = scope,
                            onSuccess = {
                                showDeleteAccount = false
                                onSignOut()
                            },
                            onError = { err = it }
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = LossRed)
                ) { Text(strings.delete) }
            },
            dismissButton = { TextButton(onClick = { showDeleteAccount = false }) { Text(strings.cancel) } }
        )
    }
}
