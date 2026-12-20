plugins {
    id("com.android.application")
}

android {
    namespace = "com.example.variantxsample.multi.admin"
    compileSdk = 37
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "com.example.variantxsample.multi.admin"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
    }

    flavorDimensions += listOf("environment", "deployment")
    productFlavors {
        create("staging") { dimension = "environment" }
        create("production") { dimension = "environment" }
        create("selfHosted") { dimension = "deployment" }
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
