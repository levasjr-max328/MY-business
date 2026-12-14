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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BiasharaStrings
import com.example.data.DashboardSummary
import com.example.data.FormatUtils
import com.example.data.PeriodFilter
import com.example.data.ReportExporter
import com.example.data.TransactionRecord
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LossRed
import com.example.ui.theme.OceanSecondary
import com.example.ui.theme.ProfitGreen

@Composable
fun ReportsScreen(
    businessName: String,
    summary: DashboardSummary,
    transactions: List<TransactionRecord>,
    period: PeriodFilter,
    strings: BiasharaStrings,
    onSelectPeriod: (PeriodFilter) -> Unit
) {
    val context = LocalContext.current
    var statusMsg by remember { mutableStateOf<String?>(null) }

    val periodLabel = when (period) {
        PeriodFilter.MONTH -> strings.month
        PeriodFilter.YEAR -> strings.year
        PeriodFilter.WEEK -> strings.week
        PeriodFilter.TODAY -> strings.today
        PeriodFilter.CUSTOM -> strings.custom
    }

    val (start, end) = FormatUtils.periodBounds(period)
    val periodTxs = remember(transactions, start, end) {
        transactions.filter { it.date in start..end }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Assessment, contentDescription = null, tint = EmeraldPrimary)
                Text(strings.reports, style = MaterialTheme.typography.headlineMedium)
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = period == PeriodFilter.MONTH,
                    onClick = { onSelectPeriod(PeriodFilter.MONTH) },
                    label = { Text(strings.month) }
                )
                FilterChip(
                    selected = period == PeriodFilter.YEAR,
                    onClick = { onSelectPeriod(PeriodFilter.YEAR) },
                    label = { Text(strings.year) }
                )
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("$businessName • $periodLabel", style = MaterialTheme.typography.titleMedium)
                    HorizontalDivider()
                    ReportRow(strings.income, FormatUtils.formatTzs(summary.totalIncome), ProfitGreen)
                    ReportRow(strings.expense, FormatUtils.formatTzs(summary.totalExpense), LossRed)
                    ReportRow(
                        if (summary.profitLoss >= 0) strings.profit else strings.loss,
                        FormatUtils.formatTzs(summary.profitLoss),
                        if (summary.profitLoss >= 0) ProfitGreen else LossRed
                    )
                    ReportRow(strings.profitMargin, "${String.format("%.1f", summary.profitMarginPercent)}%", MaterialTheme.colorScheme.onSurface)
                    HorizontalDivider()
                    ReportRow(strings.capital, FormatUtils.formatTzs(summary.totalCapital), EmeraldPrimary)
                    ReportRow(strings.assets, FormatUtils.formatTzs(summary.totalAssets), OceanSecondary)
                    ReportRow(strings.liabilities, FormatUtils.formatTzs(summary.totalLiabilities), LossRed)
                    ReportRow(strings.cashBalance, FormatUtils.formatTzs(summary.cashBalance), OceanSecondary)
                    ReportRow(strings.netWorth, FormatUtils.formatTzs(summary.netWorth), EmeraldPrimary)
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        ReportExporter.exportPdfAndShare(
                            context, businessName, periodLabel, summary, periodTxs, strings
                        ).onFailure { statusMsg = it.localizedMessage }
                    },
                    modifier = Modifier.weight(1f).height(50.dp).testTag("export_pdf_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(strings.exportPdf)
                }

                OutlinedButton(
                    onClick = {
                        ReportExporter.exportCsvAndShare(
                            context, businessName, periodLabel, summary, periodTxs
                        ).onFailure { statusMsg = it.localizedMessage }
                    },
                    modifier = Modifier.weight(1f).height(50.dp).testTag("export_csv_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Description, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(strings.exportCsv)
                }
            }
        }

        if (statusMsg != null) {
            item {
                Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(12.dp)) {
                    Text(statusMsg ?: "", color = LossRed, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun ReportRow(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall, color = color, fontWeight = FontWeight.Bold)
    }
}
