plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "app.airplay.data"
    compileSdk = 37
    defaultConfig {
        minSdk = 26
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    api(project(":gesture-engine"))
    api(project(":media-controller"))
    implementation(libs.datastore.preferences)
    testImplementation(libs.junit)
}
