package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BusinessAggregates
import com.example.data.CoachHorizon
import com.example.data.FormatUtils
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

private const val TAG = "AiCoachViewModel"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_DAILY_CALLS = 20
private const val CACHE_PREFS = "biashara_ai_coach_cache"

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

data class CoachChatMessage(
    val isUser: Boolean,
    val text: String
)

sealed interface CoachUiState {
    data object Idle : CoachUiState
    data object Loading : CoachUiState
    data class Streaming(val text: String) : CoachUiState
    data class Success(val text: String, val cachedAtLabel: String? = null) : CoachUiState
    data class Error(val message: String) : CoachUiState
}

class AiCoachViewModel(
    private val appContext: Context
) : ViewModel() {

    private val systemPrompt = content {
        text(
            """
            You are "Mshauri wa Biashara", a practical small-business advisor for Tanzanian business owners.
            STRICT RULES:
            - Use ONLY the computed numeric aggregates supplied in the prompt. NEVER invent, guess, or fabricate numbers.
            - Respond clearly and simply in the requested language (Swahili by default, or English if requested).
            - Format currency as TZS (e.g. TZS 150,000).
            - Structure advice briefly: (1) What is happening, (2) Why it may be happening, (3) 3 to 5 specific concrete actions.
            - Never ask for or output personal identifiers, phone numbers, PINs, or emails.
            """.trimIndent()
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = systemPrompt
        )

    private val primaryModel by lazy {
        createModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val _selectedHorizon = MutableStateFlow(CoachHorizon.TODAY)
    val selectedHorizon: StateFlow<CoachHorizon> = _selectedHorizon.asStateFlow()

    private val _adviceState = MutableStateFlow<CoachUiState>(CoachUiState.Idle)
    val adviceState: StateFlow<CoachUiState> = _adviceState.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<CoachChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<CoachChatMessage>> = _chatMessages.asStateFlow()

    private val _isChatLoading = MutableStateFlow(false)
    val isChatLoading: StateFlow<Boolean> = _isChatLoading.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val prefs by lazy { appContext.getSharedPreferences(CACHE_PREFS, Context.MODE_PRIVATE) }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over to flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    private fun canMakeDailyCall(): Boolean {
        val today = FormatUtils.todayIso()
        val storedDate = prefs.getString("rate_date", "")
        val count = if (storedDate == today) prefs.getInt("rate_count", 0) else 0
        return count < MAX_DAILY_CALLS
    }

    private fun recordDailyCall() {
        val today = FormatUtils.todayIso()
        val storedDate = prefs.getString("rate_date", "")
        val next = if (storedDate == today) prefs.getInt("rate_count", 0) + 1 else 1
        prefs.edit().putString("rate_date", today).putInt("rate_count", next).apply()
    }

    fun selectHorizon(horizon: CoachHorizon, businessId: String) {
        _selectedHorizon.value = horizon
        val cacheKey = "advice_${businessId}_${horizon.name}_${FormatUtils.todayIso()}"
        val cached = prefs.getString(cacheKey, null)
        if (!cached.isNullOrBlank()) {
            _adviceState.value = CoachUiState.Success(cached, FormatUtils.todayIso())
        } else {
            _adviceState.value = CoachUiState.Idle
        }
    }

    fun requestAdvice(
        businessId: String,
        aggregates: BusinessAggregates,
        isSwahili: Boolean,
        forceRefresh: Boolean = false
    ) {
        val horizon = _selectedHorizon.value
        val today = FormatUtils.todayIso()
        val cacheKey = "advice_${businessId}_${horizon.name}_$today"
        if (!forceRefresh) {
            val cached = prefs.getString(cacheKey, null)
            if (!cached.isNullOrBlank()) {
                _adviceState.value = CoachUiState.Success(cached, today)
                return
            }
        }
        if (!canMakeDailyCall()) {
            _adviceState.value = CoachUiState.Error(
                if (isSwahili) "Umefikia kikomo cha maombi $MAX_DAILY_CALLS ya AI kwa leo. Jaribu kesho."
                else "Daily AI limit ($MAX_DAILY_CALLS requests) reached. Please try tomorrow."
            )
            return
        }

        val langInstr = if (isSwahili) "Respond in simple Swahili." else "Respond in simple English."
        val prompt = buildString {
            appendLine(langInstr)
            appendLine("Analyze these business aggregates strictly without inventing any figures:")
            appendLine(aggregates.toPromptContext(horizon, isSwahili))
            appendLine("Explain: (1) What is happening, (2) Why it may be happening, (3) 3-5 concrete actions.")
        }

        viewModelScope.launch {
            _adviceState.value = CoachUiState.Loading
            try {
                val fullText = runWithFallback { model ->
                    val buffer = StringBuilder()
                    model.generateContentStream(prompt).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            buffer.append(delta)
                            _adviceState.value = CoachUiState.Streaming(buffer.toString())
                        }
                    }
                    buffer.toString()
                }
                if (fullText.isNotBlank()) {
                    recordDailyCall()
                    prefs.edit().putString(cacheKey, fullText).apply()
                    _adviceState.value = CoachUiState.Success(fullText, today)
                } else {
                    _adviceState.value = CoachUiState.Error(
                        if (isSwahili) "AI haijarudisha jibu. Jaribu tena." else "AI returned an empty response. Please try again."
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI advice timed out", e)
                _adviceState.value = CoachUiState.Error(
                    if (isSwahili) "Muda umeisha. Tafadhali jaribu tena." else "Request timed out. Please try again."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI advice failed", e)
                _adviceState.value = CoachUiState.Error(
                    e.localizedMessage ?: if (isSwahili) "Hitilafu ya mtandao au AI. Jaribu tena." else "AI request failed. Please try again."
                )
            }
        }
    }

    fun sendChatQuestion(
        question: String,
        aggregates: BusinessAggregates,
        isSwahili: Boolean
    ) {
        val clean = question.trim()
        if (clean.isEmpty()) return
        if (!canMakeDailyCall()) {
            _chatError.value = if (isSwahili)
                "Umefikia kikomo cha maombi $MAX_DAILY_CALLS ya AI kwa leo."
            else
                "Daily AI limit ($MAX_DAILY_CALLS requests) reached."
            return
        }

        _chatError.value = null
        val updatedHistory = _chatMessages.value + CoachChatMessage(isUser = true, text = clean)
        _chatMessages.value = updatedHistory
        _isChatLoading.value = true

        val contextBlock = aggregates.toPromptContext(_selectedHorizon.value, isSwahili)
        val prompt = buildString {
            appendLine(if (isSwahili) "Jibu kwa Kiswahili rahisi:" else "Answer in simple English:")
            appendLine("Aggregates (use ONLY these numbers):")
            appendLine(contextBlock)
            appendLine("Owner Question: $clean")
        }

        viewModelScope.launch {
            try {
                val reply = runWithFallback { model ->
                    val buffer = StringBuilder()
                    model.generateContentStream(prompt).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) buffer.append(delta)
                    }
                    buffer.toString()
                }
                if (reply.isNotBlank()) {
                    recordDailyCall()
                    _chatMessages.value = _chatMessages.value + CoachChatMessage(isUser = false, text = reply)
                } else {
                    _chatError.value = if (isSwahili) "Hakuna jibu lililopatikana." else "No reply returned."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI chat timed out", e)
                _chatError.value = if (isSwahili) "Muda umeisha. Jaribu tena." else "Timed out. Try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI chat failed", e)
                _chatError.value = e.localizedMessage ?: if (isSwahili) "Imeshindwa kujibu. Jaribu tena." else "Failed to reply. Try again."
            } finally {
                _isChatLoading.value = false
            }
        }
    }
}
