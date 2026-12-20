plugins {
    id("com.android.application")
}

android {
    namespace = "com.example.variantxsample.single"
    compileSdk = 37
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "com.example.variantxsample.single"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
    }

    flavorDimensions += "environment"
    productFlavors {
        create("staging") { dimension = "environment" }
        create("production") { dimension = "environment" }
    }

    buildTypes {
        getByName("debug")
        getByName("release")
        create("qa") {
            isDebuggable = false
            matchingFallbacks += listOf("release")
        }
    }
}

dependencies {
    implementation(project(":core"))
}
