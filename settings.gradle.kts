pluginManagement {
    includeBuild("build-logic")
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

rootProject.name = "C0rePlayer"

include(":app-mobile")
include(":app-desktop")
include(":core:model")
include(":core:common")
include(":core:foundation")
include(":core:cast")
include(":core:data")
include(":core:data-jvm")
include(":core:database")
include(":core:database-jvm")
include(":core:datastore")
include(":core:datastore-jvm")
include(":core:designsystem")
include(":core:designsystem-jvm")
include(":core:network")
include(":core:parsers")
include(":core:player")
include(":feature:home")
include(":feature:livetv")
include(":feature:vod")
include(":feature:search")
include(":feature:player-ui")
include(":feature:settings")

// Macrobenchmark/Baseline-Profil nur auf Anforderung (-Pc0re.perf=true, siehe perf.yml); normale CI und
// lokale Builds konfigurieren das Modul nicht.
if (providers.gradleProperty("c0re.perf").isPresent) {
    include(":baselineprofile")
}
