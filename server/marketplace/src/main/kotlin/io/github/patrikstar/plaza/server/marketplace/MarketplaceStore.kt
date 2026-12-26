package io.github.patrikstar.plaza.server.marketplace

import io.github.patrikstar.plaza.feature.marketplace.contract.OrderStatuses
import io.github.patrikstar.plaza.server.common.bankCurrency
import io.github.patrikstar.plaza.shared.kernel.Money
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.exposed.v1.core.LikePattern
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.java.javaUUID
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.core.like
import org.jetbrains.exposed.v1.core.neq
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.core.plus
import org.jetbrains.exposed.v1.core.statements.UpdateBuilder
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.andWhere
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.insertIgnore
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update

/** @property photoIds the cover first; only the cover in a list. */
internal data class ListingRecord(
    val id: UUID,
    val sellerId: UUID,
    val status: ListingStatus,
    val details: ListingDetails,
    val publishedAt: Long,
    val photoIds: List<UUID> = emptyList(),
)

/** [key] is stored. */
internal enum class ListingStatus(val key: String) {
    Active("active"),

    /** Somebody has paid for it, and the order isn't over: it stays as it was bought. */
    Reserved("reserved"),
    Sold("sold"),

    /** Taken down by its seller: nobody sees it any more. */
    Removed("removed"),
}

/**
 * @property id the held payment's, too.
 * @property isByParcel the delivery service has a parcel with the same id.
 * @property deadline `null` once it is over, when [endedBy] is one of `OrderEnders`.
 */
internal data class OrderRecord(
    val id: UUID,
    val listingId: UUID,
    val sellerId: UUID,
    val buyerId: UUID,
    val title: String,
    val price: Money,
    val isByParcel: Boolean,
    val status: OrderStatus,
    val createdAt: Long,
    val deadline: Long?,
    val endedBy: String? = null,
)

/** [key] is stored, and one of `OrderStatuses`. */
internal enum class OrderStatus(val key: String) {
    Paid(OrderStatuses.PAID),
    Shipped(OrderStatuses.SHIPPED),
    HandedOver(OrderStatuses.HANDED_OVER),
    Completed(OrderStatuses.COMPLETED),
    Cancelled(OrderStatuses.CANCELLED),
}

/** @property sizes those that are here, of `PhotoSizes`. */
internal class PhotoRecord(val id: UUID, val ownerId: UUID, val listingId: UUID?, val sizes: Set<String>)

internal class MarketplaceStore(private val database: Database) {
    /**
     * Runs [block] as one transaction: if it throws, nothing it wrote is kept. JDBC blocks its thread, so it runs on the
     * IO dispatcher and not on Ktor's threads.
     */
    suspend fun <R> transaction(block: MarketplaceRecords.() -> R): R = withContext(Dispatchers.IO) {
        transaction(database) { MarketplaceRecords.block() }
    }
}

/** Works inside a [MarketplaceStore.transaction] only. The tables are created by `db/migration`, not from these objects. */
internal object MarketplaceRecords {

    /** What is for sale and matches [query], from its cursor on. */
    fun search(query: ListingQuery): List<ListingRecord> {
        val found = Listings.selectAll().where { Listings.status eq ListingStatus.Active.key }
        // As text a person typed: `%` and `_` in it are ordinary characters.
        query.words.forEach { word ->
            found.andWhere {
                Listings.searchText like
                    (LikePattern("%", LIKE_ESCAPE) + LikePattern.ofLiteral(word, LIKE_ESCAPE) + "%")
            }
        }
        query.category?.let { found.andWhere { Listings.category eq it } }
        query.condition?.let { found.andWhere { Listings.condition eq it } }
        query.currency?.let { found.andWhere { Listings.currencyCode eq it } }
        query.minPrice?.let { found.andWhere { Listings.priceMinor greaterEq it } }
        query.maxPrice?.let { found.andWhere { Listings.priceMinor lessEq it } }
        val sortedBy = if (query.isCheapestFirst) Listings.priceMinor else Listings.publishedAt
        query.after?.let { (value, id) ->
            found.andWhere {
                if (query.isCheapestFirst) {
                    (sortedBy greater value) or ((sortedBy eq value) and (Listings.id greater id))
                } else {
                    (sortedBy less value) or ((sortedBy eq value) and (Listings.id less id))
                }
            }
        }
        val order = if (query.isCheapestFirst) SortOrder.ASC else SortOrder.DESC
        return found.orderBy(sortedBy to order, Listings.id to order).limit(query.limit).map { it.toListing() }
            .withCovers()
    }

    /** Those that weren't removed, the newest first. */
    fun listingsOf(sellerId: UUID): List<ListingRecord> = Listings.selectAll()
        .where { (Listings.sellerId eq sellerId) and (Listings.status neq ListingStatus.Removed.key) }
        .orderBy(Listings.publishedAt to SortOrder.DESC, Listings.id to SortOrder.DESC)
        .map { it.toListing() }
        .withCovers()

