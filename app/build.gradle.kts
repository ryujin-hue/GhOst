import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "dev.ghost.app"
    compileSdk = 36
    ndkVersion = "28.2.13676358"

    defaultConfig {
        applicationId = "dev.ghost.app"
        minSdk = 29
        targetSdk = 36
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // BEGIN GENERATED VERSION
        versionCode = 1
        versionName = "1.0.0"
        // END GENERATED VERSION

        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }

        resourceConfigurations += listOf("en", "ms")
    }

    signingConfigs {
        create("release") {
            val keystorePath = providers.gradleProperty("GHOST_KEYSTORE_PATH").orNull
            if (!keystorePath.isNullOrBlank()) {
                storeFile = file(keystorePath)
                storePassword = providers.gradleProperty("GHOST_KEYSTORE_PASSWORD").orNull
                keyAlias = providers.gradleProperty("GHOST_KEY_ALIAS").orNull
                keyPassword = providers.gradleProperty("GHOST_KEY_PASSWORD").orNull
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            val hasKeystore = providers.gradleProperty("GHOST_KEYSTORE_PATH").isPresent
            if (hasKeystore) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        jniLibs {
            // Pustaka native tidak dimampatkan -> sejajar semasa zip (syarat 16 KB page size)
            useLegacyPackaging = false
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    lint {
        abortOnError = false
        warningsAsErrors = false
    }
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
    }
}

dependencies {
    implementation(project(":core"))
    implementation(project(":core:database"))
    implementation(project(":core:datastore"))
    implementation(project(":core:network"))
    implementation(project(":core:security"))
    implementation(project(":discord"))
    implementation(project(":engine"))
    implementation(project(":liveview"))
    implementation(project(":feature-dashboard"))
    implementation(project(":feature-instances"))
    implementation(project(":feature-settings"))
    implementation(project(":feature-notifications"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.fragment.ktx)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)

    implementation(libs.hilt.android)
    implementation(libs.hilt.androidx.navigation.compose)
    implementation(libs.hilt.androidx.work)
    ksp(libs.hilt.compiler)
    ksp(libs.dagger.compiler)
    ksp(libs.hilt.androidx.compiler)

    implementation(libs.kotlinx.coroutines.android)

    debugImplementation(libs.compose.ui.tooling)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}

tasks.matching { it.name == "assembleRelease" }.configureEach {
    dependsOn("checkReleaseSigning")
}

/**
 * Guard: release APK WAJIB ditandatangani dengan keystore tetap (supaya boleh update
 * di atas APK lama). Dijalankan dalam CI sebelum assembleRelease.
 */
tasks.register("checkReleaseSigning") {
    doLast {
        val path = providers.gradleProperty("GHOST_KEYSTORE_PATH").orNull
        val alias = providers.gradleProperty("GHOST_KEY_ALIAS").orNull
        if (path.isNullOrBlank() || alias.isNullOrBlank()) {
            error(
                "Konfigurasi signing release tidak lengkap. " +
                    "Sediakan GHOST_KEYSTORE_PATH, GHOST_KEYSTORE_PASSWORD, GHOST_KEY_ALIAS dan GHOST_KEY_PASSWORD."
            )
        }
        if (!file(path).exists()) {
            error("Fail keystore tidak dijumpai: " + path)
        }
        logger.lifecycle("Release signing OK: keystore=" + path + " alias=" + alias)
    }
}
