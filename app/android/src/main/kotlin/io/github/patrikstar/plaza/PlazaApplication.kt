package io.github.patrikstar.plaza

import android.app.Application
import io.github.patrikstar.plaza.app.graph.plazaModule
import io.github.patrikstar.plaza.di.androidAppModule
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin

/**
 * Android assembler (ADR-004, ADR-007): starts Koin with its own module and the shared `plazaModule` (app:graph).
 * `startKoin` is a Koin entry point — the Compiler Plugin validates the complete graph (it follows `includes`) here,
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
                plazaModule,
            )
        }
    }
}
