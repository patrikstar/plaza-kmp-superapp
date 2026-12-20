// Helpers for the presentation modules' commonTest: the Main dispatcher and fakes every ViewModel test needs. A test
// dependency only, never a production one.
plugins {
    alias(libs.plugins.plaza.kmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`: FakeMoneyFormatter implements MoneyFormatter.
            api(projects.core.presentation)
            api(libs.kotlinx.coroutines.test)
            // @BeforeTest / @AfterTest in MainDispatcherTest.
            implementation(kotlin("test"))
        }
        // A main source set gets no inferred test framework: name the one Android host tests run on (JUnit 4).
        androidMain.dependencies {
            implementation(kotlin("test-junit"))
        }
    }
}
