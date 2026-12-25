package io.github.patrikstar.plaza.feature.marketplace.domain

import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.jvm.JvmInline
import kotlinx.datetime.LocalDate

@JvmInline
public value class ListingId(public val value: String)

public enum class ListingCategory { Electronics, Home, Clothes, Kids, Sport, Transport, Books, Other }

public enum class ListingCondition { New, Used }

public enum class ListingStatus {
    Active,

    /** Somebody has paid for it, and the order isn't over. */
    Reserved,
    Sold,
}

/** A listing in a list. Only mine can have another [status] than active there. */
public data class ListingSummary(
    val id: ListingId,
    val title: String,
    val price: Money,
    val category: ListingCategory,
    val condition: ListingCondition,
    val city: String,
    val coverUrl: String,
    val status: ListingStatus = ListingStatus.Active,
)

/**
 * @property sellerId their user id.
 * @property photos in the seller's order, the cover first.
 * @property publishedOn the day where the user is; an edit doesn't change it.
 */
public data class Listing(
    val id: ListingId,
    val sellerId: String,
    val sellerName: String,
    val isMine: Boolean,
    val title: String,
    val description: String,
    val price: Money,
    val category: ListingCategory,
    val condition: ListingCondition,
    val city: String,
    val photos: List<ListingPhoto>,
    val publishedOn: LocalDate,
    val status: ListingStatus = ListingStatus.Active,
)

/** A photo on the server; what is under its addresses never changes. */
public data class ListingPhoto(val id: String, val fullUrl: String, val previewUrl: String)

/** What a seller fills in. @property photos the cover first. */
public data class ListingDraft(
    val title: String,
    val description: String,
    val price: Money,
    val category: ListingCategory,
    val condition: ListingCondition,
    val city: String,
    val photos: List<DraftPhoto>,
)

public sealed interface DraftPhoto {
    public val id: String

    /** The listing has it already. */
    public data class Kept(override val id: String) : DraftPhoto

    /** From this device, as two JPEGs. */
    public class New(override val id: String, public val full: ByteArray, public val preview: ByteArray) : DraftPhoto
}
