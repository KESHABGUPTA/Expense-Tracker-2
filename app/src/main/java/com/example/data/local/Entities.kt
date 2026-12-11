package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val iconKey: String,
    val colorHex: Long,
    val monthlyBudgetCap: Double = 0.0,
    val isCustom: Boolean = false,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "expenses",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["categoryId"]),
        Index(value = ["timestamp"]),
        Index(value = ["paymentMode"])
    ]
)
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val amount: Double,
    val currencyCode: String,
    val categoryId: Long,
    val timestamp: Long,
    val paymentMode: String,
    val title: String = "",
    val notes: String = "",
    val tagsCsv: String = "",
    val receiptUri: String? = null,
    val isRecurring: Boolean = false,
    val isSplit: Boolean = false,
    val splitWith: String = "",
    val splitOwedAmount: Double = 0.0,
    val splitSettled: Boolean = false
) {
    fun parsedTags(): List<String> = tagsCsv
        .split(",")
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .map { if (it.startsWith("#")) it else "#$it" }
}

@Entity(
    tableName = "incomes",
    indices = [Index(value = ["timestamp"])]
)
data class IncomeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val amount: Double,
    val currencyCode: String,
    val sourceType: String,
    val title: String,
    val notes: String = "",
    val timestamp: Long,
    val isRecurring: Boolean = false
)

data class ExpenseWithCategory(
    @Embedded val expense: ExpenseEntity,
    @Relation(
        parentColumn = "categoryId",
        entityColumn = "id"
    )
    val category: CategoryEntity
)
