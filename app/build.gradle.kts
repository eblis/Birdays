/*
 * Copyright 2017 Evgeny Timofeev
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

import com.google.firebase.crashlytics.buildtools.gradle.CrashlyticsExtension
import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.google.services)
    alias(libs.plugins.firebase.perf)
    alias(libs.plugins.firebase.crashlytics)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

// Signing keys and ad unit ids; not in git (see keystore.properties in .gitignore)
val keystoreProperties = Properties().apply {
    rootProject.file("keystore.properties").inputStream().use { load(it) }
}

fun secret(name: String): String = keystoreProperties.getProperty(name, "")

android {
    namespace = "com.eblis.whenwasit"
    compileSdk {
        // 37.1: needed by Compose 1.13+
        version = release(37) { minorApiLevel = 1 }
    }

    signingConfigs {
        create("signing") {
            keyAlias = secret("KeyAlias")
            keyPassword = secret("KeyPassword")
            storeFile = file(secret("KeyLocation"))
            storePassword = secret("KeyPassword")
        }
    }

    defaultConfig {
        applicationId = "com.eblis.whenwasit"
        minSdk = 24
        targetSdk = 37
        versionCode = 56
        versionName = "3.0.$versionCode"
        vectorDrawables.useSupportLibrary = true
        resValue("string", "version_name", versionName!!)
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    androidResources {
        localeFilters += listOf(
            "en", "be", "de", "el", "es", "fil", "fr", "hu", "in", "it", "ja",
            "kab", "kk", "nb", "nl", "pt", "ro", "ru", "tr", "uk", "zh",
        )
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
            // Google's public sample app and test ad units: always serve test ads, never count as real traffic
            manifestPlaceholders["admobAppId"] = "ca-app-pub-3940256099942544~3347511713"
            resValue("string", "banner_ad_id", "ca-app-pub-3940256099942544/9214589741")
            resValue("string", "rewards_ad_id", "ca-app-pub-3940256099942544/5224354917")
            resValue("string", "interstitial_ad_id", "ca-app-pub-3940256099942544/1033173712")
            signingConfig = signingConfigs.getByName("signing")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            manifestPlaceholders["admobAppId"] = "ca-app-pub-6034779980737202~6440072426"
            resValue("string", "banner_ad_id", secret("BannerAdIdRelease"))
            resValue("string", "rewards_ad_id", secret("RewardsAdIdRelease"))
            resValue("string", "interstitial_ad_id", secret("InterstitialAdIdRelease"))
            signingConfig = signingConfigs.getByName("signing")
            (this as ExtensionAware).extensions.configure<CrashlyticsExtension> {
                mappingFileUploadEnabled = false
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        // java.time and other newer JDK APIs on minSdk 24
        isCoreLibraryDesugaringEnabled = true
    }

    buildFeatures {
        compose = true
        buildConfig = true // BuildConfig.DEBUG enables debug-only tools
        resValues = true
    }

    lint {
        abortOnError = false
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }
}

room {
    // Exported schemas are checked in, so database migrations can be reviewed and tested
    schemaDirectory("$projectDir/schemas")
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

tasks.withType<Test>().configureEach {
    // Robolectric loads its native SQLite runtime
    jvmArgs("--enable-native-access=ALL-UNNAMED")
}

dependencies {
    coreLibraryDesugaring(libs.desugar.jdk.libs)

    // Kotlin, coroutines, data
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime)

    // Compose
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.core)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.glance.appwidget)
    implementation(libs.glance.material3)
    implementation(libs.navigation3.runtime)
    implementation(libs.navigation3.ui)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.kotlinx.serialization.core)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)

    // AndroidX
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity)

    // Firebase and ads
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.crashlytics)
    implementation(libs.firebase.perf)
    implementation(libs.play.services.ads)
    implementation(libs.ump)

    // Other
    implementation(libs.play.review)

    // Tests
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.androidx.work.testing)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
}
