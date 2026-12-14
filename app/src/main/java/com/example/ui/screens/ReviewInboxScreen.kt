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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BiasharaStrings
import com.example.data.FormatUtils
import com.example.data.TransactionCategories
import com.example.data.TransactionRecord
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LossRed
import com.example.ui.theme.OceanContainer
import com.example.ui.theme.OceanSecondary
import com.example.ui.theme.ProfitGreen

@Composable
fun ReviewInboxScreen(
    importedTransactions: List<TransactionRecord>,
    strings: BiasharaStrings,
    onReview: (TransactionRecord, newStatus: String, newCategory: String) -> Unit,
    onDelete: (String) -> Unit,
    onOpenConnectPayments: () -> Unit
) {
    var pendingDelete by remember { mutableStateOf<TransactionRecord?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(strings.reviewInbox, style = MaterialTheme.typography.headlineMedium)
                Surface(color = OceanContainer, shape = RoundedCornerShape(12.dp)) {
                    Text(
                        text = "${importedTransactions.size}",
                        style = MaterialTheme.typography.labelLarge,
                        color = OceanSecondary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        if (importedTransactions.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Inbox,
                    message = strings.emptyInbox,
                    actionLabel = strings.connectPayments,
                    onAction = onOpenConnectPayments
                )
            }
        } else {
            items(importedTransactions, key = { it.id }) { tx ->
                var selectedCategory by remember(tx.id) { mutableStateOf(tx.category) }
                val categories = if (tx.type == "income") TransactionCategories.income else TransactionCategories.expense

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(OceanSecondary.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = OceanSecondary)
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = tx.counterparty ?: tx.paymentMethod,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Surface(color = OceanContainer, shape = RoundedCornerShape(6.dp)) {
                                        Text(
                                            text = strings.autoBadge,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = OceanSecondary,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "${tx.paymentMethod} • ${tx.date}" + if (!tx.referenceId.isNullOrBlank()) " • ${tx.referenceId}" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = FormatUtils.formatTzs(tx.amount),
                                style = MaterialTheme.typography.titleSmall,
                                color = if (tx.type == "income") ProfitGreen else LossRed,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(onClick = { pendingDelete = tx }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = strings.delete, tint = LossRed, modifier = Modifier.size(18.dp))
                            }
                        }

                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            categories.forEach { cat ->
                                FilterChip(
                                    selected = selectedCategory == cat,
                                    onClick = { selectedCategory = cat },
                                    label = { Text(cat) }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Button(
                                onClick = { onReview(tx, "confirmed", selectedCategory) },
                                modifier = Modifier.weight(1f).testTag("confirm_imported_button"),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.confirm, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { onReview(tx, "capital_loan", selectedCategory) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(strings.markCapitalLoan, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { onReview(tx, "not_business", selectedCategory) },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(strings.markNotBusiness, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    pendingDelete?.let { tx ->
        ConfirmDeleteDialog(
            strings = strings,
            onConfirm = { onDelete(tx.id); pendingDelete = null },
            onDismiss = { pendingDelete = null }
        )
    }
}
