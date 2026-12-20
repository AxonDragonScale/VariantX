plugins {
    id("com.android.application")
}

android {
    namespace = "com.example.variantxsample.multi.app"
    compileSdk = 37
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "com.example.variantxsample.multi.app"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
    }

    flavorDimensions += listOf("environment", "tier")
    productFlavors {
        create("staging") { dimension = "environment" }
        create("production") { dimension = "environment" }
        create("free") { dimension = "tier" }
        create("premium") { dimension = "tier" }
    }

    buildTypes {
        getByName("debug")
        getByName("release")
    }
}

dependencies {
    implementation(project(":core"))
}
