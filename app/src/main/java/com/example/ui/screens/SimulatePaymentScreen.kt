package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.BiasharaStrings
import com.example.data.ClickPesaWebhookSimulator
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LossRed
import com.example.ui.theme.LossRedBg
import com.example.ui.theme.OceanSecondary
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.ProfitGreenBg
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberBg

@Composable
fun SimulatePaymentScreen(
    businessId: String,
    strings: BiasharaStrings,
    onDispatchWebhook: (ClickPesaWebhookSimulator.WebhookHttpRequest) -> ClickPesaWebhookSimulator.WebhookHttpResponse
) {
    if (!ClickPesaWebhookSimulator.isEnabled()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Rounded.Security, contentDescription = null, tint = LossRed, modifier = Modifier.size(48.dp))
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Disabled in production (APP_ENV=${BuildConfig.APP_ENV})",
                style = MaterialTheme.typography.titleMedium,
                color = LossRed
            )
        }
        return
    }

    var amountText by remember { mutableStateOf("50000") }
    var phone by remember { mutableStateOf("255754123456") }
    var eventType by remember { mutableStateOf("PAYMENT RECEIVED") } // "PAYMENT RECEIVED" | "PAYMENT FAILED"
    var status by remember { mutableStateOf("SUCCESS") }
    var lastRequest by remember { mutableStateOf<ClickPesaWebhookSimulator.WebhookHttpRequest?>(null) }
    var lastPayload by remember { mutableStateOf<ClickPesaWebhookSimulator.WebhookPayload?>(null) }
    var lastResponse by remember { mutableStateOf<ClickPesaWebhookSimulator.WebhookHttpResponse?>(null) }
    var testResults by remember { mutableStateOf<List<ClickPesaWebhookSimulator.SimulatorTestResult>>(emptyList()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Science, contentDescription = null, tint = OceanSecondary)
                Text(
                    text = if (strings.isSwahili) "Jaribu Malipo (Dev)" else "Simulate Payment (Dev)",
                    style = MaterialTheme.typography.headlineMedium
                )
            }
            Surface(
                color = WarningAmberBg,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.padding(top = 6.dp)
            ) {
                Text(
                    text = "APP_ENV=${BuildConfig.APP_ENV} • POST /api/payments/webhook/$businessId",
                    style = MaterialTheme.typography.labelSmall,
                    color = WarningAmber,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text(strings.amountTzs) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("sim_amount_input")
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text(if (strings.isSwahili) "Namba ya Simu" else "Phone Number") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("sim_phone_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = eventType == "PAYMENT RECEIVED" && status == "SUCCESS",
                            onClick = { eventType = "PAYMENT RECEIVED"; status = "SUCCESS" },
                            label = { Text("PAYMENT RECEIVED") }
                        )
                        FilterChip(
                            selected = eventType != "PAYMENT RECEIVED",
                            onClick = { eventType = "PAYMENT_UNKNOWN"; status = "PENDING" },
                            label = { Text("Unknown Event") }
                        )
                    }

                    Button(
                        onClick = {
                            val amt = amountText.trim().ifBlank { "50000" }
                            val id = "cp_${System.currentTimeMillis().toString().takeLast(7)}"
                            val cleanPhone = phone.trim().ifBlank { "255754123456" }
                            val payload = ClickPesaWebhookSimulator.WebhookPayload(
                                event = eventType,
                                data = ClickPesaWebhookSimulator.PaymentData(
                                    id = id,
                                    status = status,
                                    paymentReference = "PR-$id",
                                    paymentPhoneNumber = cleanPhone,
                                    orderReference = "ORD-$id",
                                    collectedAmount = amt,
                                    collectedCurrency = "TZS",
                                    message = "ClickPesa sandbox payment",
                                    channel = "M-PESA",
                                    customer = ClickPesaWebhookSimulator.Customer(
                                        customerName = "Amina Juma",
                                        customerEmail = "amina@example.com",
                                        customerPhoneNumber = cleanPhone
                                    )
                                )
                            )
                            val req = ClickPesaWebhookSimulator.buildSignedRequest(businessId, payload)
                            lastPayload = payload
                            lastRequest = req
                            lastResponse = onDispatchWebhook(req)
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sim_send_signed_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                    ) {
                        Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (strings.isSwahili) "Tuma Webhook Iliyosainiwa" else "Send Signed Webhook")
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val req = lastRequest ?: return@OutlinedButton
                                lastResponse = onDispatchWebhook(req)
                            },
                            enabled = lastRequest != null,
                            modifier = Modifier.weight(1f).testTag("sim_replay_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Replay Event", maxLines = 1, style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = {
                                val cleanPhone = phone.trim().ifBlank { "255754123456" }
                                val basePayload = lastPayload ?: ClickPesaWebhookSimulator.WebhookPayload(
                                    event = "PAYMENT RECEIVED",
                                    data = ClickPesaWebhookSimulator.PaymentData(
                                        id = "cp_tmp_${System.currentTimeMillis().toString().takeLast(5)}",
                                        status = "SUCCESS",
                                        paymentPhoneNumber = cleanPhone,
                                        collectedAmount = amountText.trim().ifBlank { "50000" },
                                        customer = ClickPesaWebhookSimulator.Customer(customerPhoneNumber = cleanPhone)
                                    )
                                )
                                val tampered = ClickPesaWebhookSimulator.buildTamperedRequest(businessId, basePayload)
                                lastResponse = onDispatchWebhook(tampered)
                            },
                            modifier = Modifier.weight(1f).testTag("sim_tamper_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.BugReport, contentDescription = null, tint = LossRed, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Tampered (401)", maxLines = 1, color = LossRed, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        // Last HTTP Response
        lastResponse?.let { res ->
            val bg = when {
                res.statusCode == 401 || res.statusCode == 403 -> LossRedBg
                res.duplicate -> WarningAmberBg
                else -> ProfitGreenBg
            }
            val fg = when {
                res.statusCode == 401 || res.statusCode == 403 -> LossRed
                res.duplicate -> WarningAmber
                else -> ProfitGreen
            }
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("sim_response_card"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = bg)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("HTTP ${res.statusCode}", style = MaterialTheme.typography.titleMedium, color = fg, fontWeight = FontWeight.Bold)
                        Text(res.message, style = MaterialTheme.typography.bodySmall, color = fg)
                        lastRequest?.let { req ->
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "X-ClickPesa-Checksum: ${req.checksumHeader.take(28)}...",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = Color.DarkGray
                            )
                            Text(
                                text = req.bodyJson,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = Color.DarkGray
                            )
                        }
                    }
                }
            }
        }

        // Automated Tests Runner
        item {
            Button(
                onClick = { testResults = ClickPesaWebhookSimulator.runSelfTests(businessId) },
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sim_run_tests_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = OceanSecondary)
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (strings.isSwahili) "Endesha Majaribio (Auto Tests)" else "Run Automated Tests")
            }
        }

        items(testResults) { result ->
            val bg = if (result.passed) ProfitGreenBg else LossRedBg
            val fg = if (result.passed) ProfitGreen else LossRed
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(bg, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (result.passed) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = fg
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(result.name, style = MaterialTheme.typography.titleSmall, color = fg)
                    Text(result.detail, style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
                }
                Text(
                    text = if (result.passed) "PASS" else "FAIL",
                    style = MaterialTheme.typography.labelLarge,
                    color = fg,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}
