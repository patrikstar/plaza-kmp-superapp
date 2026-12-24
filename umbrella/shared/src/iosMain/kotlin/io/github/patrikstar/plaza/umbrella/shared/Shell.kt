package io.github.patrikstar.plaza.umbrella.shared

import io.github.patrikstar.plaza.core.navigation.AppStart
import io.github.patrikstar.plaza.core.navigation.AppTab
import io.github.patrikstar.plaza.core.navigation.MiniApp
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.feature.applock.domain.AppLock
import io.github.patrikstar.plaza.feature.settings.api.AppSettingsSource
import io.github.patrikstar.plaza.feature.settings.api.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import org.koin.core.component.KoinComponent
import org.koin.core.component.get

/**
 * What the SwiftUI shell needs besides ViewModels: the same objects as `PlazaApp` gets from Koin on the Compose clients.
 */
object Shell : KoinComponent {
    /** A single instance: the router and every ViewModel see the same back stack. */
    fun navigator(): Navigator = get()

    fun appStart(): AppStart = get()

    /** In the order of the bar (ADR-045). */
    fun tabs(): List<AppTab> = getKoin().getAll<AppTab>().sortedBy { it.order }

    /**
     * The numbers on the icons by the tab's id. Never fails: an exception that reaches Swift through a flow would crash
     * the app, and the tab itself shows what is wrong.
     */
    fun tabCounts(): Flow<Map<String, Int>> = combine(
        tabs().map { tab ->
            tab.count
                .catch { emit(0) }
                .onStart { emit(0) }
                .map { count -> tab.id to count }
        },
    ) { it.toMap() }

    /** The stored theme, then every change (ADR-025). Never fails, like [tabCounts]. */
    fun themes(): Flow<ThemeMode> = get<AppSettingsSource>().settings
        .map { it.theme }
        .distinctUntilChanged()
        .catch { emit(ThemeMode.System) }

    fun miniApps(): List<MiniApp> = getKoin().getAll<MiniApp>().sortedBy { it.order }
}

/** Tells the app lock whether someone is using the app (ADR-042): without it a session ends after some minutes. */
object UserActivity : KoinComponent {
    private val appLock: AppLock by lazy { get() }

    fun onUserAction() {
        appLock.onUserAction()
    }

    fun onForeground() {
        appLock.onForeground()
    }

    fun onBackground() {
        appLock.onBackground()
    }
}
