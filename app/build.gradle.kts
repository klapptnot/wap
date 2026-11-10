plugins {
    id("com.android.application")
}

android {
    namespace = "ari.wap"
    compileSdk = 37

    defaultConfig {
        applicationId = "ari.wap"
        minSdk = 29
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    compileOnly("io.github.libxposed:api:101.0.1")
    implementation("io.github.libxposed:service:102.0.0")
}
