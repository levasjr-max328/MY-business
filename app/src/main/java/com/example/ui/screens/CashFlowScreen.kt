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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BiasharaStrings
import com.example.data.DashboardSummary
import com.example.data.FormatUtils
import com.example.ui.components.IncomeExpenseBarChart
import com.example.ui.components.MetricCard
import com.example.ui.components.ProfitTrendLineChart
import com.example.ui.theme.LossRed
import com.example.ui.theme.OceanSecondary
import com.example.ui.theme.ProfitGreen

@Composable
fun CashFlowScreen(
    summary: DashboardSummary,
    strings: BiasharaStrings
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Text(strings.cashFlow, style = MaterialTheme.typography.headlineMedium) }

        item {
            MetricCard(
                title = strings.cashBalance,
                value = FormatUtils.formatTzs(summary.cashBalance),
                subtitle = if (summary.profitLoss >= 0) "↑ ${strings.profit}" else "↓ ${strings.loss}",
                icon = Icons.Rounded.AccountBalanceWallet,
                accentColor = if (summary.cashBalance >= 0) OceanSecondary else LossRed,
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(strings.incomeVsExpense, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    IncomeExpenseBarChart(
                        data = summary.monthlyCashFlow,
                        incomeLabel = strings.income,
                        expenseLabel = strings.expense
                    )
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(strings.profitTrend, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    ProfitTrendLineChart(data = summary.monthlyCashFlow)
                }
            }
        }

        item {
            Text(strings.paymentMethod, style = MaterialTheme.typography.titleMedium)
        }

        if (summary.cashByPaymentMethod.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Text(
                        text = strings.emptyTransactions,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(summary.cashByPaymentMethod.entries.toList()) { (method, net) ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            androidx.compose.material3.Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = OceanSecondary)
                            Text(method, style = MaterialTheme.typography.titleSmall)
                        }
                        Text(
                            text = FormatUtils.formatTzs(net, includeSign = true),
                            style = MaterialTheme.typography.titleSmall,
                            color = if (net >= 0) ProfitGreen else LossRed,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}
