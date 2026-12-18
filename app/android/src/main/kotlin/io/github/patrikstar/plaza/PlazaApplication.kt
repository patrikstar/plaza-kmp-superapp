package io.github.patrikstar.plaza

import android.app.Application
import io.github.patrikstar.plaza.app.graph.plazaModule
import io.github.patrikstar.plaza.di.androidAppModule
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin

/** The Koin Compiler Plugin validates the whole graph at this `startKoin`: a missing binding fails the build. */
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
