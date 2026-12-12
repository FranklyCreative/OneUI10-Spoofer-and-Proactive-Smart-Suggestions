pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

val ghUser = providers.gradleProperty("ghUsername").orNull
    ?: System.getenv("GH_USERNAME")
    ?: System.getenv("GITHUB_ACTOR")
    ?: ""
val ghToken = providers.gradleProperty("ghAccessToken").orNull
    ?: System.getenv("GH_ACCESS_TOKEN")
    ?: System.getenv("GITHUB_TOKEN")
    ?: ""

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven {
            url = uri("https://maven.pkg.github.com/tribalfs/sesl-androidx")
            credentials {
                username = ghUser
                password = ghToken
            }
            content {
                includeGroupByRegex("sesl\\..*")
            }
        }
        maven {
            url = uri("https://maven.pkg.github.com/tribalfs/sesl-material-components-android")
            credentials {
                username = ghUser
                password = ghToken
            }
            content {
                includeGroupByRegex("sesl\\..*")
            }
        }
    }
}

rootProject.name = "FeaturesUnlocker"
include(":app")
