package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        CategoryEntity::class,
        ExpenseEntity::class,
        IncomeEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class CampusLedgerDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun incomeDao(): IncomeDao

    companion object {
        @Volatile
        private var INSTANCE: CampusLedgerDatabase? = null

        val DEFAULT_CATEGORIES: List<CategoryEntity> = listOf(
            CategoryEntity(name = "Food/Canteen", iconKey = "food", colorHex = 0xFF0F766E, monthlyBudgetCap = 180.0, isCustom = false, sortOrder = 0),
            CategoryEntity(name = "Rent/Hostel", iconKey = "home", colorHex = 0xFF2563EB, monthlyBudgetCap = 220.0, isCustom = false, sortOrder = 1),
            CategoryEntity(name = "Transport", iconKey = "transport", colorHex = 0xFFD97706, monthlyBudgetCap = 60.0, isCustom = false, sortOrder = 2),
            CategoryEntity(name = "Books/Tuition", iconKey = "books", colorHex = 0xFF7C3AED, monthlyBudgetCap = 80.0, isCustom = false, sortOrder = 3),
            CategoryEntity(name = "Subscriptions", iconKey = "subscriptions", colorHex = 0xFFDB2777, monthlyBudgetCap = 30.0, isCustom = false, sortOrder = 4),
            CategoryEntity(name = "Social/Hangouts", iconKey = "social", colorHex = 0xFFEA580C, monthlyBudgetCap = 70.0, isCustom = false, sortOrder = 5),
            CategoryEntity(name = "Personal Care", iconKey = "personal", colorHex = 0xFF059669, monthlyBudgetCap = 40.0, isCustom = false, sortOrder = 6),
            CategoryEntity(name = "Miscellaneous", iconKey = "misc", colorHex = 0xFF475569, monthlyBudgetCap = 50.0, isCustom = false, sortOrder = 7)
        )

        fun getInstance(context: Context): CampusLedgerDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(appContext: Context): CampusLedgerDatabase {
            lateinit var db: CampusLedgerDatabase
            db = Room.databaseBuilder(
                appContext,
                CampusLedgerDatabase::class.java,
                "campus_ledger.db"
            )
                .addCallback(object : Callback() {
                    override fun onCreate(sqliteDb: SupportSQLiteDatabase) {
                        super.onCreate(sqliteDb)
                        CoroutineScope(Dispatchers.IO).launch {
                            db.categoryDao().insertCategories(DEFAULT_CATEGORIES)
                        }
                    }
                })
                .build()
            return db
        }
    }
}
