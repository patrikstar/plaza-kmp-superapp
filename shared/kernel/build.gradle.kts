// Domain kernel (ADR-002): pure money rules shared by the KMP clients AND the Ktor server.
// stdlib only — no coroutines, no IO, no platform code. Deterministic on every target.
plugins {
    alias(libs.plugins.plaza.kmp.library)
}

kotlin {
    // The server (server/*) is a plain JVM app; Android and iOS come from the convention plugin.
    jvm()
}
