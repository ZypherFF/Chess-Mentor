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

// O módulo Android só entra quando há um Android SDK configurado
// (local.properties com sdk.dir ou ANDROID_HOME). Assim o núcleo pode
// ser compilado e testado em qualquer máquina com JDK.
val hasAndroidSdk = file("local.properties").let { it.exists() && it.readText().contains("sdk.dir") } ||
    System.getenv("ANDROID_HOME") != null || System.getenv("ANDROID_SDK_ROOT") != null
if (hasAndroidSdk) include(":app")
