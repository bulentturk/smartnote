pluginManagement {
    repositories {
        google()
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

rootProject.name = "SMARTNOTE"
include(":app")
include(":core:model")
include(":core:database")
include(":core:ui")
include(":document")
include(":ink")
include(":recognition")
include(":search")
include(":pdf")
include(":backup")
