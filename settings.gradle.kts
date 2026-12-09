pluginManagement {
    includeBuild("build-logic")
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        mavenCentral()
    }
}

rootProject.name = "peronella"

include(
    "libs:platform-contracts",
    "services:api-gateway",
    "services:sample-service",
    "services:matching-service",
)
