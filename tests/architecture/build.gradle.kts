// Architecture tests (Konsist): the layer and module rules of ADR-003/004/007 as plain JVM tests that read the
// project's sources. Run with `./gradlew :tests:architecture:test` (part of `check` and CI).
plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.plaza.ktlint)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
}

dependencies {
    testImplementation(kotlin("test"))
    testImplementation(libs.konsist)
}

tasks.test {
    useJUnitPlatform()
    // Konsist reads the project's source files, not compiled classes, so Gradle can't see what the tests depend on:
    // always run them (a few seconds).
    outputs.upToDateWhen { false }
    // ResourceRulesTest reads the resource files directly.
    systemProperty("plaza.rootDir", rootDir.absolutePath)
}
