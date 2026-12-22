package io.github.patrikstar.plaza.core.network

import io.ktor.client.engine.HttpClientEngine

/**
 * Stands in for our server while somebody looks around without an account (ADR-040): it answers inside the app and
 * forgets everything afterwards. Auth's data layer switches to it, so no other feature knows about the demo.
 */
public interface DemoServer {
    public val engine: HttpClientEngine

    /** What `LiveApi` is on the server. */
    public val live: LiveSocket

    /** Whatever was done before is gone: everything is as at the first visit. */
    public suspend fun restart()
}
