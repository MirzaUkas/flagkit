pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
    }
}

rootProject.name = "flagkit-be"

include(
    "modules:evaluation-engine",
    "modules:domain",
    "modules:persistence-jpa",
    "modules:application",
    "modules:security",
    "modules:admin-api",
    "modules:flags-api",
    "modules:worker",
    "apps:monolith",
    "apps:worker",
)
