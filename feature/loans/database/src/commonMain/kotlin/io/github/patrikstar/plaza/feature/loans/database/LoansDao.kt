package io.github.patrikstar.plaza.feature.loans.database

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import kotlinx.coroutines.flow.Flow

/** Every query of loans. */
@Dao
public interface LoansDao {
    @Transaction
    @Query("SELECT * FROM loans_loan ORDER BY started_on, id")
    public fun observeLoans(): Flow<List<LoanWithPayments>>

    @Query("SELECT * FROM loans_application ORDER BY sent_at, id")
    public fun observeApplications(): Flow<List<LoanApplicationEntity>>

    /** Every loan had one: `false` only when there is nothing, or nothing was loaded yet. */
    @Query("SELECT EXISTS (SELECT 1 FROM loans_application)")
    public suspend fun hasApplications(): Boolean

    @Query("SELECT * FROM loans_terms ORDER BY position")
    public fun observeTerms(): Flow<List<LoanTermsEntity>>

    @Insert
    public suspend fun saveLoans(loans: List<LoanEntity>)

    @Insert
    public suspend fun savePayments(payments: List<LoanPaymentEntity>)

    @Insert
    public suspend fun saveApplications(applications: List<LoanApplicationEntity>)

    @Insert
    public suspend fun saveTerms(terms: List<LoanTermsEntity>)

    /** Their payments go with them. */
    @Query("DELETE FROM loans_loan")
    public suspend fun deleteLoans()

    @Query("DELETE FROM loans_application")
    public suspend fun deleteApplications()

    @Query("DELETE FROM loans_terms")
    public suspend fun deleteTerms()
}
