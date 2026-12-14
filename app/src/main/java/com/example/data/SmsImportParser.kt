package com.example.data

/**
 * Parses Tanzanian mobile money confirmation SMS messages (M-Pesa, Mixx by Yas, Airtel Money)
 * into pending imported transactions with reference ID deduplication.
 * Uses paste/share input to avoid broad READ_SMS permission restrictions.
 */
object SmsImportParser {

    data class ParsedSms(
        val referenceId: String,
        val type: String, // "income" | "expense"
        val amount: Double,
        val provider: String,
        val counterparty: String,
        val date: String,
        val rawNote: String
    )

    private val refRegex = Regex("""\b([A-Z0-9]{8,14})\b""")
    private val tzsAmountRegex = Regex("""(?:Tsh|TZS|Ksh)\.?\s*([0-9]{1,3}(?:,[0-9]{3})*(?:\.[0-9]{1,2})?|[0-9]+(?:\.[0-9]{1,2})?)""", RegexOption.IGNORE_CASE)
    private val commaAmountRegex = Regex("""\b([0-9]{1,3}(?:,[0-9]{3})+(?:\.[0-9]{1,2})?)\b""")
    private val fromRegex = Regex("""(?:kutoka kwa|from|kutoka)\s+([A-Za-z0-9\s\.\-\(\)\+]{3,45})""", RegexOption.IGNORE_CASE)
    private val toRegex = Regex("""(?:kwenda kwa|to|paid to|umelipa kwa)\s+([A-Za-z0-9\s\.\-\(\)\+]{3,45})""", RegexOption.IGNORE_CASE)

    fun parse(smsText: String, fallbackDate: String = FormatUtils.todayIso()): ParsedSms? {
        val text = smsText.trim()
        if (text.length < 10) return null

        val lower = text.lowercase()
        val provider = when {
            lower.contains("m-pesa") || lower.contains("mpesa") || lower.contains("vodacom") -> "M-Pesa"
            lower.contains("mixx") || lower.contains("tigo") || lower.contains("yas") -> "Mixx by Yas"
            lower.contains("airtel") -> "Airtel Money"
            lower.contains("halopesa") || lower.contains("halotel") -> "HaloPesa"
            else -> "M-Pesa"
        }

        val isIncoming = lower.contains("umepokea") ||
            lower.contains("received") ||
            lower.contains("imeingia") ||
            lower.contains("credited")

        val isOutgoing = lower.contains("umetuma") ||
            lower.contains("umelipa") ||
            lower.contains("sent") ||
            lower.contains("paid") ||
            lower.contains("debited")

        val type = when {
            isIncoming && !isOutgoing -> "income"
            isOutgoing && !isIncoming -> "expense"
            isIncoming -> "income"
            else -> "income"
        }

        val amountMatch = tzsAmountRegex.find(text) ?: commaAmountRegex.find(text) ?: return null
        val amount = amountMatch.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
        if (amount <= 0.0) return null

        val refCandidate = refRegex.findAll(text)
            .map { it.value }
            .firstOrNull { token -> token.any(Char::isDigit) && token.any(Char::isLetter) }
            ?: "SMS-${text.hashCode().toUInt().toString(16).uppercase().take(8)}"

        val partyMatch = if (type == "income") fromRegex.find(text) else toRegex.find(text)
        val counterparty = partyMatch?.groupValues?.getOrNull(1)
            ?.trim()
            ?.trimEnd('.', ',', ';')
            ?.take(80)
            ?.ifBlank { null }
            ?: provider

        return ParsedSms(
            referenceId = refCandidate.take(80),
            type = type,
            amount = amount,
            provider = provider,
            counterparty = counterparty,
            date = fallbackDate,
            rawNote = text.take(280)
        )
    }
}
