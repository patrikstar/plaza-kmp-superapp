package io.github.patrikstar.plaza.core.network

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.auth.Auth
import io.ktor.client.plugins.auth.providers.BearerTokens
import io.ktor.client.plugins.auth.providers.bearer
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.resources.Resources
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.pingInterval
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.request
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.URLProtocol
import io.ktor.http.Url
import io.ktor.http.contentType
import io.ktor.http.encodedPath
import io.ktor.http.isSecure
import io.ktor.http.takeFrom
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.Flow

/** Where our server is, e.g. `http://localhost:8080`. Each assembler binds one: it differs by build. */
public class ServerAddress(public val url: String)

/**
 * Our server as the signed-in user (ADR-034): every request carries their access token. A type of its own, so nobody
 * gets it by asking for an [HttpClient], and the token can't go to a third-party API.
 */
public class ServerClient(
    private val server: HttpClient,
    private val address: ServerAddress,
    private val demo: () -> HttpClient? = { null },
) {
    /** Ask for it on every request: during a demo it is another one ([DemoServer]). */
    public val http: HttpClient get() = demo() ?: server

    /**
     * Opens a WebSocket at [path], as the signed-in user, for as long as [block] runs. It ends when the connection does;
     * throws what a request would when there is no connection to begin with.
     */
    public suspend fun webSocket(path: String, block: suspend DefaultClientWebSocketSession.() -> Unit) {
        server.webSocket(
            request = {
                url {
                    takeFrom(address.url)
                    protocol = if (protocol.isSecure()) URLProtocol.WSS else URLProtocol.WS
                    encodedPath = path
                }
            },
            block = block,
        )
    }
}

/** Who is signed in, for data that belongs to them. Auth's data layer implements it. */
public interface CurrentUser {
    /** `null` while signed out. */
    public val id: Flow<String?>
}

/** The signed-in user's tokens, for [signedInServerClient]. */
public interface SessionTokens {
    /** `null` while signed out. */
    public suspend fun accessToken(): String?

    /**
     * The server refused [rejected]: the access token to try again with, or `null` when the session is over. Throws
     * what the call to the server threw when it can't be known (no connection).
     */
    public suspend fun refresh(rejected: String?): String?
}

/** Our server without a user: signing in and refreshing tokens. */
public fun serverHttpClient(engine: HttpClientEngine, address: ServerAddress): HttpClient =
    HttpClient(engine) { serverDefaults(address) }

/**
 * Our server with [tokens]: an expired access token is refreshed and the request sent again, unseen by the caller.
 * Requests that fail together share one refresh.
 *
 * @param demo what to use instead, while it isn't `null`.
 */
public fun signedInServerClient(
    engine: HttpClientEngine,
    address: ServerAddress,
    tokens: SessionTokens,
    demo: () -> HttpClient? = { null },
): ServerClient {
    val serverHost = Url(address.url).host
    val client = HttpClient(engine) {
        serverDefaults(address)
        // Notices a connection that is gone without a word. OkHttp has its own (`platformHttpEngine`).
        install(WebSockets) { pingInterval = WEB_SOCKET_PING_INTERVAL }
        install(Auth) {
            // By default another host's 401 would be answered with the token.
            reAuthorizeOnResponse { response ->
                response.status == HttpStatusCode.Unauthorized && response.request.url.host == serverHost
            }
            bearer {
                // The session's storage is the one place that knows them: a copy here would outlive a sign-out.
                cacheTokens = false
                // The server has already replaced the refresh token when its answer arrives: the new one must be saved.
                nonCancellableRefresh = true
                loadTokens { tokens.accessToken()?.toBearer() }
                refreshTokens { tokens.refresh(rejected = response.sentAccessToken())?.toBearer() }
                sendWithoutRequest { request -> request.url.host == serverHost }
            }
        }
    }
    return ServerClient(client, address, demo)
}

private fun HttpClientConfig<*>.serverDefaults(address: ServerAddress) {
    plazaDefaults()
    install(Resources)
    defaultRequest {
        url(address.url)
        contentType(ContentType.Application.Json)
    }
}

/** Not `oldTokens`: without a cache those are the stored tokens, which another request may have refreshed already. */
private fun HttpResponse.sentAccessToken(): String? = request.headers[HttpHeaders.Authorization]?.removePrefix(
    "Bearer ",
)

internal val WEB_SOCKET_PING_INTERVAL: Duration = 20.seconds

/** Without the refresh token: [SessionTokens] keeps it to itself. */
private fun String.toBearer() = BearerTokens(accessToken = this, refreshToken = null)
