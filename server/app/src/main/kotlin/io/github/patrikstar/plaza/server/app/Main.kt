package io.github.patrikstar.plaza.server.app

import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty

fun main() {
    val config = serverConfig()
    embeddedServer(Netty, port = config.port, host = config.host) { plazaServer() }.start(wait = true)
}
