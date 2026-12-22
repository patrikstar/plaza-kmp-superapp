package io.github.patrikstar.plaza.feature.kyc.data

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.network.LiveConnection
import io.github.patrikstar.plaza.core.network.ServerClient
import io.github.patrikstar.plaza.core.network.networkCall
import io.github.patrikstar.plaza.feature.kyc.contract.ApplicationDetails
import io.github.patrikstar.plaza.feature.kyc.contract.ApplicationResponse
import io.github.patrikstar.plaza.feature.kyc.contract.KycApi
import io.github.patrikstar.plaza.feature.kyc.contract.KycSignal
import io.ktor.client.call.body
import io.ktor.client.plugins.resources.get
import io.ktor.client.plugins.resources.post
import io.ktor.client.plugins.resources.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType

/** The identity check on the server (ADR-037), as the signed-in user. Its error codes are `KycErrorCodes`. */
internal interface KycServer {
    suspend fun application(): Outcome<ApplicationResponse>

    suspend fun saveDraft(details: ApplicationDetails): Outcome<Unit>

    /** @param kind one of `PhotoKinds`. */
    suspend fun savePhoto(kind: String, jpeg: ByteArray): Outcome<Unit>

    suspend fun submit(): Outcome<Unit>

    /**
     * Calls [onChange] whenever there may be something new, first of all when the connection opens. Throws when it can't
     * be opened, or is lost.
     */
    suspend fun listen(onChange: suspend () -> Unit)
}

internal class KtorKycServer(
    private val client: ServerClient,
    private val live: LiveConnection,
) : KycServer {
    private val http get() = client.http

    override suspend fun application(): Outcome<ApplicationResponse> = networkCall { http.get(KycApi()).body() }

    override suspend fun saveDraft(details: ApplicationDetails): Outcome<Unit> = networkCall {
        http.put(KycApi.Draft()) { setBody(details) }
    }

    override suspend fun savePhoto(kind: String, jpeg: ByteArray): Outcome<Unit> = networkCall {
        http.put(KycApi.Photo(kind)) {
            contentType(ContentType.Image.JPEG)
            setBody(jpeg)
        }
    }

    override suspend fun submit(): Outcome<Unit> = networkCall { http.post(KycApi.Submit()) }

    override suspend fun listen(onChange: suspend () -> Unit) {
        var isFirst = true
        live.listen { frame ->
            if (isFirst || frame == KycSignal.CHANGED) onChange()
            isFirst = false
        }
    }
}
