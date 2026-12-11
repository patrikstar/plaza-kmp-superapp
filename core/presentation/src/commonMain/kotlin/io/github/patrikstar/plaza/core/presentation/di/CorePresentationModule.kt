package io.github.patrikstar.plaza.core.presentation.di

import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.core.presentation.format.deviceMoneyFormatter
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create

/**
 * Shared presentation services. `create(::function)` is the Compiler Plugin way to register something built by a
 * function rather than a constructor — the plugin sees the definition and includes it in compile-time validation
 * (a classic `single { deviceMoneyFormatter() }` lambda would be invisible to it).
 */
public val corePresentationModule: Module = module {
    single<MoneyFormatter> { create(::deviceMoneyFormatter) }
}
