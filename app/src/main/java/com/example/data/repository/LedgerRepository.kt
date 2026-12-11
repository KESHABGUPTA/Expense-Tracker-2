package com.example.data.repository

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.room.withTransaction
import com.example.data.local.CampusLedgerDatabase
import com.example.data.local.CategoryEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.ExpenseWithCategory
import com.example.data.local.IncomeEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class LedgerRepository(
    private val context: Context,
    private val database: CampusLedgerDatabase
) {
    private val categoryDao = database.categoryDao()
    private val expenseDao = database.expenseDao()
    private val incomeDao = database.incomeDao()

    val categories: Flow<List<CategoryEntity>> = categoryDao.observeAllCategories()
    val expensesWithCategory: Flow<List<ExpenseWithCategory>> = expenseDao.observeAllExpensesWithCategory()
    val incomes: Flow<List<IncomeEntity>> = incomeDao.observeAllIncomes()

    suspend fun ensureDefaultCategoriesSeeded() {
        withContext(Dispatchers.IO) {
            if (categoryDao.countCategories() == 0) {
                categoryDao.insertCategories(CampusLedgerDatabase.DEFAULT_CATEGORIES)
            }
        }
    }

    suspend fun saveExpense(expense: ExpenseEntity): Long = withContext(Dispatchers.IO) {
        if (expense.id == 0L) {
            expenseDao.insertExpense(expense)
        } else {
            expenseDao.updateExpense(expense)
            expense.id
        }
    }

    suspend fun deleteExpense(expenseId: Long) = withContext(Dispatchers.IO) {
        val existing = expenseDao.getExpenseWithCategoryById(expenseId)
        expenseDao.deleteExpenseById(expenseId)
        existing?.expense?.receiptUri?.let { uriStr ->
            deleteLocalReceiptIfOwned(uriStr)
        }
    }

    suspend fun setSplitSettled(expenseId: Long, settled: Boolean) = withContext(Dispatchers.IO) {
        expenseDao.updateSplitSettled(expenseId, settled)
    }

    suspend fun saveIncome(income: IncomeEntity): Long = withContext(Dispatchers.IO) {
        if (income.id == 0L) {
            incomeDao.insertIncome(income)
        } else {
            incomeDao.updateIncome(income)
            income.id
        }
    }

    suspend fun deleteIncome(incomeId: Long) = withContext(Dispatchers.IO) {
        incomeDao.deleteIncomeById(incomeId)
    }

    suspend fun addCustomCategory(name: String, iconKey: String, colorHex: Long, monthlyCap: Double) =
        withContext(Dispatchers.IO) {
            val currentCount = categoryDao.countCategories()
            categoryDao.insertCategory(
                CategoryEntity(
                    name = name.trim(),
                    iconKey = iconKey,
                    colorHex = colorHex,
                    monthlyBudgetCap = monthlyCap.coerceAtLeast(0.0),
                    isCustom = true,
                    sortOrder = currentCount
                )
            )
        }

    suspend fun updateCategoryCap(categoryId: Long, cap: Double) = withContext(Dispatchers.IO) {
        categoryDao.updateCategoryCap(categoryId, cap.coerceAtLeast(0.0))
    }

    suspend fun deleteCustomCategory(category: CategoryEntity) = withContext(Dispatchers.IO) {
        if (!category.isCustom) return@withContext
        database.withTransaction {
            val fallback = categoryDao.getFallbackCategory()
            if (fallback != null && fallback.id != category.id) {
                expenseDao.reassignCategory(category.id, fallback.id)
                categoryDao.deleteCategory(category)
            }
        }
    }

    suspend fun clearAllTransactions() = withContext(Dispatchers.IO) {
        database.withTransaction {
            expenseDao.clearAllExpenses()
            incomeDao.clearAllIncomes()
        }
        val receiptsDir = File(context.filesDir, "receipts")
        receiptsDir.listFiles()?.forEach { it.delete() }
    }

    /**
     * Copies a selected Photo Picker or camera URI into private app storage so receipts
     * remain viewable offline without requiring broad storage permissions.
     */
    suspend fun persistReceiptImage(sourceUri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val receiptsDir = File(context.filesDir, "receipts").apply { mkdirs() }
            val destFile = File(receiptsDir, "receipt_${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext null
            Uri.fromFile(destFile).toString()
        }.getOrNull()
    }

    fun createCameraReceiptUri(): Uri {
        val cameraDir = File(context.cacheDir, "camera").apply { mkdirs() }
        val photoFile = File(cameraDir, "scan_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            photoFile
        )
    }

    private fun deleteLocalReceiptIfOwned(uriString: String) {
        runCatching {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "file") {
                val file = File(uri.path ?: return)
                if (file.absolutePath.startsWith(File(context.filesDir, "receipts").absolutePath)) {
                    file.delete()
                }
            }
        }
    }
}
