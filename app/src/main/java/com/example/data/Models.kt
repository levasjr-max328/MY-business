package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AppLanguage(val code: String) {
    SW("sw"),
    EN("en");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: SW
    }
}

enum class PeriodFilter {
    TODAY, WEEK, MONTH, YEAR, CUSTOM
}

enum class AppScreen {
    DASHBOARD, TRANSACTIONS, PAYMENT_ACCOUNTS, REVIEW_INBOX, SIMULATE_PAYMENT, CAPITAL, ASSETS, LIABILITIES, CASH_FLOW, REPORTS, SETTINGS, PRIVACY_POLICY, AI_COACH
}

object TransactionCategories {
    val income = listOf("Mauzo", "Huduma", "Njia zingine")
    val expense = listOf(
        "Gharama za Uendeshaji",
        "Mishahara",
        "Kodi ya Pango",
        "Vifaa",
        "Other"
    )
    val paymentMethods = listOf(
        "Cash",
        "M-Pesa",
        "Mixx by Yas",
        "Tigo Pesa",
        "Airtel Money",
        "HaloPesa",
        "Bank"
    )
    val mobileProviders = listOf(
        "M-Pesa",
        "Mixx by Yas",
        "Airtel Money",
        "HaloPesa",
        "Bank"
    )
    val aggregators = listOf("ClickPesa", "Selcom", "AzamPay")
}

@Keep
@IgnoreExtraProperties
data class Business(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val name: String = "",
    val currency: String = "TZS",
    val language: String = "sw",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TransactionRecord(
    @DocumentId val id: String = "",
    val type: String = "income", // "income" | "expense"
    val amount: Double = 0.0,
    val category: String = "Mauzo",
    val date: String = "", // YYYY-MM-DD
    val paymentMethod: String = "Cash",
    val note: String? = null,
    val source: String = "manual", // "manual" | "auto"
    val status: String = "confirmed", // "confirmed" | "imported" | "capital_loan" | "not_business"
    val referenceId: String? = null,
    val counterparty: String? = null,
    val fee: Double? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaymentAccount(
    @DocumentId val id: String = "",
    val label: String = "",
    val provider: String = "M-Pesa",
    val accountNumber: String = "",
    val aggregator: String = "ClickPesa",
    val status: String = "connected", // "connected" | "pending" | "error"
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SenderRule(
    @DocumentId val id: String = "",
    val sender: String = "",
    val category: String = "Mauzo",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CapitalEntry(
    @DocumentId val id: String = "",
    val entryType: String = "investment", // "investment" | "withdrawal"
    val amount: Double = 0.0,
    val date: String = "", // YYYY-MM-DD
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AssetItem(
    @DocumentId val id: String = "",
    val name: String = "",
    val assetType: String = "stock", // "fixed" | "stock"
    val value: Double = 0.0,
    val quantity: Double = 0.0,
    val lowStockThreshold: Double? = null,
    val purchaseDate: String = "", // YYYY-MM-DD
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LiabilityPayment(
    val amount: Double = 0.0,
    val date: String = "",
    val note: String? = null
)

@Keep
@IgnoreExtraProperties
data class LiabilityItem(
    @DocumentId val id: String = "",
    val name: String = "",
    val liabilityType: String = "loan", // "loan" | "customer_debt" | "obligation"
    val amount: Double = 0.0,
    val amountPaid: Double = 0.0,
    val dueDate: String = "", // YYYY-MM-DD
    val status: String = "unpaid", // "unpaid" | "partly_paid" | "paid"
    val payments: List<Map<String, Any>> = emptyList(),
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val balance: Double get() = (amount - amountPaid).coerceAtLeast(0.0)
}

@Keep
@IgnoreExtraProperties
data class BusinessSettings(
    val language: String = "sw",
    val pinEnabled: Boolean = false,
    val pinHash: String? = null,
    val lowStockAlertEnabled: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class MonthlyCashFlow(
    val monthKey: String, // YYYY-MM
    val label: String,
    val income: Double,
    val expense: Double
) {
    val net: Double get() = income - expense
}

data class DashboardSummary(
    val totalIncome: Double = 0.0,
    val totalExpense: Double = 0.0,
    val previousIncome: Double = 0.0,
    val previousExpense: Double = 0.0,
    val totalCapital: Double = 0.0,
    val totalAssets: Double = 0.0,
    val totalLiabilities: Double = 0.0,
    val cashBalance: Double = 0.0, // Capital + Income - Expense (never mixes capital into profit!)
    val lowStockAssets: List<AssetItem> = emptyList(),
    val overdueLiabilities: List<LiabilityItem> = emptyList(),
    val upcomingLiabilities: List<LiabilityItem> = emptyList(),
    val expenseByCategory: Map<String, Double> = emptyMap(),
    val cashByPaymentMethod: Map<String, Double> = emptyMap(),
    val monthlyCashFlow: List<MonthlyCashFlow> = emptyList()
) {
    val profitLoss: Double get() = totalIncome - totalExpense
    val previousProfitLoss: Double get() = previousIncome - previousExpense
    val profitMarginPercent: Double
        get() = if (totalIncome > 0.0) (profitLoss / totalIncome) * 100.0 else 0.0
    val netWorth: Double get() = totalAssets + cashBalance - totalLiabilities
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
