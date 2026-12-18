plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "app.airplay"
    compileSdk = 37
    defaultConfig {
        applicationId = "app.airplay.gesture"
        minSdk = 28
        targetSdk = 35
        versionCode = 13
        versionName = "0.6.2"
        // MediaPipe is large. Phones this app is meant for are arm64.
        ndk { abiFilters += "arm64-v8a" }
    }
    buildTypes {
        release {
            // Signed afterwards by scripts/release.sh, so that no password is kept in the project.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    // MediaPipe opens the hand model directly from the APK.
    androidResources { noCompress += "task" }
    // Compress code in the APK. Smaller to copy to a phone by hand.
    packaging { dex { useLegacyPackaging = true } }
    buildFeatures { buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(project(":core-ui"))
    implementation(project(":data"))
    implementation(project(":media-controller"))
    implementation(project(":music-engine"))
    implementation(project(":gesture-engine"))
    implementation(project(":camera-engine"))
    implementation(libs.core.ktx)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.service)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.compose)
}
