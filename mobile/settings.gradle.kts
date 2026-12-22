rootProject.name = "atok-mobile"

pluginManagement {
    repositories {
        google()
        mavenCentral()
        // Google's Maven Central mirror as a fallback when Central throttles CI runners.
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
    }
}

include(":shared", ":androidApp")
