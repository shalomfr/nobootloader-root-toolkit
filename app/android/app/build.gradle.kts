plugins {
    id("com.android.application")
}

android {
    namespace = "org.nobootloader.roottoolkit"
    compileSdk = 35

    defaultConfig {
        applicationId = "org.nobootloader.roottoolkit"
        minSdk = 24
        targetSdk = 35
        versionCode = 2
        versionName = "0.2.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
