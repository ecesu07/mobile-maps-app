// Projenin hangi depolardan (repository) kütüphane indireceğini ve hangi modüllerden oluştuğunu tanımlar.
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

rootProject.name = "SehirRehberi"
include(":app")
