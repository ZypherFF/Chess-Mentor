plugins {
    id("com.android.application")
    kotlin("android")
}

android {
    namespace = "dev.chessmentor.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "dev.chessmentor.app"
        minSdk = 29
        targetSdk = 35
        versionCode = 3
        versionName = "0.3.0"
        // O Stockfish oficial para Android é ARM 64 bits.
        ndk { abiFilters += listOf("arm64-v8a") }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Uso pessoal: assina com a chave de debug para instalar direto.
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    packaging {
        // Mantém libstockfish.so extraído em nativeLibraryDir (precisamos executá-lo como processo).
        jniLibs { useLegacyPackaging = true }
    }
}

dependencies {
    implementation(project(":core"))
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-ktx:1.10.1")
}
