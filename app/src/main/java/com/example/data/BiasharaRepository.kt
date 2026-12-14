package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class BiasharaRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        }
        return uid
    }

    private fun businessDoc(uid: String, businessId: String) =
        db.collection("users").document(uid).collection("businesses").document(businessId)

    private fun <T> observeSubcollection(
        businessId: String,
        subcollection: String,
        orderField: String?,
        clazz: Class<T>
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        if (businessId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/businesses/$businessId/$subcollection"
        val baseRef = businessDoc(uid, businessId).collection(subcollection)
        val query: Query = if (orderField != null) {
            baseRef.orderBy(orderField, Query.Direction.DESCENDING)
        } else baseRef

        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeBusinesses(): Flow<List<Business>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/businesses"
        emitAll(
            db.collection("users").document(uid).collection("businesses")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Business::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeTransactions(businessId: String): Flow<List<TransactionRecord>> =
        observeSubcollection(businessId, "transactions", "date", TransactionRecord::class.java)

    fun observeCapitalEntries(businessId: String): Flow<List<CapitalEntry>> =
        observeSubcollection(businessId, "capitalEntries", "date", CapitalEntry::class.java)

    fun observeAssets(businessId: String): Flow<List<AssetItem>> =
        observeSubcollection(businessId, "assets", "purchaseDate", AssetItem::class.java)

    fun observeLiabilities(businessId: String): Flow<List<LiabilityItem>> =
        observeSubcollection(businessId, "liabilities", "dueDate", LiabilityItem::class.java)

    fun observePaymentAccounts(businessId: String): Flow<List<PaymentAccount>> =
        observeSubcollection(businessId, "paymentAccounts", "createdAt", PaymentAccount::class.java)

    fun observeSenderRules(businessId: String): Flow<List<SenderRule>> =
        observeSubcollection(businessId, "senderRules", "updatedAt", SenderRule::class.java)

    fun observeSettings(businessId: String): Flow<BusinessSettings?> = flow {
        val uid = requireUserId()
        if (businessId.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "users/$uid/businesses/$businessId/settings/app"
        emitAll(
            businessDoc(uid, businessId).collection("settings").document("app")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(BusinessSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createBusiness(name: String, language: AppLanguage): Result<String> {
        var docPath = "users/unknown/businesses"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(80)
            require(cleanName.isNotEmpty()) { "Business name is required" }
            val ref = db.collection("users").document(uid).collection("businesses").document()
            docPath = ref.path
            val payload = mapOf(
                "ownerId" to uid,
                "name" to cleanName,
                "currency" to "TZS",
                "language" to language.code,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveTransaction(
        businessId: String,
        existingId: String? = null,
        type: String,
        amount: Double,
        category: String,
        date: String,
        paymentMethod: String,
        note: String?,
        source: String = "manual",
        status: String = "confirmed",
        referenceId: String? = null,
        counterparty: String? = null,
        fee: Double? = null
    ): Result<Unit> {
        var docPath = "users/unknown/businesses/$businessId/transactions"
        return try {
            val uid = requireUserId()
            require(amount > 0.0) { "Amount must be positive" }
            require(type in listOf("income", "expense")) { "Invalid transaction type" }
            require(FormatUtils.isValidIsoDate(date)) { "Invalid date" }
            val col = businessDoc(uid, businessId).collection("transactions")
            val ref = if (existingId.isNullOrBlank()) col.document() else col.document(existingId)
            docPath = ref.path
            val cleanNote = note?.trim()?.take(300)?.ifEmpty { null }
            val cleanRef = referenceId?.trim()?.take(80)?.ifEmpty { null }
            val cleanParty = counterparty?.trim()?.take(100)?.ifEmpty { null }
            val payload = buildMap<String, Any> {
                put("type", type)
                put("amount", amount)
                put("category", category.trim().take(60))
                put("date", date)
                put("paymentMethod", paymentMethod)
                put("source", if (source == "auto") "auto" else "manual")
                put("status", if (status in listOf("confirmed", "imported", "capital_loan", "not_business")) status else "confirmed")
                if (cleanNote != null) put("note", cleanNote)
                if (cleanRef != null) put("referenceId", cleanRef)
                if (cleanParty != null) put("counterparty", cleanParty)
                if (fee != null && fee >= 0.0) put("fee", fee)
                put("updatedAt", FieldValue.serverTimestamp())
                if (existingId.isNullOrBlank()) put("createdAt", FieldValue.serverTimestamp())
            }
            if (existingId.isNullOrBlank()) ref.set(payload).await()
            else ref.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun savePaymentAccount(
        businessId: String,
        existingId: String? = null,
        label: String,
        provider: String,
        accountNumber: String,
        aggregator: String,
        status: String = "connected"
    ): Result<Unit> {
        var docPath = "users/unknown/businesses/$businessId/paymentAccounts"
        return try {
            val uid = requireUserId()
            val cleanLabel = label.trim().take(60)
            val cleanNumber = accountNumber.trim().take(40)
            require(cleanLabel.isNotEmpty() && cleanNumber.length >= 4)
            val col = businessDoc(uid, businessId).collection("paymentAccounts")
            val ref = if (existingId.isNullOrBlank()) col.document() else col.document(existingId)
            docPath = ref.path
            val payload = buildMap<String, Any> {
                put("label", cleanLabel)
                put("provider", provider)
                put("accountNumber", cleanNumber)
                put("aggregator", aggregator)
                put("status", status)
                put("updatedAt", FieldValue.serverTimestamp())
                if (existingId.isNullOrBlank()) put("createdAt", FieldValue.serverTimestamp())
            }
            if (existingId.isNullOrBlank()) ref.set(payload).await()
            else ref.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveSenderRule(
        businessId: String,
        sender: String,
        category: String
    ): Result<Unit> {
        var docPath = "users/unknown/businesses/$businessId/senderRules"
        return try {
            val uid = requireUserId()
            val cleanSender = sender.trim().take(100)
            if (cleanSender.isEmpty()) return Result.success(Unit)
            val safeId = cleanSender.lowercase().replace(Regex("[^a-z0-9_-]"), "_").take(80).ifEmpty { "sender" }
            val ref = businessDoc(uid, businessId).collection("senderRules").document(safeId)
            docPath = ref.path
            val payload = mapOf(
                "sender" to cleanSender,
                "category" to category.trim().take(60),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteDocument(businessId: String, subcollection: String, docId: String): Result<Unit> {
        var docPath = "users/unknown/businesses/$businessId/$subcollection/$docId"
        return try {
            val uid = requireUserId()
            val ref = businessDoc(uid, businessId).collection(subcollection).document(docId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveCapitalEntry(
        businessId: String,
        existingId: String? = null,
        entryType: String,
        amount: Double,
        date: String,
        note: String?
    ): Result<Unit> {
        var docPath = "users/unknown/businesses/$businessId/capitalEntries"
        return try {
            val uid = requireUserId()
            require(amount > 0.0) { "Amount must be positive" }
            require(entryType in listOf("investment", "withdrawal"))
            require(FormatUtils.isValidIsoDate(date))
            val col = businessDoc(uid, businessId).collection("capitalEntries")
            val ref = if (existingId.isNullOrBlank()) col.document() else col.document(existingId)
            docPath = ref.path
            val cleanNote = note?.trim()?.take(300)?.ifEmpty { null }
            val payload = buildMap<String, Any> {
                put("entryType", entryType)
                put("amount", amount)
                put("date", date)
                if (cleanNote != null) put("note", cleanNote)
                put("updatedAt", FieldValue.serverTimestamp())
                if (existingId.isNullOrBlank()) put("createdAt", FieldValue.serverTimestamp())
            }
            if (existingId.isNullOrBlank()) ref.set(payload).await()
            else ref.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveAsset(
        businessId: String,
        existingId: String? = null,
        name: String,
        assetType: String,
        value: Double,
        quantity: Double,
        lowStockThreshold: Double?,
        purchaseDate: String,
        note: String?
    ): Result<Unit> {
        var docPath = "users/unknown/businesses/$businessId/assets"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(80)
            require(cleanName.isNotEmpty())
            require(value > 0.0 && quantity >= 0.0)
            require(FormatUtils.isValidIsoDate(purchaseDate))
            val col = businessDoc(uid, businessId).collection("assets")
            val ref = if (existingId.isNullOrBlank()) col.document() else col.document(existingId)
            docPath = ref.path
            val cleanNote = note?.trim()?.take(300)?.ifEmpty { null }
            val payload = buildMap<String, Any> {
                put("name", cleanName)
                put("assetType", assetType)
                put("value", value)
                put("quantity", quantity)
                if (lowStockThreshold != null && lowStockThreshold >= 0.0) put("lowStockThreshold", lowStockThreshold)
                put("purchaseDate", purchaseDate)
                if (cleanNote != null) put("note", cleanNote)
                put("updatedAt", FieldValue.serverTimestamp())
                if (existingId.isNullOrBlank()) put("createdAt", FieldValue.serverTimestamp())
            }
            if (existingId.isNullOrBlank()) ref.set(payload).await()
            else ref.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveLiability(
        businessId: String,
        existingId: String? = null,
        name: String,
        liabilityType: String,
        amount: Double,
        amountPaid: Double,
        dueDate: String,
        payments: List<Map<String, Any>>,
        note: String?
    ): Result<Unit> {
        var docPath = "users/unknown/businesses/$businessId/liabilities"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(80)
            require(cleanName.isNotEmpty())
            require(amount > 0.0 && amountPaid >= 0.0 && amountPaid <= amount)
            require(FormatUtils.isValidIsoDate(dueDate))
            val status = when {
                amountPaid >= amount -> "paid"
                amountPaid > 0.0 -> "partly_paid"
                else -> "unpaid"
            }
            val col = businessDoc(uid, businessId).collection("liabilities")
            val ref = if (existingId.isNullOrBlank()) col.document() else col.document(existingId)
            docPath = ref.path
            val cleanNote = note?.trim()?.take(300)?.ifEmpty { null }
            val payload = buildMap<String, Any> {
                put("name", cleanName)
                put("liabilityType", liabilityType)
                put("amount", amount)
                put("amountPaid", amountPaid)
                put("dueDate", dueDate)
                put("status", status)
                put("payments", payments.takeLast(100))
                if (cleanNote != null) put("note", cleanNote)
                put("updatedAt", FieldValue.serverTimestamp())
                if (existingId.isNullOrBlank()) put("createdAt", FieldValue.serverTimestamp())
            }
            if (existingId.isNullOrBlank()) ref.set(payload).await()
            else ref.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveSettings(
        businessId: String,
        language: AppLanguage,
        pinEnabled: Boolean,
        pinHash: String?,
        lowStockAlertEnabled: Boolean
    ): Result<Unit> {
        var docPath = "users/unknown/businesses/$businessId/settings/app"
        return try {
            val uid = requireUserId()
            val ref = businessDoc(uid, businessId).collection("settings").document("app")
            docPath = ref.path
            val exists = ref.get().await().exists()
            val payload = buildMap<String, Any> {
                put("language", language.code)
                put("pinEnabled", pinEnabled)
                if (!pinHash.isNullOrBlank()) put("pinHash", pinHash)
                put("lowStockAlertEnabled", lowStockAlertEnabled)
                put("updatedAt", FieldValue.serverTimestamp())
            }
            if (exists) ref.update(payload).await() else ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }
}
