package com.example.data

import kotlin.math.roundToLong

enum class CoachHorizon {
    TODAY, WEEK, MONTH
}

data class LocalAlert(
    val title: String,
    val detail: String,
    val isUrgent: Boolean
)

data class ForecastSnapshot(
    val hasEnoughData: Boolean,
    val historyDays: Int,
    val nextWeekSalesTzs: Long,
    val nextMonthSalesTzs: Long,
    val confidenceLabelSw: String,
    val confidenceLabelEn: String
)

data class BusinessAggregates(
    val distinctDays: Int,
    val totalIncomeTzs: Long,
    val totalExpenseTzs: Long,
    val profitLossTzs: Long,
    val profitMarginPct: Double,
    val incomeGrowthPct: Double?,
    val avgDailySales7dTzs: Long,
    val avgWeeklySales4wTzs: Long,
    val avgMonthlySales3mTzs: Long,
    val topExpenseCategory: String?,
    val topExpenseSharePct: Double,
    val bestDayDate: String?,
    val bestDaySalesTzs: Long,
    val overdueDebtsCount: Int,
    val overdueDebtsTotalTzs: Long,
    val lowStockCount: Int,
    val forecast: ForecastSnapshot,
    val alerts: List<LocalAlert>
) {
    /**
     * Privacy-safe aggregate summary sent to Gemini.
     * Contains ONLY computed numeric metrics and category names — NEVER personal names,
     * emails, phone numbers, or customer identifiers.
     */
    fun toPromptContext(horizon: CoachHorizon, isSwahili: Boolean): String {
        val horizonLabel = when (horizon) {
            CoachHorizon.TODAY -> if (isSwahili) "Leo" else "Today"
            CoachHorizon.WEEK -> if (isSwahili) "Wiki" else "This Week"
            CoachHorizon.MONTH -> if (isSwahili) "Mwezi" else "This Month"
        }
        return buildString {
            appendLine("Period: $horizonLabel")
            appendLine("HistoryDays: $distinctDays")
            appendLine("TotalIncome_TZS: $totalIncomeTzs")
            appendLine("TotalExpense_TZS: $totalExpenseTzs")
            appendLine("NetProfitLoss_TZS: $profitLossTzs")
            appendLine("ProfitMargin_Pct: ${"%.1f".format(profitMarginPct)}")
            appendLine("IncomeGrowthVsPrev_Pct: ${incomeGrowthPct?.let { "%.1f".format(it) } ?: "N/A"}")
            appendLine("MovingAvg7DaySales_TZS: $avgDailySales7dTzs")
            appendLine("MovingAvg4WeekSales_TZS: $avgWeeklySales4wTzs")
            appendLine("MovingAvg3MonthSales_TZS: $avgMonthlySales3mTzs")
            appendLine("TopExpenseCategory: ${topExpenseCategory ?: "None"} (${"%.1f".format(topExpenseSharePct)}%)")
            appendLine("BestSalesDay: ${bestDayDate ?: "None"} ($bestDaySalesTzs TZS)")
            appendLine("OverdueDebtsCount: $overdueDebtsCount (Total: $overdueDebtsTotalTzs TZS)")
            appendLine("LowStockItemsCount: $lowStockCount")
            if (forecast.hasEnoughData) {
                appendLine("ForecastNextWeekSales_TZS: ${forecast.nextWeekSalesTzs}")
                appendLine("ForecastNextMonthSales_TZS: ${forecast.nextMonthSalesTzs}")
                appendLine("ForecastConfidence: ${if (isSwahili) forecast.confidenceLabelSw else forecast.confidenceLabelEn}")
            } else {
                appendLine("Forecast: Not enough data (<14 days of history)")
            }
        }
    }
}

object BusinessAnalytics {
    const val MIN_DAYS_FOR_FORECAST = 14

