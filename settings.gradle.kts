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
        maven("https://jitpack.io") {
            content {
                includeGroup("com.github.marain87")
            }
        }
    }
}

rootProject.name = "hearth-android"

include(":app-mobile")
include(":app-tv")
include(":core-api")
include(":core-model")
include(":core-player")
include(":core-ui")
include(":feature-library")
include(":feature-video")
include(":feature-music")
include(":feature-reader")
include(":feature-settings")
