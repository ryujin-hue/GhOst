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

rootProject.name = "GhOst"

include(":app")
include(":core")
include(":core:database")
include(":core:datastore")
include(":core:network")
include(":core:security")
include(":discord")
include(":engine")
include(":liveview")
include(":feature-dashboard")
include(":feature-instances")
include(":feature-settings")
include(":feature-notifications")
