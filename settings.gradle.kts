pluginManagement {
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
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "ParanormalWriter"

include(":app")
include(":core:domain")
include(":core:selection")
include(":core:composition")
include(":data:strokebank")
include(":data:presets")
include(":data:persistence")
include(":feature:signals")
include(":feature:capture")
include(":feature:session")
include(":feature:review")
include(":feature:hardening")
include(":tools:strokebank-gen")
