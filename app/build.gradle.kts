import java.io.File

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.nikhil.games"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.nikhil.games"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "1.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)

    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp)
    implementation(libs.gson)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}

val rootDirFile = project.rootDir
val buildDirFile = layout.buildDirectory
val defaultVersionCode = android.defaultConfig.versionCode ?: 1
val defaultVersionName = android.defaultConfig.versionName ?: "1.0"

tasks.register("publishUpdate") {
    group = "publishing"
    description = "Builds release APK, generates update/version.json with current version code and release notes, and pushes output to update/"
    dependsOn("assembleRelease")

    val updateDir = File(rootDirFile, "update")
    val buildDir = buildDirFile.get().asFile
    val rootDir = rootDirFile
    val code = defaultVersionCode
    val name = defaultVersionName

    doLast {
        if (!updateDir.exists()) {
            updateDir.mkdirs()
        }

        val releaseApkDir = File(buildDir, "outputs/apk/release")
        val apkFile = File(releaseApkDir, "app-release.apk").takeIf { it.exists() }
            ?: File(releaseApkDir, "app-release-unsigned.apk").takeIf { it.exists() }
            ?: releaseApkDir.listFiles()?.firstOrNull { it.extension == "apk" }

        val targetApk = File(updateDir, "app-release.apk")
        if (apkFile != null && apkFile.exists()) {
            apkFile.copyTo(targetApk, overwrite = true)
            println("Copied release APK to ${targetApk.absolutePath}")
        } else {
            println("Warning: Release APK not found in ${releaseApkDir.absolutePath}")
        }

        val notes = "Release v$name: Performance improvements, UI updates, and auto-update facility."

        val jsonContent = """
            {
              "versionCode": $code,
              "versionName": "$name",
              "releaseNotes": "$notes",
              "downloadUrl": "https://raw.githubusercontent.com/brcbelhar/Games/main/update/app-release.apk",
              "forceUpdate": false
            }
        """.trimIndent()

        val versionJson = File(updateDir, "version.json")
        versionJson.writeText(jsonContent)
        println("Generated update/version.json successfully:")
        println(jsonContent)

        try {
            ProcessBuilder("git", "add", ".").directory(rootDir).start().waitFor()
            val commitExit = ProcessBuilder("git", "commit", "-m", "Publish update v$name (Code $code)").directory(rootDir).start().waitFor()
            if (commitExit == 0) {
                val pushExit = ProcessBuilder("git", "push", "origin", "main").directory(rootDir).start().waitFor()
                if (pushExit == 0) {
                    println("Pushed update v$name (Code $code) to GitHub repository brcbelhar/Games.")
                } else {
                    println("Warning: Git push returned exit code $pushExit")
                }
            } else {
                println("Git commit skipped or nothing new to commit (code $commitExit).")
            }
        } catch (e: Exception) {
            println("Git commit/push exception: ${e.message}")
        }
    }
}
