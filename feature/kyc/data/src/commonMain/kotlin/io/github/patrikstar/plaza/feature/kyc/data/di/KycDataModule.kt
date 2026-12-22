package io.github.patrikstar.plaza.feature.kyc.data.di

import io.github.patrikstar.plaza.core.network.CurrentUser
import io.github.patrikstar.plaza.core.network.LiveConnection
import io.github.patrikstar.plaza.core.network.ServerClient
import io.github.patrikstar.plaza.feature.kyc.api.IdentityStatusSource
import io.github.patrikstar.plaza.feature.kyc.data.KtorKycServer
import io.github.patrikstar.plaza.feature.kyc.data.KycServer
import io.github.patrikstar.plaza.feature.kyc.data.ServerKycRepository
import io.github.patrikstar.plaza.feature.kyc.domain.KycRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.koin.core.module.Module
import org.koin.dsl.binds
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create

/**
 * Needs `ServerClient`, `LiveConnection` and `CurrentUser` from Auth. One repository is also Banking's
 * [IdentityStatusSource]. It starts with the app: the bank's answer shows wherever the user is.
 */
public val kycDataModule: Module = module {
    single<KycServer> { create(::kycServer) }
    single<ServerKycRepository>(createdAtStart = true) { create(::serverKycRepository) } binds
        arrayOf(KycRepository::class, IdentityStatusSource::class)
}

private fun kycServer(client: ServerClient, live: LiveConnection): KycServer = KtorKycServer(client, live)

/** Never cancelled: lives as long as the app, on a background dispatcher. */
private fun serverKycRepository(server: KycServer, currentUser: CurrentUser): ServerKycRepository =
    ServerKycRepository(server, currentUser).also { repository ->
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch { repository.run() }
    }
