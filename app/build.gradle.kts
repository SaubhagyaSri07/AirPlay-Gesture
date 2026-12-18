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
        versionCode = 11
        versionName = "0.6.0"
        // MediaPipe is large. Phones this app is meant for are arm64.
        ndk { abiFilters += "arm64-v8a" }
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
