package io.github.patrikstar.plaza.feature.marketplace.database

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import kotlinx.coroutines.flow.Flow

/** Every query of the marketplace; `list` is one of [ListingEntity.Lists]. In the server's order: the newest first. */
@Dao
public interface MarketplaceDao {
    @Query("SELECT * FROM marketplace_listing WHERE list = :list ORDER BY published_at DESC, id DESC")
    public suspend fun listings(list: String): List<ListingEntity>

    @Query("SELECT * FROM marketplace_listing WHERE list = :list ORDER BY published_at DESC, id DESC")
    public fun observeListings(list: String): Flow<List<ListingEntity>>

    @Query("SELECT COUNT(*) FROM marketplace_listing WHERE list = :list")
    public suspend fun count(list: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    public suspend fun save(listings: List<ListingEntity>)

    @Query("DELETE FROM marketplace_listing WHERE list = :list")
    public suspend fun deleteAll(list: String)

    @Query("SELECT * FROM marketplace_order ORDER BY created_at DESC, id DESC")
    public suspend fun orders(): List<OrderEntity>

    @Query("SELECT * FROM marketplace_order ORDER BY created_at DESC, id DESC")
    public fun observeOrders(): Flow<List<OrderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    public suspend fun saveOrders(orders: List<OrderEntity>)

    @Query("DELETE FROM marketplace_order")
    public suspend fun deleteOrders()
}
