package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.PhonelinkSetup
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BiasharaStrings
import com.example.data.PaymentAccount
import com.example.data.TransactionCategories
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LossRed
import com.example.ui.theme.OceanSecondary
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.ProfitGreenBg
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberBg

@Composable
fun PaymentAccountsScreen(
    accounts: List<PaymentAccount>,
    strings: BiasharaStrings,
    onAddAccount: (label: String, provider: String, accountNumber: String, aggregator: String) -> Unit,
    onDisconnect: (String) -> Unit,
    onSimulateWebhook: (PaymentAccount) -> Unit,
    onImportSms: (String) -> Boolean = { false },
    onOpenSimulator: (() -> Unit)? = null
) {
    var showForm by remember { mutableStateOf(false) }
    var showSmsDialog by remember { mutableStateOf(false) }
    var pendingDisconnect by remember { mutableStateOf<PaymentAccount?>(null) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showForm = true },
                containerColor = EmeraldPrimary,
                contentColor = Color.White,
                modifier = Modifier.testTag("payment_accounts_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = strings.addAccount)
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { Text(strings.connectPayments, style = MaterialTheme.typography.headlineMedium) }

            // Privacy notice
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = OceanSecondary.copy(alpha = 0.08f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(Icons.Rounded.PrivacyTip, contentDescription = null, tint = OceanSecondary)
                        Text(
                            text = strings.privacyNotice,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Android SMS import fallback (paste confirmation SMS — no broad READ_SMS permission required)
            item {
                OutlinedButton(
                    onClick = { showSmsDialog = true },
                    modifier = Modifier.fillMaxWidth().testTag("import_sms_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = if (strings.isSwahili)
                            "Ingiza kwa SMS ya Muamala (M-Pesa / Mixx / Airtel)"
                        else
                            "Import from Confirmation SMS (M-Pesa / Mixx / Airtel)"
                    )
                }
            }

            if (onOpenSimulator != null && com.example.data.ClickPesaWebhookSimulator.isEnabled()) {
                item {
                    Button(
                        onClick = onOpenSimulator,
                        modifier = Modifier.fillMaxWidth().testTag("open_webhook_simulator_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = OceanSecondary)
                    ) {
                        Text(
                            text = if (strings.isSwahili)
                                "Jaribu Malipo (ClickPesa Dev Simulator)"
                            else
                                "Simulate Payment (ClickPesa Dev)"
                        )
                    }
                }
            }

            if (accounts.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.PhonelinkSetup,
                        message = strings.emptyAccounts,
                        actionLabel = strings.addAccount,
                        onAction = { showForm = true }
                    )
                }
            } else {
                items(accounts, key = { it.id }) { acc ->
                    val (badgeBg, badgeColor, badgeLabel) = when (acc.status) {
                        "pending" -> Triple(WarningAmberBg, WarningAmber, strings.pending)
                        "error" -> Triple(MaterialTheme.colorScheme.errorContainer, LossRed, strings.errorStatus)
                        else -> Triple(ProfitGreenBg, ProfitGreen, strings.connected)
                    }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(EmeraldPrimary.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.PhonelinkSetup, contentDescription = null, tint = EmeraldPrimary)
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(acc.label, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "${acc.provider} • ${acc.accountNumber} (${acc.aggregator})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(color = badgeBg, shape = RoundedCornerShape(10.dp)) {
                                    Text(
                                        text = badgeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = badgeColor,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onSimulateWebhook(acc) },
                                    modifier = Modifier.weight(1f).testTag("simulate_webhook_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = OceanSecondary)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(strings.simulateWebhook, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { pendingDisconnect = acc },
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Rounded.LinkOff, contentDescription = strings.disconnect, tint = LossRed, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showForm) {
        var label by remember { mutableStateOf("") }
        var provider by remember { mutableStateOf(TransactionCategories.mobileProviders.first()) }
        var accountNumber by remember { mutableStateOf("") }
        var aggregator by remember { mutableStateOf(TransactionCategories.aggregators.first()) }
        var err by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showForm = false },
            title = { Text(strings.addAccount) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it },
                        label = { Text(strings.accountLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(strings.paymentMethod, style = MaterialTheme.typography.labelMedium)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TransactionCategories.mobileProviders.forEach { p ->
                            FilterChip(selected = provider == p, onClick = { provider = p }, label = { Text(p) })
                        }
                    }
                    OutlinedTextField(
                        value = accountNumber,
                        onValueChange = { accountNumber = it },
                        label = { Text(strings.accountNumber) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(strings.aggregator, style = MaterialTheme.typography.labelMedium)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TransactionCategories.aggregators.forEach { ag ->
                            FilterChip(selected = aggregator == ag, onClick = { aggregator = ag }, label = { Text(ag) })
                        }
                    }
                    if (err != null) Text(err ?: "", color = LossRed, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (label.isBlank() || accountNumber.trim().length < 4) {
                            err = strings.requiredFieldError
                        } else {
                            onAddAccount(label.trim(), provider, accountNumber.trim(), aggregator)
                            showForm = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                ) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showForm = false }) { Text(strings.cancel) } }
        )
    }

    pendingDisconnect?.let { acc ->
        ConfirmDeleteDialog(
            strings = strings,
            onConfirm = { onDisconnect(acc.id); pendingDisconnect = null },
            onDismiss = { pendingDisconnect = null }
        )
    }

    if (showSmsDialog) {
        var smsText by remember { mutableStateOf("") }
        var smsErr by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showSmsDialog = false },
            title = {
                Text(if (strings.isSwahili) "Bandika SMS ya Muamala" else "Paste Confirmation SMS")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = smsText,
                        onValueChange = { smsText = it; smsErr = null },
                        label = {
                            Text(
                                if (strings.isSwahili) "SMS ya M-Pesa, Mixx by Yas au Airtel Money"
                                else "M-Pesa, Mixx by Yas or Airtel Money SMS"
                            )
                        },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth().testTag("sms_paste_input")
                    )
                    if (smsErr != null) {
                        Text(smsErr ?: "", color = LossRed, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (onImportSms(smsText)) {
                            showSmsDialog = false
                        } else {
                            smsErr = if (strings.isSwahili)
                                "Haikuweza kusoma kiasi. Hakikisha SMS ina TZS/Tsh na namba."
                            else
                                "Could not parse amount. Make sure the SMS contains TZS/Tsh."
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                ) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showSmsDialog = false }) { Text(strings.cancel) }
            }
        )
    }
}
