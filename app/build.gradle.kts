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
        versionCode = 10
        versionName = "10.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("release") {
            val storeFilePath = project.findProperty("RELEASE_STORE_FILE")?.toString() ?: "D:/Keys/Documents.jks"
            val storeFileObj = File(storeFilePath)
            val storePass = project.findProperty("RELEASE_STORE_PASSWORD")?.toString() ?: ""
            val alias = project.findProperty("RELEASE_KEY_ALIAS")?.toString() ?: ""
            val keyPass = project.findProperty("RELEASE_KEY_PASSWORD")?.toString() ?: ""

            if (storeFileObj.exists() && storePass.isNotEmpty() && alias.isNotEmpty()) {
                storeFile = storeFileObj
                storePassword = storePass
                keyAlias = alias
                keyPassword = keyPass.ifEmpty { storePass }
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            val releaseSigning = signingConfigs.getByName("release")
            signingConfig = if (releaseSigning.storeFile != null && releaseSigning.storeFile!!.exists() && !releaseSigning.storePassword.isNullOrEmpty()) {
                releaseSigning
            } else {
                signingConfigs.getByName("debug")
            }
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
val defaultConfigCode = android.defaultConfig.versionCode ?: 1
val defaultConfigName = android.defaultConfig.versionName ?: "1.0"

tasks.register("publishUpdate") {
    group = "publishing"
    description = "Builds release APK, updates version metadata, creates release git tags, generates update/version.json, and pushes to GitHub."
    dependsOn("assembleRelease")
    notCompatibleWithConfigurationCache("Task executes git CLI commands and updates release files")

    val updateDir = File(rootDirFile, "update")
    val buildDir = buildDirFile.get().asFile
    val rootDir = rootDirFile

    val inputCode = if (project.hasProperty("versionCode")) {
        project.property("versionCode").toString().toIntOrNull() ?: defaultConfigCode
    } else {
        defaultConfigCode
    }

    val inputName = if (project.hasProperty("versionName")) {
        project.property("versionName").toString()
    } else {
        defaultConfigName
    }

    val inputForceUpdate = if (project.hasProperty("forceUpdate")) {
        project.property("forceUpdate").toString().toBoolean()
    } else {
        false
    }

    val inputNotes = if (project.hasProperty("releaseNotes")) {
        project.property("releaseNotes").toString()
    } else {
        "Release v$inputName: Performance improvements, UI updates, and auto-update facility."
    }

    val useGitHubRelease = project.hasProperty("useGitHubRelease") && project.property("useGitHubRelease").toString().toBoolean()

    doLast {
        val code = inputCode
        val name = inputName
        val forceUpdate = inputForceUpdate
        val notes = inputNotes

        val releaseUrl = if (useGitHubRelease) {
            "https://github.com/brcbelhar/Games/releases/download/v$name/app-release.apk"
        } else {
            "https://raw.githubusercontent.com/brcbelhar/Games/main/update/app-release.apk"
        }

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

        val jsonContent = """
            {
              "versionCode": $code,
              "versionName": "$name",
              "releaseNotes": "$notes",
              "downloadUrl": "$releaseUrl",
              "forceUpdate": $forceUpdate
            }
        """.trimIndent()

        val versionJson = File(updateDir, "version.json")
        versionJson.writeText(jsonContent)
        println("Generated update/version.json successfully:")
        println(jsonContent)

        try {
            val tag = "v$name"
            ProcessBuilder("git", "add", ".").directory(rootDir).start().waitFor()
            val commitExit = ProcessBuilder("git", "commit", "-m", "Publish update v$name (Code $code)").directory(rootDir).start().waitFor()
            if (commitExit == 0) {
                println("Committed release changes for v$name.")
            } else {
                println("Git commit skipped or nothing new to commit (code $commitExit).")
            }

            // Create Git Tag if it doesn't already exist
            val tagCheckExit = ProcessBuilder("git", "rev-parse", tag).directory(rootDir).start().waitFor()
            if (tagCheckExit != 0) {
                val tagExit = ProcessBuilder("git", "tag", "-a", tag, "-m", "Release $tag").directory(rootDir).start().waitFor()
                if (tagExit == 0) {
                    println("Created git tag: $tag")
                }
            } else {
                println("Git tag $tag already exists.")
            }

            val pushExit = ProcessBuilder("git", "push", "origin", "main", "--tags").directory(rootDir).start().waitFor()
            if (pushExit == 0) {
                println("Pushed update v$name (Code $code) and tags to GitHub repository brcbelhar/Games.")
            } else {
                println("Warning: Git push returned exit code $pushExit")
            }
        } catch (e: Exception) {
            println("Git commit/push exception: ${e.message}")
        }
    }
}
