plugins {
    id("com.android.application")
}

android {
    namespace = "com.example.variantxsample.multi.wear"
    compileSdk = 37
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "com.example.variantxsample.multi.wear"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        getByName("debug")
        getByName("release")
    }
}

dependencies {
    implementation(project(":core"))
}
