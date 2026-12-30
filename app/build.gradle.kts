// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 André Semek (erdlabs)
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.roborazzi)
}

// Upload key: Gradle property (in the gradle.properties of the Gradle user home:
// $GRADLE_USER_HOME if set, else ~/.gradle) wins over the environment. Names: penpop.upload.{storeFile,storePassword,keyAlias,keyPassword}
// / PENPOP_UPLOAD_{STORE_FILE,STORE_PASSWORD,KEY_ALIAS,KEY_PASSWORD}.
val uploadKeyFields = listOf("storeFile", "storePassword", "keyAlias", "keyPassword")
fun uploadKeyValue(field: String): String? =
    providers.gradleProperty("penpop.upload.$field")
        .orElse(providers.environmentVariable("PENPOP_UPLOAD_" + field.replace(Regex("([A-Z])"), "_$1").uppercase()))
        .orNull?.takeIf { it.isNotBlank() }
val uploadKey: Map<String, String>? =
    uploadKeyFields.associateWith { uploadKeyValue(it) }
        .takeIf { m -> m.values.all { it != null } }
        ?.mapValues { it.value!! }
val debugSignedRelease = providers.gradleProperty("penpop.debugSignedRelease").orNull == "true"

android {
    namespace = "com.erdlabs.penpop"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.erdlabs.penpop"
        minSdk = 29
        targetSdk = 36
        versionCode = 1000
        versionName = "0.10.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            // Debug builds name their commit (label rule); release shows the version alone.
            // This is the one place the commit is added: it reaches BuildConfig.VERSION_NAME.
            val commit = providers.exec {
                commandLine("git", "rev-parse", "--short", "HEAD")
                isIgnoreExitValue = true
            }.standardOutput.asText.map { it.trim() }.orElse("")
            versionNameSuffix = commit.map { if (it.isEmpty()) "" else "-$it" }.get()
        }
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Release builds are signed with the owner's upload key, read from
            // Gradle properties or environment variables (see uploadKey below);
            // nothing about the key lives in the repository. A release build
            // without it fails (see the check after android {}).
            // Opt-in for latency measurement only: -Ppenpop.debugSignedRelease=true
            // signs with the debug key so a non-debuggable build can be installed
            // on a tablet (a debug APK's JIT/assertion overhead overstates latency).
            // Such an APK is never distributable.
            signingConfig = when {
                debugSignedRelease -> signingConfigs.getByName("debug")
                uploadKey != null -> signingConfigs.create("upload") {
                    storeFile = file(uploadKey.getValue("storeFile"))
                    storePassword = uploadKey.getValue("storePassword")
                    keyAlias = uploadKey.getValue("keyAlias")
                    keyPassword = uploadKey.getValue("keyPassword")
                }
                else -> null
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
        }
    }

    buildFeatures {
        compose = true
        // Settings > About shows the version. Reading it from BuildConfig keeps
        // it single-sourced with versionName above, so it cannot drift.
        buildConfig = true
    }

    sourceSets {
        getByName("main").java.srcDirs("src/main/kotlin")
        getByName("test").java.srcDirs("src/test/kotlin")
        getByName("androidTest").java.srcDirs("src/androidTest/kotlin")
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }
}

// Fail a release build that would be signed with nothing (or the debug key by
// accident) instead of producing an unsigned or wrongly signed artifact.
gradle.taskGraph.whenReady {
    val signsRelease = allTasks.any { it.project == project && it.name in setOf("packageRelease", "signReleaseBundle", "bundleRelease") }
    if (signsRelease && uploadKey == null && !debugSignedRelease) {
        throw GradleException(
            "Release build needs the upload key. Set penpop.upload.storeFile, storePassword, keyAlias " +
                "and keyPassword in the Gradle user home's gradle.properties (or PENPOP_UPLOAD_STORE_FILE, " +
                "PENPOP_UPLOAD_STORE_PASSWORD, PENPOP_UPLOAD_KEY_ALIAS, PENPOP_UPLOAD_KEY_PASSWORD), " +
                "or pass -Ppenpop.debugSignedRelease=true for a debug-signed APK used only for " +
                "on-device latency measurement. See RELEASE.md."
        )
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    debugImplementation(libs.androidx.ui.tooling)

    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.input.motionprediction)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.truth)
    testImplementation(libs.kotlinx.coroutines.test)
    // Screenshot regression (#86): test classpath only, nothing reaches the APK.
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.ui.test.junit4)

    androidTestImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.truth)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.test.manifest)
}
