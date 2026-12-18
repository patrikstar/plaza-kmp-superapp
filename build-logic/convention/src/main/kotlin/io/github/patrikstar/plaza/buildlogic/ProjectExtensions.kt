package io.github.patrikstar.plaza.buildlogic

import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.getByType

/** The `libs` version catalog, available inside convention plugins (no generated accessors there). */
internal val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

/** Reads an integer version such as `android-compileSdk` from the catalog. */
internal fun VersionCatalog.intVersion(alias: String): Int =
    findVersion(alias).orElseThrow { IllegalStateException("Version '$alias' not found in libs.versions.toml") }
        .requiredVersion
        .toInt()

/** Reads a plugin id (e.g. `compose-compiler`) from the catalog. */
internal fun VersionCatalog.pluginId(alias: String): String =
    findPlugin(alias).orElseThrow { IllegalStateException("Plugin '$alias' not found in libs.versions.toml") }
        .get()
        .pluginId

/**
 * With warnings as errors, the Koin Compiler Plugin's notice "compile-safety validation skipped — no Koin entry
 * point" (every module with definitions but no `startKoin`) would fail the build. It goes to info level; real
 * findings (`KOIN-D001` missing dependency …) stay errors.
 */
internal fun Project.quietKoinNotices() {
    pluginManager.withPlugin(libs.pluginId("koin-compiler")) {
        extensions.configure<org.koin.compiler.plugin.KoinGradleExtension> {
            logSeverity.set("info")
        }
    }
}
