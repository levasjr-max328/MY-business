package com.example.data

import com.example.BuildConfig
import java.security.MessageDigest
import java.util.TreeMap
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Local ClickPesa webhook simulator & parser using the official payload shape:
 * { event, data: { id, status, paymentReference, paymentPhoneNumber, orderReference,
 *   collectedAmount (string), collectedCurrency, message, channel, createdAt, updatedAt,
 *   customer: { customerName, customerEmail, customerPhoneNumber } } }
 *
 * Strictly enabled ONLY when APP_ENV == "development" (debug builds).
 */
object ClickPesaWebhookSimulator {

    const val TEST_CHECKSUM_KEY = "TEST_CLICKPESA_CHECKSUM_KEY_DEV_ONLY"

    fun isEnabled(appEnv: String = BuildConfig.APP_ENV): Boolean =
        appEnv.equals("development", ignoreCase = true)

    data class Customer(
        val customerName: String = "",
        val customerEmail: String = "",
        val customerPhoneNumber: String = ""
    )

    data class PaymentData(
        val id: String,
        val status: String = "SUCCESS",
        val paymentReference: String = "",
        val paymentPhoneNumber: String = "",
        val orderReference: String = "",
        val collectedAmount: String = "50000",
        val collectedCurrency: String = "TZS",
        val message: String = "Payment received",
        val channel: String = "M-PESA",
        val createdAt: String = "${FormatUtils.todayIso()}T10:00:00Z",
        val updatedAt: String = "${FormatUtils.todayIso()}T10:00:00Z",
        val customer: Customer = Customer()
    )

    data class WebhookPayload(
        val event: String = "PAYMENT RECEIVED",
        val data: PaymentData
    ) {
        /** Canonical sorted JSON matching ClickPesa checksum signing shape. */
        fun toCanonicalJson(): String {
            val custMap = TreeMap<String, String>()
            custMap["customerEmail"] = data.customer.customerEmail
            custMap["customerName"] = data.customer.customerName
            custMap["customerPhoneNumber"] = data.customer.customerPhoneNumber
            val custJson = "{" + custMap.entries.joinToString(",") { (k, v) -> "\"$k\":\"${escapeJson(v)}\"" } + "}"

            val dataMap = TreeMap<String, String>()
            dataMap["channel"] = "\"${escapeJson(data.channel)}\""
            dataMap["collectedAmount"] = "\"${escapeJson(data.collectedAmount)}\""
            dataMap["collectedCurrency"] = "\"${escapeJson(data.collectedCurrency)}\""
            dataMap["createdAt"] = "\"${escapeJson(data.createdAt)}\""
            dataMap["customer"] = custJson
            dataMap["id"] = "\"${escapeJson(data.id)}\""
            dataMap["message"] = "\"${escapeJson(data.message)}\""
            dataMap["orderReference"] = "\"${escapeJson(data.orderReference)}\""
            dataMap["paymentPhoneNumber"] = "\"${escapeJson(data.paymentPhoneNumber)}\""
            dataMap["paymentReference"] = "\"${escapeJson(data.paymentReference)}\""
            dataMap["status"] = "\"${escapeJson(data.status)}\""
            dataMap["updatedAt"] = "\"${escapeJson(data.updatedAt)}\""
            val dataJson = "{" + dataMap.entries.joinToString(",") { (k, v) -> "\"$k\":$v" } + "}"

            return "{\"data\":$dataJson,\"event\":\"${escapeJson(event)}\"}"
        }
    }

    data class WebhookHttpRequest(
        val endpointPath: String, // /api/payments/webhook/:businessId
        val bodyJson: String,
        val checksumHeader: String
    )

    data class WebhookHttpResponse(
        val statusCode: Int,
        val message: String,
        val duplicate: Boolean = false,
        val ignoredEvent: Boolean = false,
        val event: WebhookEvent? = null
    )

    data class SimulatorTestResult(
        val name: String,
        val passed: Boolean,
        val detail: String
    )

    private fun escapeJson(s: String): String =
        s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r")

