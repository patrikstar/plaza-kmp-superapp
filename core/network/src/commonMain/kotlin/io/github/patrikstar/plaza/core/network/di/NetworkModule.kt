package io.github.patrikstar.plaza.core.network.di

import io.github.patrikstar.plaza.core.network.platformHttpEngine
import io.github.patrikstar.plaza.core.network.plazaHttpClient
import io.ktor.client.HttpClient
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create

/**
 * One client for the app: it owns a connection pool and threads. `create(::function)`, not a lambda: the Compiler
 * Plugin can't see what a lambda provides, and the graph check would miss the `HttpClient`.
 */
public val networkModule: Module = module {
    single<HttpClient> { create(::appHttpClient) }
}

private fun appHttpClient(): HttpClient = plazaHttpClient(platformHttpEngine())
