plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val numeroCompilacao = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()

android {
    namespace = "com.filipepimentel.sportcast.gerador"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.filipepimentel.sportcast.gerador"
        minSdk = 26
        targetSdk = 36
        versionCode = numeroCompilacao
        versionName = "1.$numeroCompilacao"
    }

    signingConfigs {
        getByName("debug") {
            storeFile = rootProject.file("native/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    sourceSets {
        getByName("main") { java.srcDir("../comum/src") }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.16.0")
}
