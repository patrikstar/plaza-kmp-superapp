// Typed, file-backed storage for small app data (ADR-025): DataStore<T> with a Protocol Buffers serializer. Used only
// by `data` modules. Android + iOS through Okio; the directory comes from the assembler.
plugins {
    alias(libs.plugins.plaza.kmp.library)
    // Only the tests' @Serializable class needs it; data modules apply it for their own stored classes.
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`: data modules get a DataStore<T> and write @Serializable classes with @ProtoNumber.
            api(libs.androidx.datastore.coreOkio)
            api(libs.kotlinx.serialization.protobuf)
            implementation(libs.okio)
        }
        commonTest.dependencies {
            implementation(libs.okio.fakefilesystem)
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
