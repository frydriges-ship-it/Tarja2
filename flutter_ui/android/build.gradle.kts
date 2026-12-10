plugins {
    id("com.android.application")
    id("dev.flutter.flutter-gradle-plugin")
}
android {
    namespace = "com.tarjamp.music"
    compileSdk = flutter.compileSdkVersion
    ndkVersion = flutter.ndkVersion
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    defaultConfig {
        applicationId = "com.tarjamp.muse.next"
        minSdk = 26
        targetSdk = 35
        versionCode = flutter.versionCode
        versionName = flutter.versionName
    }
    signingConfigs {
        create("stable") {
            storeFile = file(System.getenv("PLAYER_KEYSTORE") ?: "/nonexistent")
            storeType = System.getenv("PLAYER_STORE_TYPE") ?: "JKS"
            storePassword = System.getenv("PLAYER_STORE_PASSWORD")
            keyAlias = System.getenv("PLAYER_KEY_ALIAS")
            keyPassword = System.getenv("PLAYER_KEY_PASSWORD")
        }
    }
    buildTypes { release { signingConfig = signingConfigs.getByName("stable") } }
}
kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
    }
}
flutter { source = "../.." }
dependencies {
    implementation("androidx.activity:activity:1.10.0")
    implementation("androidx.recyclerview:recyclerview:1.4.0")
}
