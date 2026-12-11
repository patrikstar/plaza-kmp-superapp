package io.github.patrikstar.plaza

import android.app.Application
import io.github.patrikstar.plaza.core.presentation.di.corePresentationModule
import io.github.patrikstar.plaza.di.androidAppModule
import io.github.patrikstar.plaza.feature.split.data.di.splitDataModule
import io.github.patrikstar.plaza.feature.split.presentation.di.splitPresentationModule
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin

/**
 * Android assembler (ADR-004, ADR-007): the only place that lists every Koin module.
 * `startKoin` is a Koin entry point — the Compiler Plugin validates the complete graph of these modules here,
 * so a missing binding fails `:app:android:compileKotlin`, not the app at runtime.
 */
class PlazaApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidLogger()
            androidContext(this@PlazaApplication)
            modules(
                androidAppModule,
                corePresentationModule,
                splitDataModule,
                splitPresentationModule,
            )
        }
    }
}
