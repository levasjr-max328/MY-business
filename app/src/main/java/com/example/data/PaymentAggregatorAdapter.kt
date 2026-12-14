package com.example.data

/**
 * Clean adapter interface for Tanzanian payment aggregators (ClickPesa, Selcom, AzamPay).
 * API secrets belong ONLY in server-side Cloud Functions Secret Manager — never in client code.
 */
data class WebhookEvent(
    val referenceId: String,
    val type: String, // "income" | "expense"
    val amount: Double,
    val fee: Double,
    val provider: String,
    val counterparty: String,
    val date: String,
    val note: String
)

interface PaymentAggregatorAdapter {
    val name: String
    fun createSandboxDemoEvent(provider: String, referenceId: String, amount: Double = 50000.0): WebhookEvent
}

class ClickPesaAdapter : PaymentAggregatorAdapter {
    override val name: String = "ClickPesa"
    override fun createSandboxDemoEvent(provider: String, referenceId: String, amount: Double) = WebhookEvent(
        referenceId = referenceId,
        type = "income",
        amount = amount,
        fee = 500.0,
        provider = provider,
        counterparty = "Amina Juma (0754 *** 219)",
        date = FormatUtils.todayIso(),
        note = "Sandbox ClickPesa webhook ($referenceId)"
    )
}

class SelcomAdapter : PaymentAggregatorAdapter {
    override val name: String = "Selcom"
    override fun createSandboxDemoEvent(provider: String, referenceId: String, amount: Double) = WebhookEvent(
        referenceId = referenceId,
        type = "income",
        amount = amount,
        fee = 450.0,
        provider = provider,
        counterparty = "Baraka Mwamba (0713 *** 884)",
        date = FormatUtils.todayIso(),
        note = "Sandbox Selcom webhook ($referenceId)"
    )
}

class AzamPayAdapter : PaymentAggregatorAdapter {
    override val name: String = "AzamPay"
    override fun createSandboxDemoEvent(provider: String, referenceId: String, amount: Double) = WebhookEvent(
        referenceId = referenceId,
        type = "income",
        amount = amount,
        fee = 400.0,
        provider = provider,
        counterparty = "Neema Kassim (0682 *** 410)",
        date = FormatUtils.todayIso(),
        note = "Sandbox AzamPay webhook ($referenceId)"
    )
}

object AggregatorRegistry {
    private val adapters: Map<String, PaymentAggregatorAdapter> = mapOf(
        "ClickPesa" to ClickPesaAdapter(),
        "Selcom" to SelcomAdapter(),
        "AzamPay" to AzamPayAdapter()
    )

    fun forName(name: String): PaymentAggregatorAdapter = adapters[name] ?: ClickPesaAdapter()
}
