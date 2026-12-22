pluginManagement {
    repositories {
        google()
        // Google mirror of Maven Central — avoids repo.maven.apache.org
        // HTTP 429 (Too Many Requests) rate limits seen on CI runners.
        maven { url = uri("https://maven-central.storage-download.googleapis.com/maven2") }
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        maven { url = uri("https://maven-central.storage-download.googleapis.com/maven2") }
        mavenCentral()
    }
}
rootProject.name = "HiddenRecorder"
include(":app")
