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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.BiasharaStrings
import com.example.data.FormatUtils
import com.example.data.LiabilityItem
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MetricCard
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LossRed
import com.example.ui.theme.LossRedBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.ProfitGreenBg
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberBg

@Composable
fun LiabilitiesScreen(
    liabilities: List<LiabilityItem>,
    totalAssets: Double,
    cashBalance: Double,
    strings: BiasharaStrings,
    onSave: (
        existingId: String?,
        name: String,
        liabilityType: String,
        amount: Double,
        amountPaid: Double,
        dueDate: String,
        payments: List<Map<String, Any>>,
        note: String?
    ) -> Unit,
    onRecordPayment: (LiabilityItem, Double, String, String?) -> Unit,
    onDelete: (String) -> Unit
) {
    var showForm by remember { mutableStateOf(false) }
    var paymentTarget by remember { mutableStateOf<LiabilityItem?>(null) }
    var pendingDelete by remember { mutableStateOf<LiabilityItem?>(null) }

    val totalLiabilities = liabilities.sumOf { it.balance }
    val netWorth = totalAssets + cashBalance - totalLiabilities
    val today = FormatUtils.todayIso()

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showForm = true },
                containerColor = LossRed,
                contentColor = Color.White,
                modifier = Modifier.testTag("liabilities_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = strings.addLiability)
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { Text(strings.liabilities, style = MaterialTheme.typography.headlineMedium) }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricCard(
                        title = strings.liabilities,
                        value = FormatUtils.formatTzs(totalLiabilities),
                        icon = Icons.Rounded.CreditCard,
                        accentColor = LossRed,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        title = strings.netWorth,
                        value = FormatUtils.formatTzs(netWorth),
                        icon = Icons.Rounded.AccountBalance,
                        accentColor = EmeraldPrimary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (liabilities.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.CreditCard,
                        message = strings.emptyLiabilities,
                        actionLabel = strings.addLiability,
                        onAction = { showForm = true }
                    )
                }
            } else {
                items(liabilities, key = { it.id }) { item ->
                    val isOverdue = item.status != "paid" && item.dueDate.isNotBlank() && item.dueDate < today
                    val progress = if (item.amount > 0) (item.amountPaid / item.amount).toFloat().coerceIn(0f, 1f) else 0f
                    val (badgeBg, badgeColor, badgeText) = when {
                        item.status == "paid" -> Triple(ProfitGreenBg, ProfitGreen, strings.paid)
                        isOverdue -> Triple(LossRedBg, LossRed, strings.overdue)
                        item.status == "partly_paid" -> Triple(WarningAmberBg, WarningAmber, strings.partlyPaid)
                        else -> Triple(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, strings.unpaid)
                    }
                    val typeLabel = when (item.liabilityType) {
                        "customer_debt" -> strings.customerDebt
                        "obligation" -> strings.obligation
                        else -> strings.loan
                    }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(badgeColor.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.CreditCard, contentDescription = null, tint = badgeColor, modifier = Modifier.size(20.dp))
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.name, style = MaterialTheme.typography.titleSmall)
                                    Text("$typeLabel • ${strings.dueDate}: ${item.dueDate}", style = MaterialTheme.typography.bodySmall, color = if (isOverdue) LossRed else MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Surface(color = badgeBg, shape = RoundedCornerShape(10.dp)) {
                                    Text(badgeText, style = MaterialTheme.typography.labelSmall, color = badgeColor, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), fontWeight = FontWeight.Bold)
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                                color = if (item.status == "paid") ProfitGreen else badgeColor,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("${strings.balance}: ${FormatUtils.formatTzs(item.balance)}", style = MaterialTheme.typography.titleSmall, color = if (item.balance > 0) LossRed else ProfitGreen)
                                    Text("${FormatUtils.formatTzs(item.amountPaid)} / ${FormatUtils.formatTzs(item.amount)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Row {
                                    if (item.status != "paid") {
                                        OutlinedButton(onClick = { paymentTarget = item }) {
                                            Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(strings.recordPayment, style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                    IconButton(onClick = { pendingDelete = item }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = strings.delete, tint = LossRed)
                                    }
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
        var name by remember { mutableStateOf("") }
        var lType by remember { mutableStateOf("loan") }
        var amountText by remember { mutableStateOf("") }
        var dueDate by remember { mutableStateOf(FormatUtils.todayIso()) }
        var note by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showForm = false },
            title = { Text(strings.addLiability) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = lType == "loan", onClick = { lType = "loan" }, label = { Text(strings.loan) })
                        FilterChip(selected = lType == "customer_debt", onClick = { lType = "customer_debt" }, label = { Text(strings.customerDebt) })
                        FilterChip(selected = lType == "obligation", onClick = { lType = "obligation" }, label = { Text(strings.obligation) })
                    }
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(strings.name) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text(strings.amountTzs) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(value = dueDate, onValueChange = { dueDate = it.trim() }, label = { Text(strings.dueDate) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text(strings.noteOptional) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    if (err != null) Text(err ?: "", color = LossRed, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amt = amountText.toDoubleOrNull() ?: 0.0
                        when {
                            name.isBlank() -> err = strings.requiredFieldError
                            amt <= 0.0 -> err = strings.positiveAmountError
                            !FormatUtils.isValidIsoDate(dueDate) -> err = strings.invalidDateError
                            else -> {
                                onSave(null, name, lType, amt, 0.0, dueDate, emptyList(), note.ifBlank { null })
                                showForm = false
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = LossRed)
                ) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showForm = false }) { Text(strings.cancel) } }
        )
    }

    paymentTarget?.let { item ->
        var payText by remember { mutableStateOf("") }
        var payDate by remember { mutableStateOf(FormatUtils.todayIso()) }
        var payNote by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { paymentTarget = null },
            title = { Text("${strings.recordPayment} — ${item.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${strings.balance}: ${FormatUtils.formatTzs(item.balance)}", style = MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(
                        value = payText,
                        onValueChange = { payText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text(strings.amountTzs) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(value = payDate, onValueChange = { payDate = it.trim() }, label = { Text(strings.date) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = payNote, onValueChange = { payNote = it }, label = { Text(strings.noteOptional) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    if (err != null) Text(err ?: "", color = LossRed, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amt = payText.toDoubleOrNull() ?: 0.0
                        when {
                            amt <= 0.0 || amt > item.balance -> err = strings.positiveAmountError
                            !FormatUtils.isValidIsoDate(payDate) -> err = strings.invalidDateError
                            else -> {
                                onRecordPayment(item, amt, payDate, payNote.ifBlank { null })
                                paymentTarget = null
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ProfitGreen)
                ) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { paymentTarget = null }) { Text(strings.cancel) } }
        )
    }

    pendingDelete?.let { item ->
        ConfirmDeleteDialog(
            strings = strings,
            onConfirm = { onDelete(item.id); pendingDelete = null },
            onDismiss = { pendingDelete = null }
        )
    }
}
