package com.example

import com.example.data.ClickPesaWebhookSimulator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClickPesaWebhookSimulatorTest {

    private fun samplePayload(
        event: String = "PAYMENT RECEIVED",
        id: String = "cp_tx_100",
        status: String = "SUCCESS",
        amount: String = "50000",
        channel: String = "MIXX BY YAS",
        createdAt: String = "2026-12-12T10:15:00Z"
    ) = ClickPesaWebhookSimulator.WebhookPayload(
        event = event,
        data = ClickPesaWebhookSimulator.PaymentData(
            id = id,
            status = status,
            paymentReference = "PR-100",
            paymentPhoneNumber = "255713000111",
            orderReference = "ORD-100",
            collectedAmount = amount,
            collectedCurrency = "TZS",
            message = "Malipo ya mteja",
            channel = channel,
            createdAt = createdAt,
            updatedAt = createdAt,
            customer = ClickPesaWebhookSimulator.Customer(
                customerName = "Baraka Mwamba",
                customerEmail = "baraka@example.com",
                customerPhoneNumber = "255713000111"
            )
        )
    )

    @Test
    fun paymentReceivedSuccessCreatesIncomeAndReplayIsIdempotent() {
        val req = ClickPesaWebhookSimulator.buildSignedRequest("biz_1", samplePayload())
        val seen = mutableSetOf<String>()

        val first = ClickPesaWebhookSimulator.handleWebhookPost(req, seen, appEnv = "development")
        assertEquals(200, first.statusCode)
        assertFalse(first.duplicate)
        assertFalse(first.ignoredEvent)
        assertNotNull(first.event)
        assertEquals("cp_tx_100", first.event!!.referenceId)
        assertEquals("income", first.event.type)
        assertEquals(50000.0, first.event.amount, 0.001)
        assertEquals("Mixx by Yas", first.event.provider)
        assertEquals("2026-12-12", first.event.date)
        assertEquals("Baraka Mwamba", first.event.counterparty)
        seen.add(first.event.referenceId)

        val replay = ClickPesaWebhookSimulator.handleWebhookPost(req, seen, appEnv = "development")
        assertEquals(200, replay.statusCode)
        assertTrue(replay.duplicate)
        assertNull(replay.event)
    }

    @Test
    fun unknownEventAndNonSuccessStatusReturn200WithoutTransaction() {
        val unknownReq = ClickPesaWebhookSimulator.buildSignedRequest(
            "biz_1",
            samplePayload(event = "PAYOUT_SENT", id = "cp_tx_200")
        )
        val unknownRes = ClickPesaWebhookSimulator.handleWebhookPost(unknownReq, emptySet(), appEnv = "development")
        assertEquals(200, unknownRes.statusCode)
        assertTrue(unknownRes.ignoredEvent)
        assertNull(unknownRes.event)

        val pendingReq = ClickPesaWebhookSimulator.buildSignedRequest(
            "biz_1",
            samplePayload(status = "PENDING", id = "cp_tx_201")
        )
        val pendingRes = ClickPesaWebhookSimulator.handleWebhookPost(pendingReq, emptySet(), appEnv = "development")
        assertEquals(200, pendingRes.statusCode)
        assertTrue(pendingRes.ignoredEvent)
        assertNull(pendingRes.event)
    }

    @Test
    fun tamperedPayloadRejectedWith401() {
        val tampered = ClickPesaWebhookSimulator.buildTamperedRequest("biz_1", samplePayload(id = "cp_tx_300"))
        val res = ClickPesaWebhookSimulator.handleWebhookPost(tampered, emptySet(), appEnv = "development")
        assertEquals(401, res.statusCode)
        assertNull(res.event)
    }

    @Test
    fun productionModeDisablesEndpointWith403() {
        val req = ClickPesaWebhookSimulator.buildSignedRequest("biz_1", samplePayload(id = "cp_tx_400"))
        val res = ClickPesaWebhookSimulator.handleWebhookPost(req, emptySet(), appEnv = "production")
        assertEquals(403, res.statusCode)
        assertNull(res.event)
    }

    @Test
    fun selfTestsAllPass() {
        val results = ClickPesaWebhookSimulator.runSelfTests("biz_unit")
        assertEquals(5, results.size)
        assertTrue(results.all { it.passed })
    }
}
