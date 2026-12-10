import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Pure Kotlin library: token parsing, validation and code generation. No Gradle API here,
// so the logic is tested with plain unit tests. The Gradle task lives in :convention.
plugins {
    // Same Kotlin version as `kotlin-dsl` in :convention — two different Kotlin Gradle plugin
    // versions in one included build would clash on the classpath.
    `embedded-kotlin`
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
    }
}

dependencies {
    testImplementation(kotlin("test"))
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
}
