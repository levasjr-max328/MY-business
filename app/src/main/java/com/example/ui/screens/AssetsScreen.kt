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
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.WarningAmber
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
import com.example.data.AssetItem
import com.example.data.BiasharaStrings
import com.example.data.FormatUtils
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MetricCard
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LossRed
import com.example.ui.theme.OceanSecondary
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberBg

@Composable
fun AssetsScreen(
    assets: List<AssetItem>,
    strings: BiasharaStrings,
    onSave: (
        existingId: String?,
        name: String,
        assetType: String,
        value: Double,
        quantity: Double,
        lowStockThreshold: Double?,
        purchaseDate: String,
        note: String?
    ) -> Unit,
    onDelete: (String) -> Unit
) {
    var filter by remember { mutableStateOf("all") }
    var editing by remember { mutableStateOf<AssetItem?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<AssetItem?>(null) }

    val totalValue = assets.sumOf { it.value }
    val filtered = remember(assets, filter) {
        if (filter == "all") assets else assets.filter { it.assetType == filter }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editing = null; showForm = true },
                containerColor = OceanSecondary,
                contentColor = Color.White,
                modifier = Modifier.testTag("assets_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = strings.addAsset)
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { Text(strings.assets, style = MaterialTheme.typography.headlineMedium) }

            item {
                MetricCard(
                    title = strings.assets,
                    value = FormatUtils.formatTzs(totalValue),
                    subtitle = "${assets.size} ${if (strings.isSwahili) "bidhaa/mali" else "items"}",
                    icon = Icons.Rounded.Inventory2,
                    accentColor = OceanSecondary,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = filter == "all", onClick = { filter = "all" }, label = { Text(if (strings.isSwahili) "Zote" else "All") })
                    FilterChip(selected = filter == "stock", onClick = { filter = "stock" }, label = { Text(strings.stockAsset) })
                    FilterChip(selected = filter == "fixed", onClick = { filter = "fixed" }, label = { Text(strings.fixedAsset) })
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Inventory2,
                        message = strings.emptyAssets,
                        actionLabel = strings.addAsset,
                        onAction = { editing = null; showForm = true }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { item ->
                    val isLow = item.assetType == "stock" && item.lowStockThreshold != null && item.quantity <= item.lowStockThreshold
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
                                    .background(OceanSecondary.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Inventory2, contentDescription = null, tint = OceanSecondary, modifier = Modifier.size(20.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${if (item.assetType == "stock") strings.stockAsset else strings.fixedAsset} • ${strings.quantity}: ${item.quantity.toInt()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (isLow) {
                                    Surface(
                                        color = WarningAmberBg,
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.padding(top = 4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(strings.lowStock, style = MaterialTheme.typography.labelSmall, color = WarningAmber)
                                        }
                                    }
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = FormatUtils.formatTzs(item.value),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = EmeraldPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Row {
                                    IconButton(onClick = { editing = item; showForm = true }, modifier = Modifier.size(34.dp)) {
                                        Icon(Icons.Rounded.Edit, contentDescription = strings.edit, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { pendingDelete = item }, modifier = Modifier.size(34.dp)) {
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

    if (showForm) {
        val existing = editing
        var name by remember { mutableStateOf(existing?.name ?: "") }
        var assetType by remember { mutableStateOf(existing?.assetType ?: "stock") }
        var valueText by remember { mutableStateOf(existing?.value?.toLong()?.toString() ?: "") }
        var qtyText by remember { mutableStateOf(existing?.quantity?.toInt()?.toString() ?: "1") }
        var lowStockText by remember { mutableStateOf(existing?.lowStockThreshold?.toInt()?.toString() ?: "") }
        var dateText by remember { mutableStateOf(existing?.purchaseDate ?: FormatUtils.todayIso()) }
        var note by remember { mutableStateOf(existing?.note ?: "") }
        var err by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showForm = false },
            title = { Text(if (existing == null) strings.addAsset else strings.edit) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = assetType == "stock", onClick = { assetType = "stock" }, label = { Text(strings.stockAsset) })
                        FilterChip(selected = assetType == "fixed", onClick = { assetType = "fixed" }, label = { Text(strings.fixedAsset) })
                    }
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(strings.name) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = valueText,
                        onValueChange = { valueText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text(strings.valueTzs) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = qtyText,
                            onValueChange = { qtyText = it.filter { c -> c.isDigit() } },
                            label = { Text(strings.quantity) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        if (assetType == "stock") {
                            OutlinedTextField(
                                value = lowStockText,
                                onValueChange = { lowStockText = it.filter { c -> c.isDigit() } },
                                label = { Text(strings.lowStockThreshold) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    OutlinedTextField(value = dateText, onValueChange = { dateText = it.trim() }, label = { Text(strings.date) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text(strings.noteOptional) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    if (err != null) Text(err ?: "", color = LossRed, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val valNum = valueText.toDoubleOrNull() ?: 0.0
                        val qty = qtyText.toDoubleOrNull() ?: 0.0
                        val thresh = lowStockText.toDoubleOrNull()
                        when {
                            name.isBlank() -> err = strings.requiredFieldError
                            valNum <= 0.0 -> err = strings.positiveAmountError
                            !FormatUtils.isValidIsoDate(dateText) -> err = strings.invalidDateError
                            else -> {
                                onSave(existing?.id, name, assetType, valNum, qty, thresh, dateText, note.ifBlank { null })
                                showForm = false
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = OceanSecondary)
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
