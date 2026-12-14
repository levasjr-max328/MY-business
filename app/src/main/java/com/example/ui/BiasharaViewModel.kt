package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AggregatorRegistry
import com.example.data.AppLanguage
import com.example.data.AppScreen
import com.example.data.AssetItem
import com.example.data.BiasharaRepository
import com.example.data.Business
import com.example.data.BusinessSettings
import com.example.data.CapitalEntry
import com.example.data.DashboardSummary
import com.example.data.FormatUtils
import com.example.data.LiabilityItem
import com.example.data.MonthlyCashFlow
import com.example.data.PaymentAccount
import com.example.data.PeriodFilter
import com.example.data.SenderRule
import com.example.data.TransactionRecord
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class BiasharaViewModel(
    private val repository: BiasharaRepository
) : ViewModel() {

    private val _currentScreen = MutableStateFlow(AppScreen.DASHBOARD)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private val _language = MutableStateFlow(AppLanguage.SW)
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    private val _period = MutableStateFlow(PeriodFilter.MONTH)
    val period: StateFlow<PeriodFilter> = _period.asStateFlow()

    private val _customStart = MutableStateFlow(FormatUtils.todayIso().substring(0, 8) + "01")
    val customStart: StateFlow<String> = _customStart.asStateFlow()

    private val _customEnd = MutableStateFlow(FormatUtils.todayIso())
    val customEnd: StateFlow<String> = _customEnd.asStateFlow()

    private val _selectedBusinessId = MutableStateFlow("")
    val selectedBusinessId: StateFlow<String> = _selectedBusinessId.asStateFlow()

    private val _isUnlocked = MutableStateFlow(true)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    private var pinCheckedOnce = false

    private val _message = MutableSharedFlow<String>()
    val message: SharedFlow<String> = _message.asSharedFlow()

    private val _errorBanner = MutableStateFlow<String?>(null)
    val errorBanner: StateFlow<String?> = _errorBanner.asStateFlow()

    private fun <T> safeFlow(source: kotlinx.coroutines.flow.Flow<T>, fallback: T) =
        source.catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            _errorBanner.value = (fsErr ?: error).message ?: "Data sync error"
            emit(fallback)
        }

    val businesses: StateFlow<List<Business>> =
        safeFlow(repository.observeBusinesses(), emptyList())
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeBusiness: StateFlow<Business?> =
        combine(businesses, _selectedBusinessId) { list, selected ->
            list.firstOrNull { it.id == selected } ?: list.firstOrNull()
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val transactions: StateFlow<List<TransactionRecord>> =
        activeBusiness.flatMapLatest { biz ->
            if (biz == null) flowOf(emptyList())
            else safeFlow(repository.observeTransactions(biz.id), emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val capitalEntries: StateFlow<List<CapitalEntry>> =
        activeBusiness.flatMapLatest { biz ->
            if (biz == null) flowOf(emptyList())
            else safeFlow(repository.observeCapitalEntries(biz.id), emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val assets: StateFlow<List<AssetItem>> =
        activeBusiness.flatMapLatest { biz ->
            if (biz == null) flowOf(emptyList())
            else safeFlow(repository.observeAssets(biz.id), emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val liabilities: StateFlow<List<LiabilityItem>> =
        activeBusiness.flatMapLatest { biz ->
            if (biz == null) flowOf(emptyList())
            else safeFlow(repository.observeLiabilities(biz.id), emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val paymentAccounts: StateFlow<List<PaymentAccount>> =
        activeBusiness.flatMapLatest { biz ->
            if (biz == null) flowOf(emptyList())
            else safeFlow(repository.observePaymentAccounts(biz.id), emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val senderRules: StateFlow<List<SenderRule>> =
        activeBusiness.flatMapLatest { biz ->
            if (biz == null) flowOf(emptyList())
            else safeFlow(repository.observeSenderRules(biz.id), emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val settings: StateFlow<BusinessSettings?> =
        activeBusiness.flatMapLatest { biz ->
            if (biz == null) flowOf(null)
            else safeFlow(repository.observeSettings(biz.id), null)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    private var createdDefaultBiz = false

    init {
        viewModelScope.launch {
            businesses.collect { list ->
                if (list.isNotEmpty() && _selectedBusinessId.value.isBlank()) {
                    _selectedBusinessId.value = list.first().id
                }
            }
        }
        viewModelScope.launch {
            settings.collect { s ->
                if (s != null) {
                    _language.value = AppLanguage.fromCode(s.language)
                    if (!pinCheckedOnce && s.pinEnabled && !s.pinHash.isNullOrBlank()) {
                        _isUnlocked.value = false
                        pinCheckedOnce = true
                    }
                }
            }
        }
    }

    fun ensureDefaultBusinessExists(preferredName: String? = null) {
        if (createdDefaultBiz || businesses.value.isNotEmpty()) return
        createdDefaultBiz = true
        val nameToUse = preferredName?.takeIf { it.isNotBlank() } ?: "Duka Langu"
        viewModelScope.launch {
            repository.createBusiness(nameToUse, _language.value)
                .onSuccess { id -> _selectedBusinessId.value = id }
                .onFailure {
                    createdDefaultBiz = false
                    _errorBanner.value = it.localizedMessage
                }
        }
    }

    val summary: StateFlow<DashboardSummary> = combine(
        transactions,
        capitalEntries,
        assets,
        liabilities,
        combine(_period, _customStart, _customEnd) { p, cs, ce -> Triple(p, cs, ce) }
    ) { txs, caps, assetList, debtList, (periodFilter, cStart, cEnd) ->
        val (start, end) = FormatUtils.periodBounds(periodFilter, cStart, cEnd)
        val (prevStart, prevEnd) = FormatUtils.previousPeriodBounds(periodFilter)

        // Only business transactions (confirmed/imported) affect Income, Expenses, and Profit/Loss.
        // Capital, loans, and "not_business" / "capital_loan" items are NEVER counted as sales profit!
        val businessTxs = txs.filter { it.status != "capital_loan" && it.status != "not_business" }
        val periodTxs = businessTxs.filter { it.date in start..end }
        val prevTxs = if (prevStart.isNotEmpty() && prevEnd.isNotEmpty()) {
            businessTxs.filter { it.date in prevStart..prevEnd }
        } else emptyList()

        val totalIncome = periodTxs.filter { it.type == "income" }.sumOf { it.amount }
        val totalExpense = periodTxs.filter { it.type == "expense" }.sumOf { it.amount }
        val prevIncome = prevTxs.filter { it.type == "income" }.sumOf { it.amount }
        val prevExpense = prevTxs.filter { it.type == "expense" }.sumOf { it.amount }

        val totalCapital = caps.sumOf { if (it.entryType == "investment") it.amount else -it.amount }
        val allTimeIncome = businessTxs.filter { it.type == "income" }.sumOf { it.amount }
        val allTimeExpense = businessTxs.filter { it.type == "expense" }.sumOf { it.amount }
        val cashBalance = totalCapital + allTimeIncome - allTimeExpense

        val totalAssets = assetList.sumOf { it.value }
        val totalLiabilities = debtList.sumOf { it.balance }

        val lowStockAssets = assetList.filter { item ->
            item.assetType == "stock" && item.lowStockThreshold != null && item.quantity <= item.lowStockThreshold
        }

        val today = FormatUtils.todayIso()
        val overdue = debtList.filter { it.status != "paid" && it.dueDate.isNotBlank() && it.dueDate < today }
        val upcoming = debtList.filter {
            val days = FormatUtils.daysUntil(it.dueDate)
            it.status != "paid" && days != null && days in 0..7
        }

        val expenseByCategory = periodTxs
            .filter { it.type == "expense" }
            .groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
            .toList()
            .sortedByDescending { it.second }
            .toMap()

        val cashByPaymentMethod = txs
            .groupBy { it.paymentMethod }
            .mapValues { (_, list) ->
                list.sumOf { if (it.type == "income") it.amount else -it.amount }
            }

        val last6 = FormatUtils.getLastNMonths(6)
        val monthlyBuckets = last6.map { (key, label) ->
            val monthTxs = txs.filter { FormatUtils.monthKeyFromDate(it.date) == key }
            MonthlyCashFlow(
                monthKey = key,
                label = label,
                income = monthTxs.filter { it.type == "income" }.sumOf { it.amount },
                expense = monthTxs.filter { it.type == "expense" }.sumOf { it.amount }
            )
        }

        DashboardSummary(
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            previousIncome = prevIncome,
            previousExpense = prevExpense,
            totalCapital = totalCapital,
            totalAssets = totalAssets,
            totalLiabilities = totalLiabilities,
            cashBalance = cashBalance,
            lowStockAssets = lowStockAssets,
            overdueLiabilities = overdue,
            upcomingLiabilities = upcoming,
            expenseByCategory = expenseByCategory,
            cashByPaymentMethod = cashByPaymentMethod,
            monthlyCashFlow = monthlyBuckets
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DashboardSummary())

    fun navigateTo(screen: AppScreen) {
        _currentScreen.value = screen
    }

    fun selectPeriod(p: PeriodFilter) {
        _period.value = p
    }

    fun setCustomDateRange(start: String, end: String) {
        _customStart.value = start
        _customEnd.value = end
        _period.value = PeriodFilter.CUSTOM
    }

    fun toggleLanguage() {
        val next = if (_language.value == AppLanguage.SW) AppLanguage.EN else AppLanguage.SW
        _language.value = next
        val bizId = activeBusiness.value?.id ?: return
        val cur = settings.value
        viewModelScope.launch {
            repository.saveSettings(
                bizId,
                next,
                cur?.pinEnabled ?: false,
                cur?.pinHash,
                cur?.lowStockAlertEnabled ?: true
            )
        }
    }

    fun selectBusiness(id: String) {
        _selectedBusinessId.value = id
    }

    fun clearError() {
        _errorBanner.value = null
    }

    fun verifyPin(pin: String): Boolean {
        val expected = settings.value?.pinHash ?: return true
        val ok = FormatUtils.sha256(pin) == expected
        if (ok) _isUnlocked.value = true
        return ok
    }

    fun unlockWithBiometric() {
        _isUnlocked.value = true
    }

    fun lockApp() {
        if (settings.value?.pinEnabled == true) {
            _isUnlocked.value = false
        }
    }

    fun savePinSettings(enabled: Boolean, rawPin: String?, lowStockAlert: Boolean) {
        val bizId = activeBusiness.value?.id ?: return
        val hash = when {
            !enabled -> null
            !rawPin.isNullOrBlank() -> FormatUtils.sha256(rawPin)
            else -> settings.value?.pinHash
        }
        viewModelScope.launch {
            repository.saveSettings(bizId, _language.value, enabled, hash, lowStockAlert)
                .onSuccess {
                    if (enabled) _isUnlocked.value = true
                    _message.emit(if (_language.value == AppLanguage.SW) "Mipangilio imehifadhiwa" else "Settings saved")
                }
                .onFailure { _errorBanner.value = it.localizedMessage }
        }
    }

    fun addBusiness(name: String) {
        viewModelScope.launch {
            repository.createBusiness(name, _language.value)
                .onSuccess { id ->
                    _selectedBusinessId.value = id
                    _message.emit(if (_language.value == AppLanguage.SW) "Biashara imeongezwa" else "Business added")
                }
                .onFailure { _errorBanner.value = it.localizedMessage }
        }
    }

    fun saveTransaction(
        existingId: String? = null,
        type: String,
        amount: Double,
        category: String,
        date: String,
        paymentMethod: String,
        note: String?
    ) {
        val bizId = activeBusiness.value?.id ?: return
        viewModelScope.launch {
            repository.saveTransaction(bizId, existingId, type, amount, category, date, paymentMethod, note)
                .onSuccess { _message.emit(if (_language.value == AppLanguage.SW) "Imehifadhiwa" else "Saved") }
                .onFailure { _errorBanner.value = it.localizedMessage }
        }
    }

    fun deleteTransaction(id: String) {
        val bizId = activeBusiness.value?.id ?: return
        viewModelScope.launch {
            repository.deleteDocument(bizId, "transactions", id)
                .onSuccess { _message.emit(if (_language.value == AppLanguage.SW) "Imefutwa" else "Deleted") }
                .onFailure { _errorBanner.value = it.localizedMessage }
        }
    }

    fun savePaymentAccount(
        existingId: String? = null,
        label: String,
        provider: String,
        accountNumber: String,
        aggregator: String,
        status: String = "connected"
    ) {
        val bizId = activeBusiness.value?.id ?: return
        viewModelScope.launch {
            repository.savePaymentAccount(bizId, existingId, label, provider, accountNumber, aggregator, status)
                .onSuccess { _message.emit(if (_language.value == AppLanguage.SW) "Akaunti imeunganishwa" else "Account connected") }
                .onFailure { _errorBanner.value = it.localizedMessage }
        }
    }

    fun disconnectPaymentAccount(id: String) {
        val bizId = activeBusiness.value?.id ?: return
        viewModelScope.launch {
            repository.deleteDocument(bizId, "paymentAccounts", id)
                .onSuccess { _message.emit(if (_language.value == AppLanguage.SW) "Akaunti imetenganishwa" else "Account disconnected") }
                .onFailure { _errorBanner.value = it.localizedMessage }
        }
    }

    fun simulateSandboxWebhook(account: PaymentAccount, amount: Double = 50000.0) {
        val bizId = activeBusiness.value?.id ?: return
        val refId = "DEMO-${account.provider.take(2).uppercase()}-${System.currentTimeMillis().toString().takeLast(6)}"
        // Idempotency guard: never import duplicate referenceId
        if (transactions.value.any { it.referenceId == refId }) return
        val adapter = AggregatorRegistry.forName(account.aggregator)
        val event = adapter.createSandboxDemoEvent(account.provider, refId, amount)
        val rememberedCategory = senderRules.value.firstOrNull {
            it.sender.equals(event.counterparty, ignoreCase = true)
        }?.category ?: "Mauzo"

        viewModelScope.launch {
            repository.saveTransaction(
                businessId = bizId,
                existingId = null,
                type = event.type,
                amount = event.amount,
                category = rememberedCategory,
                date = event.date,
                paymentMethod = event.provider,
                note = event.note,
                source = "auto",
                status = "imported",
                referenceId = event.referenceId,
                counterparty = event.counterparty,
                fee = event.fee
            ).onSuccess {
                _message.emit(
                    if (_language.value == AppLanguage.SW)
                        "Umepokea ${FormatUtils.formatTzs(event.amount)} kutoka ${event.counterparty}"
                    else
                        "Received ${FormatUtils.formatTzs(event.amount)} from ${event.counterparty}"
                )
            }.onFailure { _errorBanner.value = it.localizedMessage }
        }
    }

    fun reviewImportedTransaction(tx: TransactionRecord, newStatus: String, newCategory: String) {
        val bizId = activeBusiness.value?.id ?: return
        viewModelScope.launch {
            repository.saveTransaction(
                businessId = bizId,
                existingId = tx.id,
                type = tx.type,
                amount = tx.amount,
                category = newCategory,
                date = tx.date,
                paymentMethod = tx.paymentMethod,
                note = tx.note,
                source = tx.source,
                status = newStatus,
                referenceId = tx.referenceId,
                counterparty = tx.counterparty,
                fee = tx.fee
            ).onSuccess {
                // Remember category per sender for future auto-categorisation
                if (newStatus == "confirmed" && !tx.counterparty.isNullOrBlank()) {
                    repository.saveSenderRule(bizId, tx.counterparty, newCategory)
                }
                _message.emit(if (_language.value == AppLanguage.SW) "Muamala umekaguliwa" else "Transaction reviewed")
            }.onFailure { _errorBanner.value = it.localizedMessage }
        }
    }

    fun importFromSms(smsText: String): Boolean {
        val bizId = activeBusiness.value?.id ?: return false
        val parsed = com.example.data.SmsImportParser.parse(smsText) ?: return false
        // Deduplicate against webhook or earlier SMS entries by referenceId
        if (transactions.value.any { it.referenceId.equals(parsed.referenceId, ignoreCase = true) }) {
            viewModelScope.launch {
                _message.emit(
                    if (_language.value == AppLanguage.SW)
                        "Muamala ${parsed.referenceId} tayari upo."
                    else
                        "Transaction ${parsed.referenceId} already exists."
                )
            }
            return true
        }
        val rememberedCategory = senderRules.value.firstOrNull {
            it.sender.equals(parsed.counterparty, ignoreCase = true)
        }?.category ?: if (parsed.type == "income") "Mauzo" else "Gharama za Uendeshaji"

        viewModelScope.launch {
            repository.saveTransaction(
                businessId = bizId,
                existingId = null,
                type = parsed.type,
                amount = parsed.amount,
                category = rememberedCategory,
                date = parsed.date,
                paymentMethod = parsed.provider,
                note = parsed.rawNote,
                source = "auto",
                status = "imported",
                referenceId = parsed.referenceId,
                counterparty = parsed.counterparty,
                fee = null
            ).onSuccess {
                _message.emit(
                    if (_language.value == AppLanguage.SW)
                        "Umepokea ${FormatUtils.formatTzs(parsed.amount)} (${parsed.provider})"
                    else
                        "Imported ${FormatUtils.formatTzs(parsed.amount)} (${parsed.provider})"
                )
            }.onFailure { _errorBanner.value = it.localizedMessage }
        }
        return true
    }

    fun dispatchSimulatedWebhook(
        request: com.example.data.ClickPesaWebhookSimulator.WebhookHttpRequest
    ): com.example.data.ClickPesaWebhookSimulator.WebhookHttpResponse {
        val existingRefs = transactions.value.mapNotNull { it.referenceId }.toSet()
        val response = com.example.data.ClickPesaWebhookSimulator.handleWebhookPost(
            request = request,
            existingReferenceIds = existingRefs
        )
        val event = response.event
        val bizId = activeBusiness.value?.id
        if (response.statusCode == 200 && !response.duplicate && event != null && bizId != null) {
            val rememberedCategory = senderRules.value.firstOrNull {
                it.sender.equals(event.counterparty, ignoreCase = true)
            }?.category ?: if (event.type == "income") "Mauzo" else "Gharama za Uendeshaji"
            viewModelScope.launch {
                repository.saveTransaction(
                    businessId = bizId,
                    existingId = null,
                    type = event.type,
                    amount = event.amount,
                    category = rememberedCategory,
                    date = event.date,
                    paymentMethod = event.provider,
                    note = event.note,
                    source = "auto",
                    status = "imported",
                    referenceId = event.referenceId,
                    counterparty = event.counterparty,
                    fee = event.fee
                ).onSuccess {
                    _message.emit(
                        if (_language.value == AppLanguage.SW)
                            "Webhook 200 OK: ${FormatUtils.formatTzs(event.amount)}"
                        else
                            "Webhook 200 OK: ${FormatUtils.formatTzs(event.amount)}"
                    )
                }.onFailure { _errorBanner.value = it.localizedMessage }
            }
        }
        return response
    }

    fun saveCapital(existingId: String? = null, entryType: String, amount: Double, date: String, note: String?) {
        val bizId = activeBusiness.value?.id ?: return
        viewModelScope.launch {
            repository.saveCapitalEntry(bizId, existingId, entryType, amount, date, note)
                .onSuccess { _message.emit(if (_language.value == AppLanguage.SW) "Mtaji umehifadhiwa" else "Capital saved") }
                .onFailure { _errorBanner.value = it.localizedMessage }
        }
    }

    fun deleteCapital(id: String) {
        val bizId = activeBusiness.value?.id ?: return
        viewModelScope.launch {
            repository.deleteDocument(bizId, "capitalEntries", id)
                .onFailure { _errorBanner.value = it.localizedMessage }
        }
    }

    fun saveAsset(
        existingId: String? = null,
        name: String,
        assetType: String,
        value: Double,
        quantity: Double,
        lowStockThreshold: Double?,
        purchaseDate: String,
        note: String?
    ) {
        val bizId = activeBusiness.value?.id ?: return
        viewModelScope.launch {
            repository.saveAsset(bizId, existingId, name, assetType, value, quantity, lowStockThreshold, purchaseDate, note)
                .onSuccess { _message.emit(if (_language.value == AppLanguage.SW) "Mali imehifadhiwa" else "Asset saved") }
                .onFailure { _errorBanner.value = it.localizedMessage }
        }
    }

    fun deleteAsset(id: String) {
        val bizId = activeBusiness.value?.id ?: return
        viewModelScope.launch {
            repository.deleteDocument(bizId, "assets", id)
                .onFailure { _errorBanner.value = it.localizedMessage }
        }
    }

    fun saveLiability(
        existingId: String? = null,
        name: String,
        liabilityType: String,
        amount: Double,
        amountPaid: Double,
        dueDate: String,
        payments: List<Map<String, Any>>,
        note: String?
    ) {
        val bizId = activeBusiness.value?.id ?: return
        viewModelScope.launch {
            repository.saveLiability(bizId, existingId, name, liabilityType, amount, amountPaid, dueDate, payments, note)
                .onSuccess { _message.emit(if (_language.value == AppLanguage.SW) "Deni limehifadhiwa" else "Liability saved") }
                .onFailure { _errorBanner.value = it.localizedMessage }
        }
    }

    fun recordLiabilityPayment(item: LiabilityItem, paymentAmount: Double, date: String, note: String?) {
        val newPaid = (item.amountPaid + paymentAmount).coerceAtMost(item.amount)
        val entry = buildMap<String, Any> {
            put("amount", paymentAmount)
            put("date", date)
            if (!note.isNullOrBlank()) put("note", note.trim().take(200))
        }
        val updatedPayments = item.payments + entry
        saveLiability(
            existingId = item.id,
            name = item.name,
            liabilityType = item.liabilityType,
            amount = item.amount,
            amountPaid = newPaid,
            dueDate = item.dueDate,
            payments = updatedPayments,
            note = item.note
        )
    }

    fun deleteLiability(id: String) {
        val bizId = activeBusiness.value?.id ?: return
        viewModelScope.launch {
            repository.deleteDocument(bizId, "liabilities", id)
                .onFailure { _errorBanner.value = it.localizedMessage }
        }
    }
}