    /** Extracts a string field from a JSON object segment. */
    private fun extractString(json: String, key: String): String? {
        val regex = Regex(""""${Regex.escape(key)}"\s*:\s*"([^"\\]*(?:\\.[^"\\]*)*)"""")
        return regex.find(json)?.groupValues?.getOrNull(1)
    }

    /** Extracts the inner object string for keys like "data" or "customer". */
    private fun extractObject(json: String, key: String): String? {
        val marker = "\"$key\""
        val keyIdx = json.indexOf(marker)
        if (keyIdx < 0) return null
        val braceStart = json.indexOf('{', keyIdx + marker.length)
        if (braceStart < 0) return null
        var depth = 0
        var inString = false
        var escaped = false
        for (i in braceStart until json.length) {
            val ch = json[i]
            if (escaped) {
                escaped = false
                continue
            }
            if (ch == '\\') {
                escaped = true
                continue
            }
            if (ch == '"') {
                inString = !inString
                continue
            }
            if (!inString) {
                if (ch == '{') depth++
                else if (ch == '}') {
                    depth--
                    if (depth == 0) return json.substring(braceStart, i + 1)
                }
            }
        }
        return null
    }

    fun mapChannelToPaymentMethod(channel: String): String {
        val c = channel.lowercase()
        return when {
            c.contains("m-pesa") || c.contains("mpesa") || c.contains("vodacom") -> "M-Pesa"
            c.contains("mixx") || c.contains("tigo") || c.contains("yas") -> "Mixx by Yas"
            c.contains("airtel") -> "Airtel Money"
            c.contains("halopesa") || c.contains("halotel") -> "HaloPesa"
            c.contains("bank") || c.contains("crdb") || c.contains("nmb") || c.contains("card") -> "Bank"
            else -> "M-Pesa"
        }
    }

    fun mapCreatedAtToDate(createdAt: String): String {
        val trimmed = createdAt.trim()
        return if (trimmed.length >= 10 && FormatUtils.isValidIsoDate(trimmed.substring(0, 10))) {
            trimmed.substring(0, 10)
        } else {
            FormatUtils.todayIso()
        }
    }

    /** Compute HMAC-SHA256 hex digest using the provided checksum key. */
    fun computeChecksum(canonicalPayload: String, checksumKey: String = TEST_CHECKSUM_KEY): String {
        val mac = Mac.getInstance("HmacSHA256")
        val keySpec = SecretKeySpec(checksumKey.toByteArray(Charsets.UTF_8), "HmacSHA256")
        mac.init(keySpec)
        val raw = mac.doFinal(canonicalPayload.toByteArray(Charsets.UTF_8))
        return raw.joinToString("") { "%02x".format(it) }
    }

    /** Constant-time verification to avoid timing attacks. */
    fun verifyChecksum(bodyJson: String, providedChecksum: String, checksumKey: String = TEST_CHECKSUM_KEY): Boolean {
        val expected = computeChecksum(bodyJson, checksumKey)
        return MessageDigest.isEqual(
            expected.lowercase().toByteArray(Charsets.UTF_8),
            providedChecksum.lowercase().toByteArray(Charsets.UTF_8)
        )
    }

    fun buildSignedRequest(businessId: String, payload: WebhookPayload): WebhookHttpRequest {
        val body = payload.toCanonicalJson()
        val checksum = computeChecksum(body)
        return WebhookHttpRequest(
            endpointPath = "/api/payments/webhook/$businessId",
            bodyJson = body,
            checksumHeader = checksum
        )
    }

    fun buildTamperedRequest(businessId: String, payload: WebhookPayload): WebhookHttpRequest {
        val validBody = payload.toCanonicalJson()
        val validChecksum = computeChecksum(validBody)
        val tamperedAmt = ((payload.data.collectedAmount.toDoubleOrNull() ?: 0.0) + 99999.0).toLong().toString()
        val tampered = payload.copy(data = payload.data.copy(collectedAmount = tamperedAmt)).toCanonicalJson()
        return WebhookHttpRequest(
            endpointPath = "/api/payments/webhook/$businessId",
            bodyJson = tampered,
            checksumHeader = validChecksum
        )
    }

    private fun logWarning(msg: String) {
        try {
            android.util.Log.w("ClickPesaWebhook", msg)
        } catch (_: Throwable) {
            // Safe no-op in plain JVM unit tests
            println("[ClickPesaWebhook] $msg")
        }
    }

    /**
     * Local equivalent of POST /api/payments/webhook/:businessId.
     * Enforces:
     * 1. dev-only guard (403 in production)
     * 2. checksum verification (401 on invalid signature)
     * 3. Always returns HTTP 200 quickly after verifying checksum
     * 4. Creates a transaction ONLY when event == "PAYMENT RECEIVED" && data.status == "SUCCESS"
     * 5. Uses data.id as idempotency key; logs unknown events without failing
     */
    fun handleWebhookPost(
        request: WebhookHttpRequest,
        existingReferenceIds: Set<String>,
        appEnv: String = BuildConfig.APP_ENV
    ): WebhookHttpResponse {
        if (!isEnabled(appEnv)) {
            return WebhookHttpResponse(
                statusCode = 403,
                message = "Webhook simulator disabled when APP_ENV=$appEnv"
            )
        }
        if (!verifyChecksum(request.bodyJson, request.checksumHeader)) {
            return WebhookHttpResponse(
                statusCode = 401,
                message = "Invalid ClickPesa checksum signature — rejected"
            )
        }

        val eventName = extractString(request.bodyJson, "event")?.trim().orEmpty()
        val dataJson = extractObject(request.bodyJson, "data")
        if (dataJson == null) {
            logWarning("Webhook missing data object for event='$eventName'")
            return WebhookHttpResponse(
                statusCode = 200,
                ignoredEvent = true,
                message = "Ignored malformed payload (missing data)"
            )
        }

        val status = extractString(dataJson, "status")?.trim().orEmpty()
        if (eventName != "PAYMENT RECEIVED" || status != "SUCCESS") {
            logWarning("Ignoring ClickPesa event='$eventName' status='$status'")
            return WebhookHttpResponse(
                statusCode = 200,
                ignoredEvent = true,
                message = "Acknowledged event='$eventName' status='$status' (no transaction created)"
            )
        }

        val dataId = extractString(dataJson, "id")?.trim().orEmpty()
        if (dataId.isEmpty()) {
            logWarning("PAYMENT RECEIVED missing data.id")
            return WebhookHttpResponse(
                statusCode = 200,
                ignoredEvent = true,
                message = "Acknowledged but missing data.id"
            )
        }

        // Idempotency key: data.id
        if (existingReferenceIds.any { it.equals(dataId, ignoreCase = true) }) {
            return WebhookHttpResponse(
                statusCode = 200,
                duplicate = true,
                message = "Duplicate data.id '$dataId' ignored (idempotent)"
            )
        }

        val amountStr = extractString(dataJson, "collectedAmount")?.trim().orEmpty()
        val amount = amountStr.replace(",", "").toDoubleOrNull() ?: 0.0
        if (amount <= 0.0) {
            logWarning("Invalid collectedAmount='$amountStr' for data.id=$dataId")
            return WebhookHttpResponse(
                statusCode = 200,
                ignoredEvent = true,
                message = "Acknowledged but invalid collectedAmount='$amountStr'"
            )
        }

        val channelRaw = extractString(dataJson, "channel").orEmpty()
        val paymentMethod = mapChannelToPaymentMethod(channelRaw)
        val createdAt = extractString(dataJson, "createdAt").orEmpty()
        val txDate = mapCreatedAtToDate(createdAt)
        val paymentPhone = extractString(dataJson, "paymentPhoneNumber").orEmpty()
        val paymentRef = extractString(dataJson, "paymentReference").orEmpty()
        val msg = extractString(dataJson, "message").orEmpty()

        val customerJson = extractObject(dataJson, "customer")
        val customerName = customerJson?.let { extractString(it, "customerName") }.orEmpty()
        val customerPhone = customerJson?.let { extractString(it, "customerPhoneNumber") }.orEmpty()
        val counterparty = customerName.ifBlank { customerPhone }.ifBlank { paymentPhone }.ifBlank { paymentMethod }

        val event = WebhookEvent(
            referenceId = dataId,
            type = "income",
            amount = amount,
            fee = 0.0,
            provider = paymentMethod,
            counterparty = counterparty,
            date = txDate,
            note = listOfNotNull(
                msg.ifBlank { null },
                if (paymentRef.isNotBlank()) "Ref: $paymentRef" else null
            ).joinToString(" • ").ifBlank { "ClickPesa PAYMENT RECEIVED ($dataId)" }
        )

        return WebhookHttpResponse(
            statusCode = 200,
            duplicate = false,
            ignoredEvent = false,
            message = "Accepted PAYMENT RECEIVED (${FormatUtils.formatTzs(amount)}) via $paymentMethod",
            event = event
        )
    }

    /** Executes the 5 self-contained simulator verification tests and returns pass/fail results. */
    fun runSelfTests(businessId: String = "biz_test"): List<SimulatorTestResult> {
        val seenRefs = mutableSetOf<String>()
        val results = mutableListOf<SimulatorTestResult>()

        val validPayload = WebhookPayload(
            event = "PAYMENT RECEIVED",
            data = PaymentData(
                id = "cp_tx_001",
                status = "SUCCESS",
                paymentReference = "PR-9988",
                paymentPhoneNumber = "255754111222",
                orderReference = "ORD-001",
                collectedAmount = "50000",
                collectedCurrency = "TZS",
                message = "Malipo ya bidhaa",
                channel = "M-PESA",
                createdAt = "2026-12-12T08:30:00Z",
                updatedAt = "2026-12-12T08:30:05Z",
                customer = Customer(
                    customerName = "Amina Juma",
                    customerEmail = "amina@example.com",
                    customerPhoneNumber = "255754111222"
                )
            )
        )
        val validReq = buildSignedRequest(businessId, validPayload)
        val res1 = handleWebhookPost(validReq, seenRefs, appEnv = "development")
        if (res1.event != null) seenRefs.add(res1.event.referenceId)
        results += SimulatorTestResult(
            name = "PAYMENT RECEIVED + SUCCESS → 200 income",
            passed = res1.statusCode == 200 && !res1.duplicate && res1.event?.amount == 50000.0 &&
                res1.event.referenceId == "cp_tx_001" && res1.event.provider == "M-Pesa",
            detail = "HTTP ${res1.statusCode}: ${res1.message}"
        )

        val replayRes = handleWebhookPost(validReq, seenRefs, appEnv = "development")
        results += SimulatorTestResult(
            name = "Replay same data.id → 200 idempotent",
            passed = replayRes.statusCode == 200 && replayRes.duplicate && replayRes.event == null,
            detail = "HTTP ${replayRes.statusCode}: ${replayRes.message}"
        )

        val unknownReq = buildSignedRequest(
            businessId,
            validPayload.copy(event = "SETTLEMENT_INITIATED", data = validPayload.data.copy(id = "cp_tx_002"))
        )
        val unknownRes = handleWebhookPost(unknownReq, seenRefs, appEnv = "development")
        results += SimulatorTestResult(
            name = "Unknown event → 200 acknowledged (no tx)",
            passed = unknownRes.statusCode == 200 && unknownRes.ignoredEvent && unknownRes.event == null,
            detail = "HTTP ${unknownRes.statusCode}: ${unknownRes.message}"
        )

        val tamperedReq = buildTamperedRequest(
            businessId,
            validPayload.copy(data = validPayload.data.copy(id = "cp_tx_003"))
        )
        val tamperedRes = handleWebhookPost(tamperedReq, seenRefs, appEnv = "development")
        results += SimulatorTestResult(
            name = "Tampered payload → 401 Unauthorized",
            passed = tamperedRes.statusCode == 401 && tamperedRes.event == null,
            detail = "HTTP ${tamperedRes.statusCode}: ${tamperedRes.message}"
        )

        val prodRes = handleWebhookPost(validReq, emptySet(), appEnv = "production")
        results += SimulatorTestResult(
            name = "Production mode → 403 disabled",
            passed = prodRes.statusCode == 403 && prodRes.event == null,
            detail = "HTTP ${prodRes.statusCode}: ${prodRes.message}"
        )

        return results
    }
}
