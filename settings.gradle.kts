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

rootProject.name = "Moss"

include(":app")
include(":core:model")
include(":core:network")
include(":core:data")
include(":core:playback")
include(":core:ui")
include(":feature:auth")
include(":feature:library")
include(":feature:player")
include(":feature:settings")
include(":benchmark")
