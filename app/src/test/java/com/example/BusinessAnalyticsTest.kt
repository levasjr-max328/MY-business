package com.example

import com.example.data.BusinessAnalytics
import com.example.data.CoachHorizon
import com.example.data.DashboardSummary
import com.example.data.LiabilityItem
import com.example.data.TransactionRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BusinessAnalyticsTest {

    @Test
    fun forecastRequiresAtLeast14Days() {
        val txs = (1..10).map { day ->
            TransactionRecord(
                id = "t$day",
                type = "income",
                amount = 10000.0,
                category = "Mauzo",
                date = "2026-12-%02d".format(day)
            )
        }
        val summary = DashboardSummary(totalIncome = 100000.0, totalExpense = 40000.0)
        val agg = BusinessAnalytics.compute(txs, summary, isSwahili = true)
        assertFalse(agg.forecast.hasEnoughData)
        assertEquals(10, agg.forecast.historyDays)
    }

    @Test
    fun forecastWorksWith15DaysAndConfidenceIsLow() {
        val txs = (1..15).map { day ->
            TransactionRecord(
                id = "t$day",
                type = "income",
                amount = 20000.0,
                category = "Mauzo",
                date = "2026-12-%02d".format(day)
            )
        }
        val summary = DashboardSummary(totalIncome = 300000.0, totalExpense = 100000.0, previousIncome = 200000.0)
        val agg = BusinessAnalytics.compute(txs, summary, isSwahili = true)
        assertTrue(agg.forecast.hasEnoughData)
        assertEquals(20000L, agg.avgDailySales7dTzs)
        assertEquals(140000L, agg.forecast.nextWeekSalesTzs)
        assertEquals("Chini", agg.forecast.confidenceLabelSw)
        assertEquals(50.0, agg.incomeGrowthPct!!, 0.01)
    }

    @Test
    fun alertsAndPrivacySafeContextWork() {
        val txs = listOf(
            TransactionRecord(
                id = "c1",
                type = "income",
                amount = 500000.0,
                category = "Mtaji",
                date = "2026-12-01",
                status = "capital_loan"
            ),
            TransactionRecord(
                id = "i1",
                type = "income",
                amount = 50000.0,
                category = "Mauzo",
                date = "2026-12-02",
                counterparty = "owner@secret.com +255712345678"
            )
        )
        val summary = DashboardSummary(
            totalIncome = 50000.0,
            totalExpense = 90000.0,
            expenseByCategory = mapOf("Kodi ya Pango" to 60000.0, "Vifaa" to 30000.0),
            overdueLiabilities = listOf(
                LiabilityItem(id = "d1", name = "Mkopo", amount = 100000.0, amountPaid = 40000.0)
            )
        )
        val agg = BusinessAnalytics.compute(txs, summary, isSwahili = true)
        assertEquals(1, agg.distinctDays) // capital_loan excluded
        assertTrue(agg.alerts.any { it.title.contains("Gharama") })
        assertTrue(agg.alerts.any { it.title.contains("Madeni") })

        val prompt = agg.toPromptContext(CoachHorizon.MONTH, isSwahili = true)
        assertFalse(prompt.contains("owner@secret.com"))
        assertFalse(prompt.contains("255712345678"))
        assertTrue(prompt.contains("TotalIncome_TZS: 50000"))
    }
}