    fun compute(
        transactions: List<TransactionRecord>,
        summary: DashboardSummary,
        isSwahili: Boolean
    ): BusinessAggregates {
        // Never count capital/loans or non-business items as sales income
        val businessTxs = transactions.filter { it.status != "capital_loan" && it.status != "not_business" }
        val incomeTxs = businessTxs.filter { it.type == "income" && it.date.isNotBlank() }
        val expenseTxs = businessTxs.filter { it.type == "expense" && it.date.isNotBlank() }

        val dailyIncome = incomeTxs.groupBy { it.date }.mapValues { (_, list) -> list.sumOf { it.amount.roundToLong() } }
        val distinctDays = businessTxs.map { it.date }.filter { it.isNotBlank() }.toSet().size

        val totalIncome = summary.totalIncome.roundToLong()
        val totalExpense = summary.totalExpense.roundToLong()
        val net = totalIncome - totalExpense
        val margin = if (totalIncome > 0L) (net.toDouble() / totalIncome.toDouble()) * 100.0 else 0.0
        val prevIncome = summary.previousIncome.roundToLong()
        val growthPct = if (prevIncome > 0L) ((totalIncome - prevIncome).toDouble() / prevIncome.toDouble()) * 100.0 else null

        // Moving averages from distinct daily/weekly/monthly buckets
        val sortedDates = dailyIncome.keys.sorted()
        val last7 = sortedDates.takeLast(7).mapNotNull { dailyIncome[it] }
        val avgDaily7 = if (last7.isNotEmpty()) last7.sum() / last7.size else 0L

        val allDailySorted = sortedDates.mapNotNull { dailyIncome[it] }
        val last28 = allDailySorted.takeLast(28)
        val avgWeekly4 = if (last28.isNotEmpty()) (last28.sum() * 7L) / last28.size.coerceAtLeast(1) else avgDaily7 * 7L

        val monthlyTotals = incomeTxs
            .filter { it.date.length >= 7 }
            .groupBy { it.date.substring(0, 7) }
            .toSortedMap()
            .values
            .map { list -> list.sumOf { it.amount.roundToLong() } }
        val last3m = monthlyTotals.takeLast(3)
        val avgMonthly3 = if (last3m.isNotEmpty()) last3m.sum() / last3m.size else avgDaily7 * 30L

        val topExpenseEntry = summary.expenseByCategory.maxByOrNull { it.value }
        val topExpShare = if (totalExpense > 0L && topExpenseEntry != null) {
            (topExpenseEntry.value / totalExpense.toDouble()) * 100.0
        } else 0.0

        val bestDayEntry = dailyIncome.maxByOrNull { it.value }

        val overdueCount = summary.overdueLiabilities.size
        val overdueTotal = summary.overdueLiabilities.sumOf { it.balance.roundToLong() }
        val lowStockCount = summary.lowStockAssets.size

        // Forecast requires at least 14 distinct days of transaction history
        val hasEnoughData = distinctDays >= MIN_DAYS_FOR_FORECAST
        val (confSw, confEn) = when {
            distinctDays >= 60 -> "Juu" to "High"
            distinctDays >= 30 -> "Wastani" to "Medium"
            else -> "Chini" to "Low"
        }
        val forecast = if (hasEnoughData) {
            ForecastSnapshot(
                hasEnoughData = true,
                historyDays = distinctDays,
                nextWeekSalesTzs = avgDaily7 * 7L,
                nextMonthSalesTzs = avgDaily7 * 30L,
                confidenceLabelSw = confSw,
                confidenceLabelEn = confEn
            )
        } else {
            ForecastSnapshot(
                hasEnoughData = false,
                historyDays = distinctDays,
                nextWeekSalesTzs = 0L,
                nextMonthSalesTzs = 0L,
                confidenceLabelSw = "Chini",
                confidenceLabelEn = "Low"
            )
        }

        // Deterministic local alerts (never computed by AI)
        val alerts = buildList {
            if (totalExpense > totalIncome && (totalIncome > 0L || totalExpense > 0L)) {
                add(
                    LocalAlert(
                        title = if (isSwahili) "Gharama ni kubwa kuliko mapato" else "Expenses exceed income",
                        detail = if (isSwahili)
                            "Hasara ya TZS ${FormatUtils.formatTzs((totalExpense - totalIncome).toDouble()).removePrefix("TZS ")}"
                        else
                            "Net loss of ${FormatUtils.formatTzs((totalExpense - totalIncome).toDouble())}",
                        isUrgent = true
                    )
                )
            }
            if (topExpenseEntry != null && topExpShare >= 50.0) {
                add(
                    LocalAlert(
                        title = if (isSwahili) "Matumizi makubwa: ${topExpenseEntry.key}" else "High spending: ${topExpenseEntry.key}",
                        detail = if (isSwahili)
                            "Ni ${"%.0f".format(topExpShare)}% ya gharama zote."
                        else
                            "Accounts for ${"%.0f".format(topExpShare)}% of all expenses.",
                        isUrgent = topExpShare >= 65.0
                    )
                )
            }
            if (overdueCount > 0) {
                add(
                    LocalAlert(
                        title = if (isSwahili) "Madeni yaliyochelewa ($overdueCount)" else "Overdue debts ($overdueCount)",
                        detail = FormatUtils.formatTzs(overdueTotal.toDouble()),
                        isUrgent = true
                    )
                )
            }
            if (lowStockCount > 0) {
                add(
                    LocalAlert(
                        title = if (isSwahili) "Bidhaa zilizopungua stoo ($lowStockCount)" else "Low stock items ($lowStockCount)",
                        detail = if (isSwahili) "Ongeza mzigo mapema." else "Consider restocking soon.",
                        isUrgent = false
                    )
                )
            }
            if (growthPct != null && growthPct <= -15.0) {
                add(
                    LocalAlert(
                        title = if (isSwahili) "Mauzo yameshuka (${"%.0f".format(growthPct)}%)" else "Sales dropped (${"%.0f".format(growthPct)}%)",
                        detail = if (isSwahili) "Linganisha na kipindi kilichopita." else "Compared to the previous period.",
                        isUrgent = true
                    )
                )
            }
        }

        return BusinessAggregates(
            distinctDays = distinctDays,
            totalIncomeTzs = totalIncome,
            totalExpenseTzs = totalExpense,
            profitLossTzs = net,
            profitMarginPct = margin,
            incomeGrowthPct = growthPct,
            avgDailySales7dTzs = avgDaily7,
            avgWeeklySales4wTzs = avgWeekly4,
            avgMonthlySales3mTzs = avgMonthly3,
            topExpenseCategory = topExpenseEntry?.key,
            topExpenseSharePct = topExpShare,
            bestDayDate = bestDayEntry?.key,
            bestDaySalesTzs = bestDayEntry?.value ?: 0L,
            overdueDebtsCount = overdueCount,
            overdueDebtsTotalTzs = overdueTotal,
            lowStockCount = lowStockCount,
            forecast = forecast,
            alerts = alerts
        )
    }
}
