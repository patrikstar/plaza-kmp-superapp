package io.github.patrikstar.plaza.server.kyc

import io.github.patrikstar.plaza.feature.kyc.contract.ApplicationDetails
import io.github.patrikstar.plaza.feature.kyc.contract.ApplicationStatuses
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.java.javaUUID
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.insertIgnore
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update

/** [details] is a plain class, so `toString()` shows nothing personal. */
internal data class ApplicationRecord(
    val userId: UUID,
    val id: UUID,
    val status: String,
    val details: ApplicationDetails,
    val rejection: String? = null,
    val reviewEndsAt: Long? = null,
) {
    val isEditable: Boolean get() = status == ApplicationStatuses.DRAFT || status == ApplicationStatuses.REJECTED
}

internal class KycStore(private val database: Database) {
    /**
     * Runs [block] as one transaction: if it throws, nothing it wrote is kept. JDBC blocks its thread, so it runs on the
     * IO dispatcher and not on Ktor's threads.
     */
    suspend fun <R> transaction(block: KycRecords.() -> R): R = withContext(Dispatchers.IO) {
        transaction(database) { KycRecords.block() }
    }
}

/** Works inside a [KycStore.transaction] only. The tables are created by `db/migration`, not from these objects. */
internal object KycRecords {

    fun find(userId: UUID): ApplicationRecord? =
        Applications.selectAll().where { Applications.userId eq userId }.singleOrNull()?.toApplication()

    /** Nobody else changes it until the transaction ends. `null` when it doesn't exist. */
    fun lock(userId: UUID): ApplicationRecord? = Applications.selectAll().where { Applications.userId eq userId }
        .forUpdate().singleOrNull()?.toApplication()

    fun dueForReview(now: Long): List<ApplicationRecord> = Applications.selectAll()
        .where { (Applications.status eq ApplicationStatuses.IN_REVIEW) and (Applications.reviewEndsAt lessEq now) }
        .orderBy(Applications.reviewEndsAt)
        .map { it.toApplication() }

    /** Changes nothing if the person has one. */
    fun addDraft(userId: UUID) {
        Applications.insertIgnore {
            it[Applications.userId] = userId
            it[id] = UUID.randomUUID()
            it[status] = ApplicationStatuses.DRAFT
        }
    }

    fun update(application: ApplicationRecord) {
        val details = application.details
        Applications.update({ Applications.userId eq application.userId }) {
            it[status] = application.status
            it[rejection] = application.rejection
            it[reviewEndsAt] = application.reviewEndsAt
            it[firstName] = details.firstName
            it[lastName] = details.lastName
            it[birthDate] = details.birthDate
            it[taxNumber] = details.taxNumber
            it[documentType] = details.documentType
            it[documentNumber] = details.documentNumber
            it[documentExpiresOn] = details.documentExpiresOn
            it[country] = details.country
            it[city] = details.city
            it[street] = details.street
            it[postalCode] = details.postalCode
            it[currencyCode] = details.currency
        }
    }

    fun photoKinds(userId: UUID): List<String> =
        Photos.select(Photos.kind).where { Photos.userId eq userId }.orderBy(Photos.kind).map { it[Photos.kind] }

    fun replacePhoto(userId: UUID, kind: String, jpeg: ByteArray) {
        deletePhotos(userId, listOf(kind))
        Photos.insert {
            it[Photos.userId] = userId
            it[Photos.kind] = kind
            it[Photos.jpeg] = jpeg
        }
    }

    fun deletePhotos(userId: UUID, kinds: List<String>) {
        Photos.deleteWhere { (Photos.userId eq userId) and (kind inList kinds) }
    }

    private fun ResultRow.toApplication() = ApplicationRecord(
        userId = this[Applications.userId],
        id = this[Applications.id],
        status = this[Applications.status],
        details = ApplicationDetails(
            firstName = this[Applications.firstName],
            lastName = this[Applications.lastName],
            birthDate = this[Applications.birthDate],
            taxNumber = this[Applications.taxNumber],
            documentType = this[Applications.documentType],
            documentNumber = this[Applications.documentNumber],
            documentExpiresOn = this[Applications.documentExpiresOn],
            country = this[Applications.country],
            city = this[Applications.city],
            street = this[Applications.street],
            postalCode = this[Applications.postalCode],
            currency = this[Applications.currencyCode],
        ),
        rejection = this[Applications.rejection],
        reviewEndsAt = this[Applications.reviewEndsAt],
    )
}

private object Applications : Table("kyc_application") {
    val userId = javaUUID("user_id")
    val id = javaUUID("id")
    val status = text("status")
    val rejection = text("rejection").nullable()
    val firstName = text("first_name").nullable()
    val lastName = text("last_name").nullable()
    val birthDate = text("birth_date").nullable()
    val taxNumber = text("tax_number").nullable()
    val documentType = text("document_type").nullable()
    val documentNumber = text("document_number").nullable()
    val documentExpiresOn = text("document_expires_on").nullable()
    val country = text("country").nullable()
    val city = text("city").nullable()
    val street = text("street").nullable()
    val postalCode = text("postal_code").nullable()
    val currencyCode = text("currency_code").nullable()
    val reviewEndsAt = long("review_ends_at").nullable()
}

private object Photos : Table("kyc_photo") {
    val userId = javaUUID("user_id")
    val kind = text("kind")
    val jpeg = binary("jpeg")
}
