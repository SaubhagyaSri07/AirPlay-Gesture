plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "app.airplay"
    compileSdk = 37
    defaultConfig {
        applicationId = "app.airplay.gesture"
        minSdk = 26
        targetSdk = 35
        versionCode = 5
        versionName = "0.3.1-m3"
    }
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
    implementation(libs.core.ktx)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.service)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.compose)
}
