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
        maven("https://jitpack.io") {
            content { includeGroup("com.github.topjohnwu.libsu") }
        }
    }
}

rootProject.name = "Clash Vergepocket for Android"
include(":app")

// Embedded Shizuku privileged backend (pinned, vendored source; see THIRD_PARTY_NOTICES.md).
includeBuild("third_party/shizuku-embed")
