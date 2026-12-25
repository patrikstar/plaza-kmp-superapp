package io.github.patrikstar.plaza.feature.profile.data.di

import io.github.patrikstar.plaza.core.network.ServerClient
import io.github.patrikstar.plaza.feature.auth.api.UserSession
import io.github.patrikstar.plaza.feature.profile.data.ServerProfileRepository
import io.github.patrikstar.plaza.feature.profile.domain.ProfileRepository
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create

/** Needs the [ServerClient] and the [UserSession], which Auth's data module gives. */
public val profileDataModule: Module = module {
    single<ProfileRepository> { create(::profileRepository) }
}

private fun profileRepository(client: ServerClient, session: UserSession): ProfileRepository =
    ServerProfileRepository(client, session)
