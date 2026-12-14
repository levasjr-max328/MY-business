package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PhonelinkSetup
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppScreen
import com.example.data.BiasharaStrings
import com.example.data.DashboardSummary
import com.example.data.FormatUtils
import com.example.data.PeriodFilter
import com.example.ui.components.ExpenseDonutChart
import com.example.ui.components.IncomeExpenseBarChart
import com.example.ui.components.MetricCard
import com.example.ui.components.PeriodSelectorRow
import com.example.ui.components.ProfitTrendLineChart
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.LossRed
import com.example.ui.theme.LossRedBg
import com.example.ui.theme.NeutralSlate
import com.example.ui.theme.OceanSecondary
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.ProfitGreenBg
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberBg

@Composable
fun DashboardScreen(
    businessName: String,
    summary: DashboardSummary,
    period: PeriodFilter,
    strings: BiasharaStrings,
    onSelectPeriod: (PeriodFilter) -> Unit,
    onAddIncome: () -> Unit,
    onAddExpense: () -> Unit,
    onNavigate: (AppScreen) -> Unit,
    pendingReviewCount: Int = 0,
    userDisplayName: String = ""
) {
    val profitLoss = summary.profitLoss
    val isProfit = profitLoss > 0.0
    val isLoss = profitLoss < 0.0
    val plColor = when {
        isProfit -> ProfitGreen
        isLoss -> LossRed
        else -> NeutralSlate
    }
    val plBg = when {
        isProfit -> ProfitGreenBg
        isLoss -> LossRedBg
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val plLabel = when {
        isProfit -> strings.profit
        isLoss -> strings.loss
        else -> strings.breakEven
    }

    val diff = profitLoss - summary.previousProfitLoss
    val compText = if (summary.previousIncome > 0 || summary.previousExpense > 0) {
        val sign = if (diff >= 0) "+" else ""
        "${sign}${FormatUtils.formatTzs(diff)} vs prev"
    } else null

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header greeting & business name
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (userDisplayName.isNotBlank()) {
                        val firstName = userDisplayName.trim().substringBefore(" ")
                        Text(
                            text = if (strings.isSwahili) "Habari, $firstName" else "Hello, $firstName",
                            style = MaterialTheme.typography.titleMedium,
                            color = EmeraldPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = businessName.ifBlank { strings.appName },
                        style = MaterialTheme.typography.headlineMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${strings.netWorth}: ${FormatUtils.formatTzs(summary.netWorth)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Period selector
        item {
            PeriodSelectorRow(
                selected = period,
                strings = strings,
                onSelect = onSelectPeriod
            )
        }

        // Hero Faida / Hasara Banner
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profit_loss_hero_card"),
                shape = RoundedCornerShape(24.dp),
                color = plBg,
                tonalElevation = 1.dp
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (isLoss) Icons.AutoMirrored.Rounded.TrendingDown else Icons.AutoMirrored.Rounded.TrendingUp,
                                contentDescription = plLabel,
                                tint = plColor,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = plLabel,
                                style = MaterialTheme.typography.titleMedium,
                                color = plColor,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = plColor.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "${String.format("%.1f", summary.profitMarginPercent)}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = plColor,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = FormatUtils.formatTzs(profitLoss),
                        style = MaterialTheme.typography.displaySmall,
                        color = plColor,
                        fontWeight = FontWeight.ExtraBold
                    )
                    if (isLoss) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = strings.lossWarningNote,
                            style = MaterialTheme.typography.bodyMedium,
                            color = LossRed,
                            fontWeight = FontWeight.Medium
                        )
                    } else if (compText != null) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = compText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Quick Add Buttons
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onAddIncome,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("quick_add_income_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ProfitGreen)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = strings.income,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1
                    )
                }
                Button(
                    onClick = onAddExpense,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("quick_add_expense_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = LossRed)
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = strings.expense,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1
                    )
                }
            }
        }

        // Top Metric Cards Grid (Income, Expenses, Cash Balance, Capital)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricCard(
                    title = strings.income,
                    value = FormatUtils.formatTzs(summary.totalIncome),
                    icon = Icons.AutoMirrored.Rounded.TrendingUp,
                    accentColor = ProfitGreen,
                    modifier = Modifier.weight(1f)
                )
                MetricCard(
                    title = strings.expense,
                    value = FormatUtils.formatTzs(summary.totalExpense),
                    icon = Icons.AutoMirrored.Rounded.TrendingDown,
                    accentColor = LossRed,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricCard(
                    title = strings.cashBalance,
                    value = FormatUtils.formatTzs(summary.cashBalance),
                    icon = Icons.Rounded.AccountBalanceWallet,
                    accentColor = OceanSecondary,
                    modifier = Modifier.weight(1f)
                )
                MetricCard(
                    title = strings.capital,
                    value = FormatUtils.formatTzs(summary.totalCapital),
                    icon = Icons.Rounded.Savings,
                    accentColor = EmeraldPrimary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Alerts Section
        val hasAlerts = isLoss || summary.overdueLiabilities.isNotEmpty() || summary.lowStockAssets.isNotEmpty()
        if (hasAlerts) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = WarningAmberBg)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = strings.alerts,
                                tint = WarningAmber,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = strings.alerts,
                                style = MaterialTheme.typography.titleSmall,
                                color = Color(0xFF92400E)
                            )
                        }
                        if (isLoss) {
                            Text(
                                text = "• ${strings.loss}: ${strings.lossWarningNote}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF7F1D1D)
                            )
                        }
                        if (summary.overdueLiabilities.isNotEmpty()) {
                            Text(
                                text = "• ${strings.overdue}: ${summary.overdueLiabilities.size} (${strings.liabilities})",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF7F1D1D),
                                modifier = Modifier.clickable { onNavigate(AppScreen.LIABILITIES) }
                            )
                        }
                        if (summary.lowStockAssets.isNotEmpty()) {
                            Text(
                                text = "• ${strings.lowStock}: ${summary.lowStockAssets.joinToString { it.name }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF92400E),
                                modifier = Modifier.clickable { onNavigate(AppScreen.ASSETS) }
                            )
                        }
                    }
                }
            }
        }

        // Module Quick Links (Mtaji, Mali, Madeni, Cash Flow, Ripoti)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModuleChipCard(strings.capital, Icons.Rounded.Savings, EmeraldPrimary, Modifier.weight(1f)) {
                        onNavigate(AppScreen.CAPITAL)
                    }
                    ModuleChipCard(strings.assets, Icons.Rounded.Inventory2, OceanSecondary, Modifier.weight(1f)) {
                        onNavigate(AppScreen.ASSETS)
                    }
                    ModuleChipCard(strings.liabilities, Icons.Rounded.CreditCard, LossRed, Modifier.weight(1f)) {
                        onNavigate(AppScreen.LIABILITIES)
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModuleChipCard(strings.cashFlow, Icons.Rounded.SwapHoriz, Color(0xFF0D9488), Modifier.weight(1f)) {
                        onNavigate(AppScreen.CASH_FLOW)
                    }
                    ModuleChipCard(strings.reports, Icons.Rounded.Assessment, GoldAccent, Modifier.weight(1f)) {
                        onNavigate(AppScreen.REPORTS)
                    }
                    ModuleChipCard(strings.settings, Icons.Rounded.AccountBalance, NeutralSlate, Modifier.weight(1f)) {
                        onNavigate(AppScreen.SETTINGS)
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModuleChipCard(
                        strings.connectPaymentsShort,
                        Icons.Rounded.PhonelinkSetup,
                        EmeraldPrimary,
                        Modifier.weight(1f)
                    ) { onNavigate(AppScreen.PAYMENT_ACCOUNTS) }
                    ModuleChipCard(
                        if (pendingReviewCount > 0) "${strings.reviewInbox} ($pendingReviewCount)" else strings.reviewInbox,
                        Icons.Rounded.Inbox,
                        OceanSecondary,
                        Modifier.weight(1f)
                    ) { onNavigate(AppScreen.REVIEW_INBOX) }
                }
            }
        }

        // Income vs Expenses Bar Chart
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

        // Expense Breakdown Donut Chart
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(strings.expenseBreakdown, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))
                    ExpenseDonutChart(
                        breakdown = summary.expenseByCategory,
                        emptyText = strings.emptyTransactions
                    )
                }
            }
        }

        // Profit Trend Line Chart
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

        // Capital & Loan exclusion transparency note
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Box(
                    modifier = Modifier
                        .background(
                            Brush.horizontalGradient(
                                listOf(EmeraldPrimary.copy(alpha = 0.08f), OceanSecondary.copy(alpha = 0.08f))
                            )
                        )
                        .padding(12.dp)
                ) {
                    Text(
                        text = strings.capitalNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun ModuleChipCard(
    label: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = color, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
