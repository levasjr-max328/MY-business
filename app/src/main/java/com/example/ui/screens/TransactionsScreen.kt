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
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BiasharaStrings
import com.example.data.FormatUtils
import com.example.data.TransactionCategories
import com.example.data.TransactionRecord
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LossRed
import com.example.ui.theme.ProfitGreen

@Composable
fun TransactionsScreen(
    transactions: List<TransactionRecord>,
    strings: BiasharaStrings,
    onAddClick: (type: String) -> Unit,
    onEditClick: (TransactionRecord) -> Unit,
    onDelete: (String) -> Unit
) {
    var typeFilter by remember { mutableStateOf("all") } // "all" | "income" | "expense"
    var categoryFilter by remember { mutableStateOf("all") }
    var searchQuery by remember { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<TransactionRecord?>(null) }

    val availableCategories = when (typeFilter) {
        "income" -> TransactionCategories.income
        "expense" -> TransactionCategories.expense
        else -> TransactionCategories.income + TransactionCategories.expense
    }

    val filtered = remember(transactions, typeFilter, categoryFilter, searchQuery) {
        transactions.filter { tx ->
            val matchesType = typeFilter == "all" || tx.type == typeFilter
            val matchesCat = categoryFilter == "all" || tx.category == categoryFilter
            val q = searchQuery.trim().lowercase()
            val matchesSearch = q.isEmpty() ||
                tx.category.lowercase().contains(q) ||
                tx.paymentMethod.lowercase().contains(q) ||
                (tx.note ?: "").lowercase().contains(q) ||
                tx.date.contains(q)
            matchesType && matchesCat && matchesSearch
        }
    }

    val totalFiltered = filtered.sumOf { if (it.type == "income") it.amount else -it.amount }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onAddClick(if (typeFilter == "expense") "expense" else "income") },
                containerColor = EmeraldPrimary,
                contentColor = Color.White,
                modifier = Modifier.testTag("transactions_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = strings.addIncome)
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text(
                    text = "${strings.income} & ${strings.expense}",
                    style = MaterialTheme.typography.headlineMedium
                )
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text(strings.search) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().testTag("transactions_search")
                )
            }

            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = typeFilter == "all",
                        onClick = { typeFilter = "all"; categoryFilter = "all" },
                        label = { Text(if (strings.isSwahili) "Zote" else "All") }
                    )
                    FilterChip(
                        selected = typeFilter == "income",
                        onClick = { typeFilter = "income"; categoryFilter = "all" },
                        label = { Text(strings.income) }
                    )
                    FilterChip(
                        selected = typeFilter == "expense",
                        onClick = { typeFilter = "expense"; categoryFilter = "all" },
                        label = { Text(strings.expense) }
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = categoryFilter == "all",
                        onClick = { categoryFilter = "all" },
                        label = { Text(if (strings.isSwahili) "Makundi yote" else "All categories") }
                    )
                    availableCategories.forEach { cat ->
                        FilterChip(
                            selected = categoryFilter == cat,
                            onClick = { categoryFilter = cat },
                            label = { Text(cat) }
                        )
                    }
                }
            }

            item {
                Text(
                    text = "${filtered.size} • ${FormatUtils.formatTzs(totalFiltered, includeSign = true)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (totalFiltered >= 0) ProfitGreen else LossRed
                )
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                        message = strings.emptyTransactions,
                        actionLabel = strings.addIncome,
                        onAction = { onAddClick("income") }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { tx ->
                    val isIncome = tx.type == "income"
                    val accent = if (isIncome) ProfitGreen else LossRed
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
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isIncome) Icons.AutoMirrored.Rounded.TrendingUp else Icons.AutoMirrored.Rounded.TrendingDown,
                                    contentDescription = tx.type,
                                    tint = accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tx.category,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${tx.paymentMethod} • ${tx.date}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (!tx.note.isNullOrBlank()) {
                                    Text(
                                        text = tx.note,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${if (isIncome) "+" else "-"}${FormatUtils.formatTzs(tx.amount)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = accent,
                                    fontWeight = FontWeight.Bold
                                )
                                Row {
                                    IconButton(onClick = { onEditClick(tx) }, modifier = Modifier.size(36.dp)) {
                                        Icon(Icons.Rounded.Edit, contentDescription = strings.edit, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { pendingDelete = tx }, modifier = Modifier.size(36.dp)) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = strings.delete, tint = LossRed, modifier = Modifier.size(18.dp))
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

    pendingDelete?.let { tx ->
        ConfirmDeleteDialog(
            strings = strings,
            onConfirm = {
                onDelete(tx.id)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }
}
