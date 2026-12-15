// Built with BFB.AI — Built For Benefits, by AI
pluginManagement {
    repositories {
        google()
        // Google-hosted mirror reduces Maven Central throttling on shared CI runners.
        maven { url = uri("https://maven-central.storage-download.googleapis.com/maven2/") }
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        // Keep the same mirror available for app and test runtime dependencies.
        maven { url = uri("https://maven-central.storage-download.googleapis.com/maven2/") }
        mavenCentral()
    }
}
rootProject.name = "HubSync"
include(":androidApp")
include(":shared")
