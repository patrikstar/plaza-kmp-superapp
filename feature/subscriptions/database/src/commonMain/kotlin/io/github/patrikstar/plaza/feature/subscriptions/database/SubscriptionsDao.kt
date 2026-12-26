package io.github.patrikstar.plaza.feature.subscriptions.database

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import kotlinx.coroutines.flow.Flow

/** Every query of subscriptions. */
@Dao
public interface SubscriptionsDao {
    @Query("SELECT * FROM subscriptions_subscription ORDER BY id")
    public suspend fun subscriptions(): List<SubscriptionEntity>

    @Query("SELECT * FROM subscriptions_subscription ORDER BY id")
    public fun observeSubscriptions(): Flow<List<SubscriptionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    public suspend fun saveSubscriptions(subscriptions: List<SubscriptionEntity>)

    @Query("DELETE FROM subscriptions_subscription")
    public suspend fun deleteSubscriptions()

    @Query("SELECT * FROM subscriptions_service ORDER BY name COLLATE NOCASE")
    public suspend fun services(): List<ServiceEntity>

    @Query("SELECT * FROM subscriptions_service ORDER BY name COLLATE NOCASE")
    public fun observeServices(): Flow<List<ServiceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    public suspend fun saveServices(services: List<ServiceEntity>)

    @Query("DELETE FROM subscriptions_service")
    public suspend fun deleteServices()
}
