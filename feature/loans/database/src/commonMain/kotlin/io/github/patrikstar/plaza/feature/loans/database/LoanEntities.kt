package io.github.patrikstar.plaza.feature.loans.database

import androidx.room3.ColumnInfo
import androidx.room3.Embedded
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.PrimaryKey
import androidx.room3.Relation

/**
 * A loan as the server last described it (ADR-055). Days are ISO 8601.
 *
 * @property status a stable key; a newer server may send one this app doesn't know.
 */
@Entity(tableName = "loans_loan")
public data class LoanEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "currency_code") val currencyCode: String,
    @ColumnInfo(name = "amount_minor") val amountMinor: Long,
    val months: Int,
    @ColumnInfo(name = "rate_basis_points") val rateBasisPoints: Int,
    @ColumnInfo(name = "started_on") val startedOn: String,
    val status: String,
    @ColumnInfo(name = "owed_minor") val owedMinor: Long,
    @ColumnInfo(name = "payoff_minor") val payoffMinor: Long,
    @ColumnInfo(name = "repaid_on") val repaidOn: String?,
)

/** A payment of a loan's schedule. @property status a stable key. */
@Entity(
    tableName = "loans_payment",
    primaryKeys = ["loan_id", "number"],
    foreignKeys = [
        ForeignKey(
            entity = LoanEntity::class,
            parentColumns = ["id"],
            childColumns = ["loan_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
public data class LoanPaymentEntity(
    @ColumnInfo(name = "loan_id") val loanId: String,
    val number: Int,
    @ColumnInfo(name = "due_on") val dueOn: String,
    @ColumnInfo(name = "amount_minor") val amountMinor: Long,
    val status: String,
    @ColumnInfo(name = "paid_on") val paidOn: String?,
)

/** The payments come in no particular order: sort by `number`. */
public data class LoanWithPayments(
    @Embedded val loan: LoanEntity,
    @Relation(parentColumns = ["id"], entityColumns = ["loan_id"])
    val payments: List<LoanPaymentEntity>,
)

/**
 * The last application in its currency.
 *
 * @property status a stable key, like [rejection].
 * @property sentAt epoch milliseconds, like [offerEndsAt].
 */
@Entity(tableName = "loans_application")
public data class LoanApplicationEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "currency_code") val currencyCode: String,
    @ColumnInfo(name = "amount_minor") val amountMinor: Long,
    val months: Int,
    @ColumnInfo(name = "rate_basis_points") val rateBasisPoints: Int,
    val status: String,
    @ColumnInfo(name = "sent_at") val sentAt: Long,
    val rejection: String?,
    @ColumnInfo(name = "offer_minor") val offerMinor: Long?,
    @ColumnInfo(name = "offer_ends_at") val offerEndsAt: Long?,
)

/** What can be asked for. @property position the server's order. */
@Entity(tableName = "loans_terms")
public data class LoanTermsEntity(
    @PrimaryKey @ColumnInfo(name = "currency_code") val currencyCode: String,
    val position: Int,
    @ColumnInfo(name = "rate_basis_points") val rateBasisPoints: Int,
    @ColumnInfo(name = "min_minor") val minMinor: Long,
    @ColumnInfo(name = "max_minor") val maxMinor: Long,
)
