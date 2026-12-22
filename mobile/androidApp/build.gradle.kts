plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

val releaseKeystore = System.getenv("ATOK_KEYSTORE_FILE")?.let(::file)?.takeIf { it.exists() }

android {
    namespace = "dev.atok.mobile.android"
    // Compose 1.13 libraries require API 37.1 (a minor SDK release).
    compileSdk { version = release(libs.versions.android.compileSdk.get().toInt()) { minorApiLevel = 1 } }

    defaultConfig {
        applicationId = "dev.atok.field"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionName = "0.1.$versionCode"
    }

    signingConfigs {
        // CI passes the keystore through secrets (see docs/mobile-distribution.md). Without it the
        // release build is signed with the debug key so it still installs from a link.
        if (releaseKeystore != null) {
            create("release") {
                storeFile = releaseKeystore
                storePassword = System.getenv("ATOK_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("ATOK_KEY_ALIAS") ?: "atok"
                keyPassword = System.getenv("ATOK_KEY_PASSWORD") ?: System.getenv("ATOK_KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures { compose = true }
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.compose.runtime)
    implementation(libs.compose.ui)
    implementation(libs.multiplatform.settings)
    implementation(libs.kotlinx.coroutines.android)
}
