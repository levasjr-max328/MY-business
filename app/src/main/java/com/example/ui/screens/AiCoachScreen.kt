package com.example.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.BiasharaStrings
import com.example.data.BusinessAggregates
import com.example.data.CoachHorizon
import com.example.data.FormatUtils
import com.example.ui.AiCoachViewModel
import com.example.ui.CoachUiState
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LossRed
import com.example.ui.theme.OceanSecondary
import com.example.ui.theme.WarningAmber

@Composable
fun AiCoachScreen(
    businessId: String,
    aggregates: BusinessAggregates,
    strings: BiasharaStrings,
    coachVm: AiCoachViewModel
) {
    val isSw = strings.isSwahili
    val horizon by coachVm.selectedHorizon.collectAsStateWithLifecycle()
    val adviceState by coachVm.adviceState.collectAsStateWithLifecycle()
    val chatMessages by coachVm.chatMessages.collectAsStateWithLifecycle()
    val isChatLoading by coachVm.isChatLoading.collectAsStateWithLifecycle()
    val chatError by coachVm.chatError.collectAsStateWithLifecycle()

    var questionInput by remember { mutableStateOf("") }

    LaunchedEffect(businessId, horizon) {
        coachVm.selectHorizon(horizon, businessId)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(28.dp))
                Column {
                    Text(
                        text = if (isSw) "Mshauri wa Biashara" else "AI Business Coach",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isSw) "Inatumia jumla za takwimu pekee (faragha salama)" else "Uses aggregate metrics only (privacy-safe)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Horizon tabs: Ushauri wa Leo / Wiki / Mwezi
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    CoachHorizon.TODAY to (if (isSw) "Leo" else "Today"),
                    CoachHorizon.WEEK to (if (isSw) "Wiki" else "Week"),
                    CoachHorizon.MONTH to (if (isSw) "Mwezi" else "Month")
                ).forEach { (h, label) ->
                    FilterChip(
                        selected = horizon == h,
                        onClick = { coachVm.selectHorizon(h, businessId) },
                        label = { Text(label) },
                        modifier = Modifier.testTag("coach_tab_${h.name.lowercase()}")
                    )
                }
            }
        }

        // Deterministic Local Alerts (never computed by AI)
        if (aggregates.alerts.isNotEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (isSw) "Tahadhari za Haraka" else "Key Alerts",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        aggregates.alerts.forEach { alert ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = if (alert.isUrgent) LossRed else WarningAmber,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(alert.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text(alert.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Forecast Card (>= 14 days guard)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.TrendingUp, contentDescription = null, tint = OceanSecondary)
                            Text(
                                text = if (isSw) "Makadirio ya Mauzo" else "Sales Forecast",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (aggregates.forecast.hasEnoughData) {
                            AssistChip(
                                onClick = {},
                                label = {
                                    Text(
                                        if (isSw) "Uhakika: ${aggregates.forecast.confidenceLabelSw}"
                                        else "Confidence: ${aggregates.forecast.confidenceLabelEn}"
                                    )
                                }
                            )
                        }
                    }
                    if (!aggregates.forecast.hasEnoughData) {
                        Text(
                            text = if (isSw)
                                "Ongeza data zaidi (${aggregates.forecast.historyDays}/14 siku zimeandikwa)."
                            else
                                "Add more data (${aggregates.forecast.historyDays}/14 days recorded).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text(if (isSw) "Wiki ijayo" else "Next week", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(FormatUtils.formatTzs(aggregates.forecast.nextWeekSalesTzs.toDouble()), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(if (isSw) "Mwezi ujao" else "Next month", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(FormatUtils.formatTzs(aggregates.forecast.nextMonthSalesTzs.toDouble()), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = OceanSecondary)
                            }
                        }
                    }
                }
            }
        }

        // AI Advice Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val title = when (horizon) {
                            CoachHorizon.TODAY -> if (isSw) "Ushauri wa Leo" else "Today's Advice"
                            CoachHorizon.WEEK -> if (isSw) "Ushauri wa Wiki" else "Weekly Advice"
                            CoachHorizon.MONTH -> if (isSw) "Ushauri wa Mwezi" else "Monthly Advice"
                        }
                        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        IconButton(
                            onClick = { coachVm.requestAdvice(businessId, aggregates, isSw, forceRefresh = true) },
                            modifier = Modifier.testTag("refresh_ai_advice_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh advice")
                        }
                    }

                    when (val state = adviceState) {
                        is CoachUiState.Idle -> {
                            Button(
                                onClick = { coachVm.requestAdvice(businessId, aggregates, isSw) },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                                modifier = Modifier.fillMaxWidth().testTag("get_ai_advice_button")
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(if (isSw) "Pata Ushauri wa AI" else "Get AI Advice")
                            }
                        }

                        is CoachUiState.Loading -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(color = EmeraldPrimary, modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                                Text(if (isSw) "Inachambua takwimu..." else "Analyzing your metrics...")
                            }
                        }

                        is CoachUiState.Streaming -> {
                            Text(state.text, style = MaterialTheme.typography.bodyMedium)
                        }

                        is CoachUiState.Success -> {
                            Text(state.text, style = MaterialTheme.typography.bodyMedium)
                            if (state.cachedAtLabel != null) {
                                Text(
                                    text = if (isSw) "Imehifadhiwa: ${state.cachedAtLabel}" else "Cached: ${state.cachedAtLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        is CoachUiState.Error -> {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(state.message, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall)
                                    Button(
                                        onClick = { coachVm.requestAdvice(businessId, aggregates, isSw, forceRefresh = true) },
                                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                                    ) {
                                        Text(if (isSw) "Jaribu Tena" else "Retry")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Chat Section
        item {
            Text(
                text = if (isSw) "Uliza Mshauri" else "Ask the Coach",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        items(chatMessages) { msg ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (msg.isUser) EmeraldPrimary else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                ) {
                    Text(
                        text = msg.text,
                        color = if (msg.isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        if (chatError != null) {
            item {
                Text(chatError ?: "", color = LossRed, style = MaterialTheme.typography.bodySmall)
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = questionInput,
                    onValueChange = { questionInput = it },
                    placeholder = {
                        Text(if (isSw) "Mf. Kwa nini nimepata hasara?" else "e.g. Why was my profit lower?")
                    },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("coach_chat_input")
                )
                IconButton(
                    onClick = {
                        val q = questionInput.trim()
                        if (q.isNotEmpty() && !isChatLoading) {
                            coachVm.sendChatQuestion(q, aggregates, isSw)
                            questionInput = ""
                        }
                    },
                    enabled = !isChatLoading,
                    modifier = Modifier.testTag("coach_chat_send")
                ) {
                    if (isChatLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send", tint = EmeraldPrimary)
                    }
                }
            }
        }

        // Mandatory Disclaimer
        item {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (isSw)
                        "Haya ni makadirio na ushauri wa jumla, si hakikisho la matokeo."
                    else
                        "These are estimates and general advice, not guaranteed results.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}
