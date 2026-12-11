package com.example.data.firebase

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.model.BudgetPeriodMode
import com.example.data.model.CurrencyOption
import com.example.data.model.IncomeSourceType
import com.example.data.model.PaymentMode
import com.example.data.model.ThemeMode
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class FirestoreLedgerRepository(
    private val db: FirebaseFirestore,
    private val appContext: Context,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        appContext = context.applicationContext
    )

    companion object {
        const val FALLBACK_CATEGORY_ID = "cat_misc"

        data class DefaultCategorySeed(
            val docId: String,
            val name: String,
            val iconKey: String,
            val colorHex: Long,
            val monthlyBudgetCap: Double,
            val sortOrder: Int
        )

        val DEFAULT_CATEGORY_SEEDS: List<DefaultCategorySeed> = listOf(
            DefaultCategorySeed("cat_food", "Food/Canteen", "food", 0xFF0F766E, 4500.0, 0),
            DefaultCategorySeed("cat_rent", "Rent/Hostel", "home", 0xFF2563EB, 5500.0, 1),
            DefaultCategorySeed("cat_transport", "Transport", "transport", 0xFFD97706, 1200.0, 2),
            DefaultCategorySeed("cat_books", "Books/Tuition", "books", 0xFF7C3AED, 1500.0, 3),
            DefaultCategorySeed("cat_subs", "Subscriptions", "subscriptions", 0xFFDB2777, 500.0, 4),
            DefaultCategorySeed("cat_social", "Social/Hangouts", "social", 0xFFEA580C, 1000.0, 5),
            DefaultCategorySeed("cat_care", "Personal Care", "personal", 0xFF059669, 500.0, 6),
            DefaultCategorySeed(FALLBACK_CATEGORY_ID, "Miscellaneous", "misc", 0xFF475569, 800.0, 7)
        )
    }

    private fun requireUserId(expectedUid: String): String {
        val currentUid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        check(currentUid == expectedUid) { "Signed-in user changed; refusing cross-user Firestore operation." }
        return currentUid
    }

    private fun userDocRef(uid: String) = db.collection("users").document(uid)
    private fun categoriesCol(uid: String) = userDocRef(uid).collection("categories")
    private fun expensesCol(uid: String) = userDocRef(uid).collection("expenses")
    private fun incomesCol(uid: String) = userDocRef(uid).collection("incomes")
    private fun savingsGoalsCol(uid: String) = userDocRef(uid).collection("savingsGoals")

    fun observeUserProfile(userId: String): Flow<UserProfileDoc?> {
        val path = "users/$userId"
        return userDocRef(userId)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(UserProfileDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }
            .catch { error ->
                logIfStillSignedIn(error, OperationType.GET, path, userId)
                throw error
            }
    }

    fun observeCategories(userId: String): Flow<List<CategoryDoc>> {
        val path = "users/$userId/categories"
        return categoriesCol(userId)
            .orderBy("sortOrder", Query.Direction.ASCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(CategoryDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                logIfStillSignedIn(error, OperationType.LIST, path, userId)
                throw error
            }
    }

    fun observeExpenses(userId: String): Flow<List<ExpenseDoc>> {
        val path = "users/$userId/expenses"
        return expensesCol(userId)
            .orderBy("timestampMillis", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ExpenseDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                logIfStillSignedIn(error, OperationType.LIST, path, userId)
                throw error
            }
    }

    fun observeIncomes(userId: String): Flow<List<IncomeDoc>> {
        val path = "users/$userId/incomes"
        return incomesCol(userId)
            .orderBy("timestampMillis", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(IncomeDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                logIfStillSignedIn(error, OperationType.LIST, path, userId)
                throw error
            }
    }

    fun observeSavingsGoals(userId: String): Flow<List<SavingsGoalDoc>> {
        val path = "users/$userId/savingsGoals"
        return savingsGoalsCol(userId)
            .orderBy("targetDateMillis", Query.Direction.ASCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(SavingsGoalDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                logIfStillSignedIn(error, OperationType.LIST, path, userId)
                throw error
            }
    }

    private fun logIfStillSignedIn(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    suspend fun ensureInitialUserSetup(userId: String, displayName: String?): Result<Unit> {
        val profilePath = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val profileSnap = userDocRef(uid).get().await()
            val catSnap = categoriesCol(uid).limit(1).get().await()

            val batch = db.batch()
            var hasWrites = false

            if (!profileSnap.exists()) {
                val safeName = displayName?.trim()?.take(80)?.ifBlank { "Student" } ?: "Student"
                batch.set(
                    userDocRef(uid),
                    mapOf(
                        "userId" to uid,
                        "studentName" to safeName,
                        "universityName" to "My Campus",
                        "currencyCode" to CurrencyOption.INR.code,
                        "monthlyBudgetLimit" to 15000.0,
                        "semesterBudgetLimit" to 60000.0,
                        "budgetPeriodMode" to BudgetPeriodMode.MONTHLY.name,
                        "semesterMonths" to 4,
                        "alertAt80Percent" to true,
                        "alertAt100Percent" to true,
                        "themeMode" to ThemeMode.SYSTEM.name,
                        "defaultPaymentMode" to PaymentMode.UPI.label,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                hasWrites = true
            }

            if (catSnap.isEmpty) {
                DEFAULT_CATEGORY_SEEDS.forEach { seed ->
                    batch.set(
                        categoriesCol(uid).document(seed.docId),
                        mapOf(
                            "userId" to uid,
                            "name" to seed.name,
                            "iconKey" to seed.iconKey,
                            "colorHex" to seed.colorHex,
                            "monthlyBudgetCap" to seed.monthlyBudgetCap,
                            "custom" to false,
                            "sortOrder" to seed.sortOrder,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                hasWrites = true
            }

            if (hasWrites) {
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, profilePath)
            Result.failure(e)
        }
    }

    suspend fun saveExpense(
        userId: String,
        existingId: String?,
        amount: Double,
        currencyCode: String,
        categoryId: String,
        timestampMillis: Long,
        paymentMode: PaymentMode,
        title: String,
        notes: String,
        tagsCsv: String,
        receiptUri: String?,
        recurring: Boolean,
        split: Boolean,
        splitWith: String,
        splitOwedAmount: Double,
        splitSettled: Boolean
    ): Result<Unit> {
        var docPath = "users/$userId/expenses"
        return try {
            val uid = requireUserId(userId)
            val safeAmount = amount.coerceIn(0.01, 10_000_000.0)
            val safeCategoryId = categoryId.ifBlank { FALLBACK_CATEGORY_ID }.take(128)
            val safeTimestamp = timestampMillis.coerceAtLeast(1L)
            val safeTitle = title.trim().take(120)
            val safeNotes = notes.trim().take(500)
            val safeTags = tagsCsv.trim().take(300)
            val safeReceipt = receiptUri?.trim()?.take(500)?.takeIf { it.isNotEmpty() }
            val safeSplitWith = if (split) splitWith.trim().take(120) else ""
            val safeOwed = if (split) splitOwedAmount.coerceIn(0.0, 10_000_000.0) else 0.0
            val safeSettled = if (split) splitSettled else false

            if (existingId.isNullOrBlank()) {
                val docRef = expensesCol(uid).document()
                docPath = docRef.path
                val createMap = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "amount" to safeAmount,
                    "currencyCode" to CurrencyOption.INR.code,
                    "categoryId" to safeCategoryId,
                    "timestampMillis" to safeTimestamp,
                    "paymentMode" to paymentMode.label,
                    "title" to safeTitle,
                    "notes" to safeNotes,
                    "tagsCsv" to safeTags,
                    "receiptUri" to safeReceipt,
                    "recurring" to recurring,
                    "split" to split,
                    "splitWith" to safeSplitWith,
                    "splitOwedAmount" to safeOwed,
                    "splitSettled" to safeSettled,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(createMap).await()
            } else {
                val docRef = expensesCol(uid).document(existingId)
                docPath = docRef.path
                val updateMap = mutableMapOf<String, Any?>(
                    "amount" to safeAmount,
                    "currencyCode" to CurrencyOption.INR.code,
                    "categoryId" to safeCategoryId,
                    "timestampMillis" to safeTimestamp,
                    "paymentMode" to paymentMode.label,
                    "title" to safeTitle,
                    "notes" to safeNotes,
                    "tagsCsv" to safeTags,
                    "receiptUri" to safeReceipt,
                    "recurring" to recurring,
                    "split" to split,
                    "splitWith" to safeSplitWith,
                    "splitOwedAmount" to safeOwed,
                    "splitSettled" to safeSettled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updateMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE,
                docPath
            )
            Result.failure(e)
        }
    }

    suspend fun deleteExpense(userId: String, expenseId: String, receiptUri: String?): Result<Unit> {
        val docPath = "users/$userId/expenses/$expenseId"
        return try {
            val uid = requireUserId(userId)
            require(expenseId.isNotBlank()) { "Expense ID must not be blank" }
            expensesCol(uid).document(expenseId).delete().await()
            if (!receiptUri.isNullOrBlank()) {
                deleteLocalReceiptIfOwned(receiptUri)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setSplitSettled(userId: String, expenseId: String, settled: Boolean): Result<Unit> {
        val docPath = "users/$userId/expenses/$expenseId"
        return try {
            val uid = requireUserId(userId)
            require(expenseId.isNotBlank()) { "Expense ID must not be blank" }
            expensesCol(uid).document(expenseId).update(
                mapOf(
                    "splitSettled" to settled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveIncome(
        userId: String,
        amount: Double,
        currencyCode: String,
        sourceType: IncomeSourceType,
        title: String,
        notes: String,
        timestampMillis: Long,
        recurring: Boolean
    ): Result<Unit> {
        var docPath = "users/$userId/incomes"
        return try {
            val uid = requireUserId(userId)
            val docRef = incomesCol(uid).document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "amount" to amount.coerceIn(0.01, 100_000_000.0),
                    "currencyCode" to CurrencyOption.INR.code,
                    "sourceType" to sourceType.label,
                    "title" to title.trim().ifBlank { sourceType.label }.take(120),
                    "notes" to notes.trim().take(500),
                    "timestampMillis" to timestampMillis.coerceAtLeast(1L),
                    "recurring" to recurring,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteIncome(userId: String, incomeId: String): Result<Unit> {
        val docPath = "users/$userId/incomes/$incomeId"
        return try {
            val uid = requireUserId(userId)
            require(incomeId.isNotBlank()) { "Income ID must not be blank" }
            incomesCol(uid).document(incomeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveSavingsGoal(
        userId: String,
        existingId: String?,
        title: String,
        iconKey: String,
        colorHex: Long,
        targetAmount: Double,
        savedAmount: Double,
        currencyCode: String,
        targetDateMillis: Long,
        notes: String
    ): Result<Unit> {
        var docPath = "users/$userId/savingsGoals"
        return try {
            val uid = requireUserId(userId)
            val cleanTitle = title.trim().take(80)
            require(cleanTitle.isNotEmpty()) { "Goal title cannot be empty" }
            val safeTarget = targetAmount.coerceIn(0.01, 100_000_000.0)
            val safeSaved = savedAmount.coerceIn(0.0, 100_000_000.0)
            val safeDate = targetDateMillis.coerceAtLeast(1L)
            val isDone = safeSaved >= safeTarget
            val safeCurrency = CurrencyOption.INR.code
            val safeIcon = iconKey.trim().ifBlank { "savings" }.take(40)
            val safeNotes = notes.trim().take(300)

            if (existingId.isNullOrBlank()) {
                val docRef = savingsGoalsCol(uid).document()
                docPath = docRef.path
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to cleanTitle,
                        "iconKey" to safeIcon,
                        "colorHex" to colorHex,
                        "targetAmount" to safeTarget,
                        "savedAmount" to safeSaved,
                        "currencyCode" to safeCurrency,
                        "targetDateMillis" to safeDate,
                        "notes" to safeNotes,
                        "completed" to isDone,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val docRef = savingsGoalsCol(uid).document(existingId)
                docPath = docRef.path
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "iconKey" to safeIcon,
                        "colorHex" to colorHex,
                        "targetAmount" to safeTarget,
                        "savedAmount" to safeSaved,
                        "currencyCode" to safeCurrency,
                        "targetDateMillis" to safeDate,
                        "notes" to safeNotes,
                        "completed" to isDone,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE,
                docPath
            )
            Result.failure(e)
        }
    }

    suspend fun addSavingsDeposit(
        userId: String,
        goal: SavingsGoalDoc,
        deltaAmount: Double
    ): Result<Unit> {
        val docPath = "users/$userId/savingsGoals/${goal.id}"
        return try {
            val uid = requireUserId(userId)
            require(goal.id.isNotBlank()) { "Goal ID must not be blank" }
            val nextSaved = (goal.savedAmount + deltaAmount).coerceIn(0.0, 100_000_000.0)
            val isDone = nextSaved >= goal.targetAmount
            savingsGoalsCol(uid).document(goal.id).update(
                mapOf(
                    "savedAmount" to nextSaved,
                    "completed" to isDone,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSavingsGoal(userId: String, goalId: String): Result<Unit> {
        val docPath = "users/$userId/savingsGoals/$goalId"
        return try {
            val uid = requireUserId(userId)
            require(goalId.isNotBlank()) { "Goal ID must not be blank" }
            savingsGoalsCol(uid).document(goalId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addCustomCategory(
        userId: String,
        name: String,
        iconKey: String,
        colorHex: Long,
        monthlyCap: Double,
        sortOrder: Int
    ): Result<Unit> {
        var docPath = "users/$userId/categories"
        return try {
            val uid = requireUserId(userId)
            val cleanName = name.trim().take(60)
            require(cleanName.isNotEmpty()) { "Category name cannot be empty" }
            val docRef = categoriesCol(uid).document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "iconKey" to iconKey.trim().ifBlank { "misc" }.take(40),
                    "colorHex" to colorHex,
                    "monthlyBudgetCap" to monthlyCap.coerceIn(0.0, 10_000_000.0),
                    "custom" to true,
                    "sortOrder" to sortOrder.coerceIn(0, 500),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateCategoryCap(userId: String, categoryId: String, cap: Double): Result<Unit> {
        val docPath = "users/$userId/categories/$categoryId"
        return try {
            val uid = requireUserId(userId)
            require(categoryId.isNotBlank()) { "Category ID must not be blank" }
            categoriesCol(uid).document(categoryId).update(
                mapOf(
                    "monthlyBudgetCap" to cap.coerceIn(0.0, 10_000_000.0),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCustomCategory(userId: String, category: CategoryDoc): Result<Unit> {
        if (!category.custom || category.id.isBlank()) return Result.success(Unit)
        val docPath = "users/$userId/categories/${category.id}"
        return try {
            val uid = requireUserId(userId)
            val affected = expensesCol(uid)
                .whereEqualTo("categoryId", category.id)
                .get()
                .await()

            val batch = db.batch()
            affected.documents.forEach { doc ->
                batch.update(
                    doc.reference,
                    mapOf(
                        "categoryId" to FALLBACK_CATEGORY_ID,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.delete(categoriesCol(uid).document(category.id))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateUserPreferencesFields(
        userId: String,
        fields: Map<String, Any>
    ): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val payload = fields.toMutableMap().apply {
                put("updatedAt", FieldValue.serverTimestamp())
            }
            userDocRef(uid).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearAllTransactions(userId: String): Result<Unit> {
        val path = "users/$userId/expenses"
        return try {
            val uid = requireUserId(userId)
            val expDocs = expensesCol(uid).get().await().documents
            val incDocs = incomesCol(uid).get().await().documents
            val allRefs = (expDocs + incDocs).map { it.reference }
            allRefs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it) }
                batch.commit().await()
            }
            val receiptsDir = File(appContext.filesDir, "receipts")
            receiptsDir.listFiles()?.forEach { it.delete() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    /**
     * Copies a selected Photo Picker or camera URI into private app storage so receipts
     * remain viewable offline without requiring broad storage permissions.
     */
    suspend fun persistReceiptImage(sourceUri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val receiptsDir = File(appContext.filesDir, "receipts").apply { mkdirs() }
            val destFile = File(receiptsDir, "receipt_${System.currentTimeMillis()}.jpg")
            appContext.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext null
            Uri.fromFile(destFile).toString()
        }.getOrNull()
    }

    fun createCameraReceiptUri(): Uri {
        val cameraDir = File(appContext.cacheDir, "camera").apply { mkdirs() }
        val photoFile = File(cameraDir, "scan_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            photoFile
        )
    }

    private fun deleteLocalReceiptIfOwned(uriString: String) {
        runCatching {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "file") {
                val file = File(uri.path ?: return)
                if (file.absolutePath.startsWith(File(appContext.filesDir, "receipts").absolutePath)) {
                    file.delete()
                }
            }
        }
    }
}
