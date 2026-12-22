package io.github.patrikstar.plaza.core.network

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

/**
 * An [HttpClient] with the app's defaults (ADR-023): JSON via kotlinx.serialization, timeouts, and non-2xx responses
 * thrown as exceptions, so [networkCall] sees every failure in one place. For third-party APIs; our server has
 * [serverHttpClient].
 *
 * @param engine the platform engine in the app ([platformHttpEngine]), `MockEngine` in tests.
 */
public fun plazaHttpClient(engine: HttpClientEngine): HttpClient = HttpClient(engine) { plazaDefaults() }

internal fun HttpClientConfig<*>.plazaDefaults() {
    // A 4xx/5xx becomes a ResponseException instead of a body that fails to parse.
    expectSuccess = true
    install(ContentNegotiation) {
        json(PlazaJson)
    }
    install(HttpTimeout) {
        connectTimeoutMillis = CONNECT_TIMEOUT_MILLIS
        requestTimeoutMillis = REQUEST_TIMEOUT_MILLIS
    }
}

/** A newer server may add fields; an older app must still read the response. */
internal val PlazaJson: Json = Json {
    ignoreUnknownKeys = true
}

private const val CONNECT_TIMEOUT_MILLIS = 10_000L
private const val REQUEST_TIMEOUT_MILLIS = 20_000L

/** OkHttp on Android, NSURLSession on iOS. */
public expect fun platformHttpEngine(): HttpClientEngine
