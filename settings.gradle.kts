pluginManagement {
    repositories {
        google()
        // Maven Central'ın Google aynası: Maven Central "429 Too Many Requests" döndürdüğünde derleme takılmasın.
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        // Maven Central'ın Google aynası: Maven Central "429 Too Many Requests" döndürdüğünde derleme takılmasın.
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
    }
}
rootProject.name = "apk-rontgen"
include(":core-analysis", ":rules", ":cleaner", ":app")
