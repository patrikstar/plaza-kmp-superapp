import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Pure Kotlin library behind `./gradlew newScreen`: screen spec parsing and template rendering. No Gradle API,
// so it is tested with plain unit tests (same split as :design-tokens). The Gradle task lives in :convention.
plugins {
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
