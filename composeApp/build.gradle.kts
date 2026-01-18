import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.gradle.internal.os.OperatingSystem

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.jetbrainsCompose)
    alias(libs.plugins.kotlinSerialization)
}

kotlin {
    androidTarget {
        compilations.all {
            kotlinOptions {
                jvmTarget = "1.8"
            }
        }
    }
    
    jvm("desktop")
    
    sourceSets {
        val commonMain by getting {
            dependencies {
                implementation(compose.runtime)
                implementation(compose.foundation)
                implementation(compose.material)
                implementation(compose.materialIconsExtended)
                implementation(compose.ui)
                implementation(compose.components.resources)
                implementation(compose.components.uiToolingPreview)
                
                // Ktor
                implementation(libs.ktor.client.core)
                implementation(libs.ktor.client.cio)
                implementation(libs.ktor.client.content.negotiation)
                implementation(libs.ktor.serialization.kotlinx.json)
                
                // Coroutines
                implementation(libs.kotlinx.coroutines.core)

                // Serialization
                implementation(libs.kotlinx.serialization.json)
                
                // Lottie (Compottie - KMP compatible)
                implementation("io.github.alexzhirkevich:compottie:1.1.2")
            }
        }
        val androidMain by getting {
            dependencies {
                implementation(libs.androidx.activity.compose)
                implementation(libs.androidx.appcompat)
                implementation(libs.androidx.core.ktx)
            }
        }
        val desktopMain by getting {
            dependencies {
                implementation(compose.desktop.currentOs)
                implementation(libs.kotlinx.coroutines.swing)
            }
        }
    }
}

android {
    namespace = "com.infinityai.app"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    sourceSets["main"].manifest.srcFile("src/androidMain/AndroidManifest.xml")
    sourceSets["main"].res.srcDirs("src/androidMain/res")
    sourceSets["main"].resources.srcDirs("src/commonMain/resources")

    defaultConfig {
        applicationId = "com.infinityai.app"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "1.0"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }

}

compose.desktop {
    application {
        mainClass = "MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi)

            packageName = "InfinityAi"
            packageVersion = "1.0.0"
            description = "Offline AI Code Assistant"
            copyright = "Copyright (c) 2026 InfinityAi"
            vendor = "InfinityAi"

            macOS {
                // iconFile.set(project.file("src/desktopMain/resources/icon.icns"))
                bundleID = "com.infinityai.desktop"
                dockName = "InfinityAi"
            }

            windows {
                // iconFile.set(project.file("src/desktopMain/resources/icon.ico"))
                menuGroup = "InfinityAi"
                perUserInstall = true
            }
        }
        
        buildTypes.release.proguard {
             configurationFiles.from(project.file("proguard-rules.pro"))
             obfuscate.set(false) // Usually safer for desktop apps unless strictly needed
        }
    }
}

// --- Native Distribution Tasks ---

val os: OperatingSystem = OperatingSystem.current()

fun ensureWindows(taskName: String) {
    if (!os.isWindows) {
        throw GradleException("Task '$taskName' requires Windows, but current OS is ${os.name}.")
    }
}

fun ensureMac(taskName: String) {
    if (!os.isMacOsX) {
        throw GradleException("Task '$taskName' requires macOS, but current OS is ${os.name}.")
    }
}

tasks.register("buildMacInstaller") {
    group = "distribution"
    description = "Builds macOS .dmg installer (Mac only)"
    doFirst { ensureMac("buildMacInstaller") }
    dependsOn("packageReleaseDmg")
}

tasks.register("buildWindowsInstaller") {
    group = "distribution"
    description = "Builds Windows .msi installer (Windows only)"
    doFirst { ensureWindows("buildWindowsInstaller") }
    dependsOn("packageReleaseMsi")
}

// Portable Builds

tasks.register<Zip>("buildMacPortable") {
    group = "distribution"
    description = "Builds portable macOS .app embedded in .zip (Mac only)"
    doFirst { ensureMac("buildMacPortable") }
    
    dependsOn("createReleaseDistributable")
    
    // On macOS, createReleaseDistributable outputs to 'app' directory containing 'InfinityAi.app'
    val appDir = layout.buildDirectory.dir("compose/binaries/main-release/app")
    
    from(appDir)
    archiveFileName.set("InfinityAi-Mac-Portable.zip")
    destinationDirectory.set(layout.buildDirectory.dir("distributions"))
}

tasks.register<Zip>("buildWindowsPortable") {
    group = "distribution"
    description = "Builds portable Windows .zip containing .exe and runtime (Windows only)"
    doFirst { ensureWindows("buildWindowsPortable") }
    
    dependsOn("createReleaseDistributable")
    
    // On Windows, createReleaseDistributable outputs to 'app/InfinityAi' directory
    val appDir = layout.buildDirectory.dir("compose/binaries/main-release/app/InfinityAi")
    
    from(appDir)
    archiveFileName.set("InfinityAi-Windows-Portable.zip")
    destinationDirectory.set(layout.buildDirectory.dir("distributions"))
}
