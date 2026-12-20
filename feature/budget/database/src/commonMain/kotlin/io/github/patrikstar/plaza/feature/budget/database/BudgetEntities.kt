package io.github.patrikstar.plaza.feature.budget.database

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey

/**
 * The budget itself: one row (ADR-026). Its currency is fixed when the row is created; every amount in the database
 * is in it, in minor units.
 */
@Entity(tableName = "budget")
public data class BudgetEntity(
    @PrimaryKey val id: Int = SINGLE_ROW_ID,
    @ColumnInfo(name = "currency_code") val currencyCode: String,
    @ColumnInfo(name = "currency_fraction_digits") val currencyFractionDigits: Int,
) {
    public companion object {
        public const val SINGLE_ROW_ID: Int = 1
    }
}

/**
 * [presetKey] is set for the categories the budget starts with (their name is localized by the UI, so [name] is
 * empty); unique, so creating the presets twice can't duplicate them. [position] orders the list.
 */
@Entity(
    tableName = "budget_category",
    indices = [Index(value = ["preset_key"], unique = true)],
)
public data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(name = "preset_key") val presetKey: String?,
    @ColumnInfo(name = "color_index") val colorIndex: Int,
    @ColumnInfo(name = "monthly_limit_minor") val monthlyLimitMinor: Long?,
    val position: Int,
)

/**
 * A category can't be deleted while it has expenses (`RESTRICT`). The Split pair and the bank transaction are unique:
 * an expense is imported once (SQLite allows any number of rows where they are `NULL`). [dateEpochDay] is indexed:
 * months are day ranges.
 */
@Entity(
    tableName = "budget_expense",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["category_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["category_id"]),
        Index(value = ["date_epoch_day"]),
        Index(value = ["split_group_id", "split_expense_id"], unique = true),
        Index(value = ["bank_transaction_id"], unique = true),
    ],
)
public data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "category_id") val categoryId: Long,
    val title: String,
    @ColumnInfo(name = "amount_minor") val amountMinor: Long,
    @ColumnInfo(name = "date_epoch_day") val dateEpochDay: Long,
    @ColumnInfo(name = "split_group_id") val splitGroupId: String? = null,
    @ColumnInfo(name = "split_expense_id") val splitExpenseId: String? = null,
    /** A card payment imported from Banking (ADR-029). */
    @ColumnInfo(name = "bank_transaction_id") val bankTransactionId: String? = null,
)
