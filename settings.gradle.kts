pluginManagement {
    // Convention plugins (plaza.*) come from the included build.
    includeBuild("build-logic")
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    // Modules may not declare their own repositories: one place, one policy.
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
    }
}

rootProject.name = "plaza"

// Type-safe accessors: implementation(projects.core.designsystem) instead of project(":core:designsystem").
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

include(":app:android")
include(":app:catalog")
include(":app:database")
include(":app:demo")
include(":app:graph")
include(":app:shell")
include(":core:common")
include(":core:database")
include(":core:datastore")
include(":core:designsystem")
include(":core:navigation")
include(":core:network")
include(":core:paging")
include(":core:presentation")
include(":core:testing")
include(":feature:accounts:api")
include(":feature:accounts:contract")
include(":feature:accounts:data")
include(":feature:accounts:database")
include(":feature:accounts:domain")
include(":feature:accounts:presentation")
include(":feature:accounts:ui")
include(":feature:applock:data")
include(":feature:applock:domain")
include(":feature:applock:presentation")
include(":feature:applock:ui")
include(":feature:auth:api")
include(":feature:auth:contract")
include(":feature:auth:data")
include(":feature:auth:domain")
include(":feature:auth:presentation")
include(":feature:auth:ui")
include(":feature:banking:presentation")
include(":feature:banking:ui")
include(":feature:budget:data")
include(":feature:budget:database")
include(":feature:budget:domain")
include(":feature:budget:presentation")
include(":feature:budget:ui")
include(":feature:chat:contract")
include(":feature:chat:data")
include(":feature:chat:database")
include(":feature:chat:domain")
include(":feature:chat:presentation")
include(":feature:chat:ui")
include(":feature:kyc:api")
include(":feature:kyc:contract")
include(":feature:kyc:data")
include(":feature:kyc:domain")
include(":feature:kyc:presentation")
include(":feature:kyc:ui")
include(":feature:rates:api")
include(":feature:rates:data")
include(":feature:rates:domain")
include(":feature:rates:presentation")
include(":feature:rates:ui")
include(":feature:settings:api")
include(":feature:settings:data")
include(":feature:settings:domain")
include(":feature:settings:presentation")
include(":feature:settings:ui")
include(":feature:split:api")
include(":feature:split:data")
include(":feature:split:database")
include(":feature:split:domain")
include(":feature:split:presentation")
include(":feature:split:ui")
include(":feature:transfers:api")
include(":feature:transfers:contract")
include(":feature:transfers:data")
include(":feature:transfers:database")
include(":feature:transfers:domain")
include(":feature:transfers:presentation")
include(":feature:transfers:ui")
include(":server:accounts")
include(":server:app")
include(":server:auth")
include(":server:chat")
include(":server:common")
include(":server:kyc")
include(":server:transfers")
include(":shared:contract")
include(":shared:kernel")
include(":tests:architecture")
include(":umbrella:shared")
include(":umbrella:sharedCompose")
