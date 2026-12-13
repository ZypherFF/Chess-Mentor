pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "chess-mentor"

include(":core")

// The Android module is included only when an SDK is configured (sdk.dir in
// local.properties or ANDROID_HOME), so the core builds and tests on any machine
// with a JDK.
val hasAndroidSdk = file("local.properties").let { it.exists() && it.readText().contains("sdk.dir") } ||
    System.getenv("ANDROID_HOME") != null || System.getenv("ANDROID_SDK_ROOT") != null
if (hasAndroidSdk) include(":app")
