import java.util.Properties
import javax.inject.Inject
import org.gradle.process.ExecOperations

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
        versionCode = 4
        versionName = "1.0.4"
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

abstract class ClangFormatTask : DefaultTask() {
    @get:InputFiles
    abstract val sources: ConfigurableFileCollection

    @get:Inject
    abstract val execOps: ExecOperations

    @TaskAction
    fun format() {
        val files = sources.files.map { it.absolutePath }
        // clang-format can need a second pass to settle aligned operands
        var before = sources.files.map { it.readText() }
        repeat(3) {
            execOps.exec {
                commandLine(listOf("clang-format", "--style=file", "-i") + files)
            }
            val after = sources.files.map { it.readText() }
            if (after == before) return
            before = after
        }
    }
}

tasks.register<ClangFormatTask>("clangFormat") {
    group = "formatting"
    description = "format java code style"
    sources.from(fileTree("src") { include("**/*.java") })
}

dependencies {
    compileOnly("io.github.libxposed:api:101.0.1")
    implementation("io.github.libxposed:service:102.0.0")
}
