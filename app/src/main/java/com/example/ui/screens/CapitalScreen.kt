package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.example.data.CapitalEntry
import com.example.data.FormatUtils
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MetricCard
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LossRed
import com.example.ui.theme.ProfitGreen

@Composable
fun CapitalScreen(
    entries: List<CapitalEntry>,
    totalCapital: Double,
    strings: BiasharaStrings,
    onSave: (entryType: String, amount: Double, date: String, note: String?) -> Unit,
    onDelete: (String) -> Unit
) {
    var showForm by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<CapitalEntry?>(null) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showForm = true },
                containerColor = EmeraldPrimary,
                contentColor = Color.White,
                modifier = Modifier.testTag("capital_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = strings.addCapital)
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { Text(strings.capital, style = MaterialTheme.typography.headlineMedium) }

            item {
                MetricCard(
                    title = strings.capital,
                    value = FormatUtils.formatTzs(totalCapital),
                    subtitle = strings.capitalNote,
                    icon = Icons.Rounded.Savings,
                    accentColor = EmeraldPrimary,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (entries.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Savings,
                        message = strings.emptyCapital,
                        actionLabel = strings.addCapital,
                        onAction = { showForm = true }
                    )
                }
            } else {
                items(entries, key = { it.id }) { item ->
                    val isInvestment = item.entryType == "investment"
                    val color = if (isInvestment) ProfitGreen else LossRed
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(color.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Savings, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isInvestment) strings.investment else strings.withdrawal,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = item.date + if (!item.note.isNullOrBlank()) " • ${item.note}" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "${if (isInvestment) "+" else "-"}${FormatUtils.formatTzs(item.amount)}",
                                style = MaterialTheme.typography.titleSmall,
                                color = color,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(onClick = { pendingDelete = item }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = strings.delete, tint = LossRed)
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showForm) {
        var entryType by remember { mutableStateOf("investment") }
        var amountText by remember { mutableStateOf("") }
        var dateText by remember { mutableStateOf(FormatUtils.todayIso()) }
        var note by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showForm = false },
            title = { Text(strings.addCapital) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = entryType == "investment",
                            onClick = { entryType = "investment" },
                            label = { Text(strings.investment) }
                        )
                        FilterChip(
                            selected = entryType == "withdrawal",
                            onClick = { entryType = "withdrawal" },
                            label = { Text(strings.withdrawal) }
                        )
                    }
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text(strings.amountTzs) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("capital_amount_input")
                    )
                    OutlinedTextField(
                        value = dateText,
                        onValueChange = { dateText = it.trim() },
                        label = { Text(strings.date) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text(strings.noteOptional) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (err != null) {
                        Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(8.dp)) {
                            Text(err ?: "", color = LossRed, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(8.dp))
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amt = amountText.toDoubleOrNull() ?: 0.0
                        when {
                            amt <= 0.0 -> err = strings.positiveAmountError
                            !FormatUtils.isValidIsoDate(dateText) -> err = strings.invalidDateError
                            else -> {
                                onSave(entryType, amt, dateText, note.ifBlank { null })
                                showForm = false
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                    modifier = Modifier.testTag("capital_save_button")
                ) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showForm = false }) { Text(strings.cancel) } }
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