    /** Also one that was removed. */
    fun find(id: UUID): ListingRecord? =
        Listings.selectAll().where { Listings.id eq id }.singleOrNull()?.toListing()?.withPhotos()

    /** Like [find]; nobody else can change it until the transaction ends. */
    fun lock(id: UUID): ListingRecord? =
        Listings.selectAll().where { Listings.id eq id }.forUpdate().singleOrNull()?.toListing()?.withPhotos()

    /** Without its photos. `false` if there is a listing with this id already. */
    fun add(listing: ListingRecord): Boolean = Listings.insertIgnore {
        it[id] = listing.id
        it.set(listing)
    }.insertedCount > 0

    /** Without its photos. */
    fun update(listing: ListingRecord) {
        Listings.update({ Listings.id eq listing.id }) { it.set(listing) }
    }

    /** Those of [ids] that exist; nobody else can change or delete them until the transaction ends. */
    fun lockPhotos(ids: List<UUID>): List<PhotoRecord> {
        // In one order, or two who lock the same ones could wait for one another forever.
        val rows = Photos.selectAll().where { Photos.id inList ids }.orderBy(Photos.id).forUpdate().toList()
        val sizes = PhotoFiles.select(PhotoFiles.photoId, PhotoFiles.size).where { PhotoFiles.photoId inList ids }
            .groupBy({ it[PhotoFiles.photoId] }, { it[PhotoFiles.size] })
        return rows.map { row ->
            val id = row[Photos.id]
            PhotoRecord(id, row[Photos.ownerId], row[Photos.listingId], sizes[id].orEmpty().toSet())
        }
    }

    /** The listing [listingId] has exactly these photos, in this order; the others it had are deleted. */
    fun setPhotos(listingId: UUID, photoIds: List<UUID>) {
        val had = photosOf(listOf(listingId))[listingId].orEmpty()
        deletePhotos(had - photoIds.toSet())
        photoIds.forEachIndexed { index, id ->
            Photos.update({ Photos.id eq id }) {
                it[Photos.listingId] = listingId
                it[position] = index
            }
        }
    }

    /** Changes nothing if there is one with this id. */
    fun addPhoto(id: UUID, ownerId: UUID, uploadedAt: Long) {
        Photos.insertIgnore {
            it[Photos.id] = id
            it[Photos.ownerId] = ownerId
            it[position] = 0
            it[Photos.uploadedAt] = uploadedAt
        }
    }

    /** Changes nothing if the photo has this size already. */
    fun addPhotoFile(photoId: UUID, size: String, jpeg: ByteArray) {
        PhotoFiles.insertIgnore {
            it[PhotoFiles.photoId] = photoId
            it[PhotoFiles.size] = size
            it[PhotoFiles.jpeg] = jpeg
        }
    }

    /** Of a listing, or [userId]'s own: nobody else has to know about one that isn't published. */
    fun photoFile(id: UUID, size: String, userId: UUID): ByteArray? {
        val photo = Photos.selectAll().where { Photos.id eq id }.singleOrNull() ?: return null
        if (photo[Photos.listingId] == null && photo[Photos.ownerId] != userId) return null
        return PhotoFiles.select(PhotoFiles.jpeg)
            .where { (PhotoFiles.photoId eq id) and (PhotoFiles.size eq size) }
            .singleOrNull()?.get(PhotoFiles.jpeg)
    }

    fun deleteUnusedPhotos(uploadedBefore: Long): Int =
        Photos.deleteWhere { listingId.isNull() and (uploadedAt less uploadedBefore) }

    private fun deletePhotos(ids: List<UUID>) {
        if (ids.isNotEmpty()) Photos.deleteWhere { id inList ids }
    }

    /** The first photo of each of [listingIds] that has one. */
    fun covers(listingIds: List<UUID>): Map<UUID, UUID> =
        photosOf(listingIds, onlyCovers = true).mapValues { (_, photoIds) -> photoIds.first() }

    /** Bought or sold by [userId], the newest first. */
    fun ordersOf(userId: UUID): List<OrderRecord> = Orders.selectAll()
        .where { (Orders.buyerId eq userId) or (Orders.sellerId eq userId) }
        .orderBy(Orders.createdAt to SortOrder.DESC, Orders.id to SortOrder.DESC)
        .map { it.toOrder() }

    fun findOrder(id: UUID): OrderRecord? = Orders.selectAll().where { Orders.id eq id }.singleOrNull()?.toOrder()

    /** Like [findOrder]; nobody else can change it until the transaction ends. */
    fun lockOrder(id: UUID): OrderRecord? =
        Orders.selectAll().where { Orders.id eq id }.forUpdate().singleOrNull()?.toOrder()

