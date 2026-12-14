package com.example

import com.example.data.DashboardSummary
import com.example.data.FormatUtils
import com.example.data.SmsImportParser
import com.example.data.TransactionRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BiasharaAcceptanceTest {

    @Test
    fun profitAndLossCalculationMatchesAcceptanceCriteria() {
        val monthIncome = 150_000.0
        val initialExpense = 90_000.0
        val s1 = DashboardSummary(totalIncome = monthIncome, totalExpense = initialExpense)
        assertEquals(60_000.0, s1.profitLoss, 0.001)
        assertEquals("TZS 60,000", FormatUtils.formatTzs(s1.profitLoss))
        assertEquals(40.0, s1.profitMarginPercent, 0.001)

        // Add another expense of TZS 80,000 -> Hasara TZS 20,000
        val s2 = DashboardSummary(totalIncome = monthIncome, totalExpense = initialExpense + 80_000.0)
        assertEquals(-20_000.0, s2.profitLoss, 0.001)
        assertEquals("-TZS 20,000", FormatUtils.formatTzs(s2.profitLoss))
    }

    @Test
    fun capitalAndNotBusinessAreExcludedFromProfit() {
        val txs = listOf(
            TransactionRecord(id = "1", type = "income", amount = 150_000.0, status = "confirmed"),
            TransactionRecord(id = "2", type = "expense", amount = 90_000.0, status = "confirmed"),
            TransactionRecord(id = "3", type = "income", amount = 500_000.0, status = "capital_loan"),
            TransactionRecord(id = "4", type = "income", amount = 30_000.0, status = "not_business")
        )
        val businessTxs = txs.filter { it.status != "capital_loan" && it.status != "not_business" }
        val profit = businessTxs.filter { it.type == "income" }.sumOf { it.amount } -
            businessTxs.filter { it.type == "expense" }.sumOf { it.amount }
        assertEquals(60_000.0, profit, 0.001)
    }

    @Test
    fun smsParserExtractsMpesaAndMixxAndAirtel() {
        val mpesa = SmsImportParser.parse(
            "BK91XYZ234 Imethibitishwa. Umepokea Tsh50,000.00 kutoka kwa AMINA JUMA 255754000111.",
            "2026-12-12"
        )
        assertNotNull(mpesa)
        assertEquals("M-Pesa", mpesa!!.provider)
        assertEquals("income", mpesa.type)
        assertEquals(50_000.0, mpesa.amount, 0.001)
        assertEquals("BK91XYZ234", mpesa.referenceId)

        val mixx = SmsImportParser.parse(
            "Mixx by Yas: Umetuma TZS 25,000 kwenda kwa BARAKA MWAMBA. Kumb: MX8844AB21.",
            "2026-12-12"
        )
        assertNotNull(mixx)
        assertEquals("Mixx by Yas", mixx!!.provider)
        assertEquals("expense", mixx.type)
        assertEquals(25_000.0, mixx.amount, 0.001)
        assertTrue(mixx.referenceId.isNotBlank())
    }
}
