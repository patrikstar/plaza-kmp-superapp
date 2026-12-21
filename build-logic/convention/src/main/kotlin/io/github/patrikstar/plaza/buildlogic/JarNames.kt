package io.github.patrikstar.plaza.buildlogic

import org.gradle.api.Project
import org.gradle.jvm.tasks.Jar
import org.gradle.kotlin.dsl.withType

/**
 * Names a module's JVM jar after its whole path: `:feature:auth:contract` -> `feature-auth-contract`. The server's
 * distribution puts all jars into one folder, where every feature's `contract.jar` would be the same file.
 */
internal fun Project.uniqueJarNames() {
    val uniqueName = path.removePrefix(":").replace(':', '-')
    tasks.withType<Jar>().configureEach {
        if (name == "jar" || name == "jvmJar") archiveBaseName.set(uniqueName)
    }
}
