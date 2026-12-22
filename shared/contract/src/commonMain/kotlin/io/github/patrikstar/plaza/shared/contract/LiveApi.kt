package io.github.patrikstar.plaza.shared.contract

/**
 * The live connection: one WebSocket per signed-in app, shared by every feature (ADR-035, ADR-036). Each text frame is a
 * JSON object with a `type`; a feature's contract defines its own types, and whoever doesn't know one ignores it.
 *
 * The server sends the first frame when it starts to listen for the user's changes: every change from then on is
 * signalled, so that is the time to ask for everything before it.
 */
public object LiveApi {
    public const val PATH: String = "/v1/chat/live"
}
