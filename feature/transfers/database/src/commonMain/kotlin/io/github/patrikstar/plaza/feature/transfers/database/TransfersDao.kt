package io.github.patrikstar.plaza.feature.transfers.database

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import kotlinx.coroutines.flow.Flow

/** Every query of transfers. Flows emit again whenever a table they read changes. */
@Dao
public interface TransfersDao {

    /** `null` until the first answer of the server is here. */
    @Query("SELECT version FROM transfers_sync")
    public suspend fun syncedVersion(): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    public suspend fun saveSync(sync: TransfersSyncEntity)

    /** Nothing refers to these rows, so replacing one is safe. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    public suspend fun savePayment(payment: PaymentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    public suspend fun savePersonTransfers(transfers: List<PersonTransferEntity>)

    @Query("DELETE FROM transfers_recipient")
    public suspend fun deleteRecipients()

    @Insert
    public suspend fun insertRecipients(recipients: List<RecipientEntity>)

    @Query("SELECT * FROM transfers_recipient ORDER BY last_used_at DESC, id")
    public fun observeRecipients(): Flow<List<RecipientEntity>>

    @Query("SELECT * FROM transfers_person_transfer")
    public fun observePersonTransfers(): Flow<List<PersonTransferEntity>>

    @Query("SELECT * FROM transfers_payment WHERE id = :id")
    public fun observePayment(id: String): Flow<PaymentEntity?>

    @Query("SELECT * FROM transfers_payment WHERE id = :id")
    public suspend fun payment(id: String): PaymentEntity?

    @Query("SELECT COUNT(*) FROM transfers_payment WHERE needs_delivery = 1")
    public fun observeUndeliveredCount(): Flow<Int>

    @Query("SELECT * FROM transfers_payment WHERE needs_delivery = 1 ORDER BY settled_at, id")
    public suspend fun undeliveredPayments(): List<PaymentEntity>

    @Query("UPDATE transfers_payment SET needs_delivery = 0 WHERE id = :id")
    public suspend fun markDelivered(id: String)
}
