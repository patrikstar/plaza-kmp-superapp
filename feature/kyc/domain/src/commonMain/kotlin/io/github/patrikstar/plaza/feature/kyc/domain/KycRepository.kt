package io.github.patrikstar.plaza.feature.kyc.domain

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import kotlinx.coroutines.flow.Flow

/**
 * My application to the bank (ADR-037). It is kept on the server only, so everything here needs the network, and nothing
 * personal stays on the device.
 */
public interface KycRepository {
    /** Asks for it if it isn't known yet, and fails when that does; then follows it, also when the bank answers. */
    public fun observeApplication(): Flow<IdentityApplication>

    /** Asks for it again; what is new comes to [observeApplication]. */
    public suspend fun refresh(): Outcome<Unit>

    /**
     * Replaces the draft, finished or not; a rejected application becomes a draft again. Fails with
     * [KycErrorCodes.NOT_EDITABLE].
     */
    public suspend fun saveDraft(details: PersonDetails): Outcome<Unit>

    /**
     * Adds a photo to the application, or replaces it. Photos of a document are lost when [saveDraft] changes its type.
     * Fails with [KycErrorCodes.NOT_EDITABLE].
     */
    public suspend fun savePhoto(kind: PhotoKind, jpeg: ByteArray): Outcome<Unit>

    /** Sends the saved draft; the answer comes to [observeApplication]. Sending again changes nothing. */
    public suspend fun submit(): Outcome<Unit>
}

public object KycErrorCodes {
    /** The application is being checked or was approved, maybe from another device. */
    public const val NOT_EDITABLE: String = "kyc.application.not_editable"
}