    fun addOrder(order: OrderRecord) {
        Orders.insert {
            it[id] = order.id
            it[listingId] = order.listingId
            it[sellerId] = order.sellerId
            it[buyerId] = order.buyerId
            it[title] = order.title
            it[priceMinor] = order.price.amountMinor
            it[currencyCode] = order.price.currency.code
            it[byParcel] = order.isByParcel
            it[status] = order.status.key
            it[createdAt] = order.createdAt
            it[deadline] = order.deadline
            it[endedBy] = order.endedBy
        }
    }

    /** Only how far it is: what was bought never changes. */
    fun updateOrder(order: OrderRecord) {
        Orders.update({ Orders.id eq order.id }) {
            it[status] = order.status.key
            it[deadline] = order.deadline
            it[endedBy] = order.endedBy
        }
    }

    /** Those that end by themselves, the longest overdue first. */
    fun dueOrders(now: Long): List<UUID> = Orders.select(Orders.id).where { Orders.deadline lessEq now }
        .orderBy(Orders.deadline)
        .map { it[Orders.id] }

    private fun ResultRow.toOrder() = OrderRecord(
        id = this[Orders.id],
        listingId = this[Orders.listingId],
        sellerId = this[Orders.sellerId],
        buyerId = this[Orders.buyerId],
        title = this[Orders.title],
        price = Money(this[Orders.priceMinor], bankCurrency(this[Orders.currencyCode])),
        isByParcel = this[Orders.byParcel],
        status = OrderStatus.entries.first { it.key == this[Orders.status] },
        createdAt = this[Orders.createdAt],
        deadline = this[Orders.deadline],
        endedBy = this[Orders.endedBy],
    )

    private fun photosOf(listingIds: List<UUID>, onlyCovers: Boolean = false): Map<UUID, List<UUID>> {
        val photos = Photos.select(Photos.id, Photos.listingId).where { Photos.listingId inList listingIds }
        if (onlyCovers) photos.andWhere { Photos.position eq 0 }
        return photos.orderBy(Photos.position).groupBy({ checkNotNull(it[Photos.listingId]) }, { it[Photos.id] })
    }

    private fun ListingRecord.withPhotos() = copy(photoIds = photosOf(listOf(id))[id].orEmpty())

    private fun List<ListingRecord>.withCovers(): List<ListingRecord> {
        val covers = photosOf(map { it.id }, onlyCovers = true)
        return map { it.copy(photoIds = covers[it.id].orEmpty()) }
    }

    private fun UpdateBuilder<*>.set(listing: ListingRecord) {
        val details = listing.details
        this[Listings.sellerId] = listing.sellerId
        this[Listings.status] = listing.status.key
        this[Listings.title] = details.title
        this[Listings.description] = details.description
        this[Listings.priceMinor] = details.price.amountMinor
        this[Listings.currencyCode] = details.price.currency.code
        this[Listings.category] = details.category
        this[Listings.condition] = details.condition
        this[Listings.city] = details.city
        this[Listings.publishedAt] = listing.publishedAt
        this[Listings.searchText] = "${details.title} ${details.description}".lowercase()
    }

    private fun ResultRow.toListing() = ListingRecord(
        id = this[Listings.id],
        sellerId = this[Listings.sellerId],
        status = ListingStatus.entries.first { it.key == this[Listings.status] },
        details = ListingDetails(
            title = this[Listings.title],
            description = this[Listings.description],
            price = Money(this[Listings.priceMinor], bankCurrency(this[Listings.currencyCode])),
            category = this[Listings.category],
            condition = this[Listings.condition],
            city = this[Listings.city],
        ),
        publishedAt = this[Listings.publishedAt],
    )
}

/** Both parts of a pattern need the same one to be joined. */
private const val LIKE_ESCAPE = '\\'

private object Listings : Table("marketplace_listing") {
    val id = javaUUID("id")
    val sellerId = javaUUID("seller_id")
    val status = text("status")
    val title = text("title")
    val description = text("description")
    val priceMinor = long("price_minor")
    val currencyCode = text("currency_code")
    val category = text("category")
    val condition = text("condition")
    val city = text("city")
    val publishedAt = long("published_at")
    val searchText = text("search_text")
}

private object Photos : Table("marketplace_photo") {
    val id = javaUUID("id")
    val ownerId = javaUUID("owner_id")
    val listingId = javaUUID("listing_id").nullable()
    val position = integer("position")
    val uploadedAt = long("uploaded_at")
}

private object PhotoFiles : Table("marketplace_photo_file") {
    val photoId = javaUUID("photo_id")
    val size = text("size")
    val jpeg = binary("jpeg")
}

private object Orders : Table("marketplace_order") {
    val id = javaUUID("id")
    val listingId = javaUUID("listing_id")
    val sellerId = javaUUID("seller_id")
    val buyerId = javaUUID("buyer_id")
    val title = text("title")
    val priceMinor = long("price_minor")
    val currencyCode = text("currency_code")
    val status = text("status")
    val byParcel = bool("by_parcel")
    val createdAt = long("created_at")
    val deadline = long("deadline").nullable()
    val endedBy = text("ended_by").nullable()
}
