package io.github.patrikstar.plaza.core.network.di

import io.github.patrikstar.plaza.core.network.platformHttpEngine
import io.github.patrikstar.plaza.core.network.plazaHttpClient
import io.ktor.client.HttpClient
import org.koin.core.module.Module
import org.koin.dsl.module

/**
 * One client for the app: it owns a connection pool and threads. The classic `single { }`, because the client is
 * built by a factory function, not a constructor the compiler plugin could call.
 */
public val networkModule: Module = module {
    single<HttpClient> { plazaHttpClient(platformHttpEngine()) }
}
