package io.github.patrikstar.plaza.feature.tickets.database

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import kotlinx.coroutines.flow.Flow

/** Every query of tickets. */
@Dao
public interface TicketsDao {
    @Query("SELECT * FROM tickets_city ORDER BY name COLLATE NOCASE")
    public fun observeCities(): Flow<List<CityEntity>>

    @Transaction
    @Query("SELECT * FROM tickets_order ORDER BY starts_at DESC, id")
    public fun observeOrders(): Flow<List<OrderWithTickets>>

    @Query("SELECT EXISTS (SELECT 1 FROM tickets_order)")
    public suspend fun hasOrders(): Boolean

    @Insert
    public suspend fun saveCities(cities: List<CityEntity>)

    @Insert
    public suspend fun saveOrders(orders: List<TicketOrderEntity>)

    @Insert
    public suspend fun saveTickets(tickets: List<TicketEntity>)

    @Query("DELETE FROM tickets_city")
    public suspend fun deleteCities()

    /** Their tickets go with them. */
    @Query("DELETE FROM tickets_order")
    public suspend fun deleteOrders()
}
