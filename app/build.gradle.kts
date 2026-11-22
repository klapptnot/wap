import java.util.Properties

plugins {
    id("com.android.application")
}


val signingProps =
    Properties().apply {
        rootProject
            .file("keystore.properties")
            .takeIf { it.exists() }
            ?.inputStream()
            ?.use { load(it) }
    }

fun signing(key: String): String? = System.getenv(key) ?: signingProps.getProperty(key)

android {
    namespace = "ari.wap"
    compileSdk = 37

    defaultConfig {
        applicationId = "ari.wap"
        minSdk = 29
        targetSdk = 35
        versionCode = 3
        versionName = "1.0.3"
    }

    signingConfigs {
        create("release") {
            storeFile = rootProject.file(signing("KEYSTORE_FILE") ?: "keystore/release.jks")
            storePassword = signing("KEYSTORE_PASSWORD")
            keyAlias = signing("KEY_ALIAS")
            keyPassword = signing("KEY_PASSWORD")
        }
    }

    buildTypes {
        debug { signingConfig = signingConfigs.getByName("release") }
        release { signingConfig = signingConfigs.getByName("release") }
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
