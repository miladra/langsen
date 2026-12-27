import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.gradle.api.tasks.Exec
import java.io.File
import java.util.Properties

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.android.library)
    alias(libs.plugins.sqldelight)
}

kotlin {
    androidTarget {
        compilations.all { kotlinOptions { jvmTarget = "11" } }
    }
    listOf(iosX64(), iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "shared"
            isStatic = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.serialization.kotlinx.json)
            implementation(libs.ktor.client.logging)
            implementation(libs.sqldelight.runtime)
            implementation(libs.sqldelight.coroutines)
            implementation(libs.kotlinx.datetime)
            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.jb.navigation.compose)
        }
        androidMain.dependencies {
            implementation(libs.ktor.client.okhttp)
            implementation(libs.sqldelight.android.driver)
            implementation(libs.androidx.security.crypto)
            implementation(libs.camerax.camera2)
            implementation(libs.camerax.lifecycle)
            implementation(libs.camerax.view)
            implementation(libs.mlkit.text.recognition)
            implementation(libs.androidx.exifinterface)
            implementation(compose.materialIconsExtended)
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
            implementation(libs.sqldelight.native.driver)
        }
    }
}

val tinyAsrJniLibs = layout.buildDirectory.dir("generated/tinyasr-jni-libs")
val tinyAsrNativeProject = layout.projectDirectory.dir("src/androidMain/tinyasr-native")
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.isFile) file.inputStream().use { load(it) }
}
val androidSdkPath = localProperties.getProperty("sdk.dir")
    ?: System.getenv("ANDROID_SDK_ROOT")
    ?: System.getenv("ANDROID_HOME")
val androidNdkPath = System.getenv("ANDROID_NDK_HOME")
    ?: androidSdkPath?.let { sdkPath ->
        file("$sdkPath/ndk").listFiles()
            ?.filter { it.isDirectory }
            ?.maxByOrNull { it.name }
            ?.absolutePath
    }
val cargoBinDirectory = file("${System.getProperty("user.home")}/.cargo/bin")
val cargoExecutable = cargoBinDirectory.resolve(if (System.getProperty("os.name").startsWith("Windows")) "cargo.exe" else "cargo")
    .takeIf { it.isFile }
    ?.absolutePath
    ?: "cargo"
val buildTinyAsrAndroid by tasks.registering(Exec::class) {
    inputs.file(tinyAsrNativeProject.file("Cargo.toml"))
    inputs.file(tinyAsrNativeProject.file("Cargo.lock"))
    inputs.dir(tinyAsrNativeProject.dir("src"))
    inputs.dir(tinyAsrNativeProject.dir(".cargo"))
    outputs.dir(tinyAsrJniLibs)
    workingDir(tinyAsrNativeProject)
    environment(
        "PATH",
        listOf(cargoBinDirectory.absolutePath, System.getenv("PATH").orEmpty())
            .filter { it.isNotBlank() }
            .joinToString(File.pathSeparator)
    )
    androidNdkPath?.let { environment("ANDROID_NDK_HOME", it) }
    commandLine(
        cargoExecutable, "ndk",
        "-t", "arm64-v8a",
        "-t", "armeabi-v7a",
        "-t", "x86_64",
        "-P", "29",
        "-o", tinyAsrJniLibs.get().asFile.absolutePath,
        "build", "--release", "--locked"
    )
}

android {
    namespace = "com.langsen.shared"
    compileSdk = 35
    defaultConfig { minSdk = 29 }
    sourceSets.getByName("main").jniLibs.srcDir(tinyAsrJniLibs)
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

tasks.matching { it.name.endsWith("JniLibFolders") }.configureEach {
    dependsOn(buildTinyAsrAndroid)
}

sqldelight {
    databases {
        create("LangsenDb") {
            packageName.set("com.langsen.db")
            version = 6
        }
    }
}
