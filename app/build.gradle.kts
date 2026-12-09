import java.util.Properties
import javax.inject.Inject
import org.gradle.api.logging.configuration.ConsoleOutput
import org.gradle.process.ExecOperations

plugins {
  id("com.android.application")
  id("org.jetbrains.kotlin.plugin.compose")
}

val signingProps =
  Properties().apply {
    rootProject
      .file("keystore.properties")
      .takeIf { it.exists() }
      ?.inputStream()
      ?.use { load(it) }
  }

fun signing(key: String): String? =
  System.getenv(key) ?: signingProps.getProperty(key)

android {
  namespace = "ari.wap"
  compileSdk = 37
  compileSdkMinor = 1

  defaultConfig {
    applicationId = "ari.wap"
    minSdk = 29
    targetSdk = 37
    versionCode = 10
    versionName = "1.1.0"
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

  buildFeatures {
    compose = true
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }

  packaging {
    resources {
      excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
  }
}

kotlin {
  compilerOptions {
    jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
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

val ktlintColor =
  when (gradle.startParameter.consoleOutput) {
    ConsoleOutput.Rich, ConsoleOutput.Verbose -> listOf("--color")
    else -> emptyList()
  }

tasks.register<Exec>("ktlintCheck") {
  group = "verification"
  description = "check kotlin code style"
  commandLine(
    listOf("ktlint") + ktlintColor +
      listOf("**/src/**/*.kt", "**.kts", "!**/build/**"),
  )
}

tasks.register<Exec>("ktlintFormat") {
  group = "formatting"
  description = "fix kotlin code style"
  commandLine(
    listOf("ktlint", "-F") + ktlintColor +
      listOf("**/src/**/*.kt", "**.kts", "!**/build/**"),
  )
}

tasks.register("format") {
  group = "formatting"
  description = "format java and kotlin code style"
  dependsOn("clangFormat", "ktlintFormat")
}

tasks.register("formatCheck") {
  group = "verification"
  description = "check java and kotlin code style"
  dependsOn("ktlintCheck")
}

dependencies {
  compileOnly("io.github.libxposed:api:101.0.1")
  implementation("io.github.libxposed:service:102.0.0")

  implementation(platform("androidx.compose:compose-bom:2026.11.01"))
  implementation("androidx.compose.ui:ui")
  implementation("androidx.compose.ui:ui-tooling-preview")
  implementation("androidx.compose.foundation:foundation")
  implementation("androidx.compose.material3:material3")
  implementation("androidx.activity:activity-compose:1.13.0")
  implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
  debugImplementation("androidx.compose.ui:ui-tooling")
}
