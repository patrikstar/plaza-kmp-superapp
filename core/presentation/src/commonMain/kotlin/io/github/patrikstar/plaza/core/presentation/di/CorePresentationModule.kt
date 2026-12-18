package io.github.patrikstar.plaza.core.presentation.di

import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.core.presentation.format.deviceMoneyFormatter
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create

/** `create(::function)`, not a `single { }` lambda: the Compiler Plugin can't validate a lambda. */
public val corePresentationModule: Module = module {
    single<MoneyFormatter> { create(::deviceMoneyFormatter) }
}
