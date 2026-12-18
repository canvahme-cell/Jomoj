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

rootProject.name = "Jomoj"

include(":app")
// Virtualization engine (based on BlackBox 2.1.0, Apache-2.0)
include(":engine:bcore")
include(":engine:black-fake")
include(":engine:black-hook")
include(":engine:android-mirror")
include(":engine:reflection")
include(":engine:reflection-compiler")
