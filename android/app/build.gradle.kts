import java.net.URI

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

val debugApiBaseUrl = providers.gradleProperty("tonight.debugApiBaseUrl")
val releaseApiBaseUrl = providers.gradleProperty("tonight.releaseApiBaseUrl")

android {
    namespace = "com.example.tonight"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.tonight.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }

    signingConfigs {
        create("release") {
            storeFile = providers.environmentVariable("TONIGHT_STORE_FILE")
                .orNull?.let { file(it) }

            storePassword = providers.environmentVariable("TONIGHT_STORE_PASSWORD").orNull
            keyAlias = providers.environmentVariable("TONIGHT_KEY_ALIAS").orNull
            keyPassword = providers.environmentVariable("TONIGHT_KEY_PASSWORD").orNull
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true

            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt")
            )

            buildConfigField(
                "String",
                "API_BASE_URL",
                "\"${URI(releaseApiBaseUrl.get()).toASCIIString()}\"",
            )

            signingConfig = signingConfigs.getByName("release")
        }

        debug {
            buildConfigField(
                "String",
                "API_BASE_URL",
                "\"${URI(debugApiBaseUrl.get()).toASCIIString()}\"",
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.datastore.tink)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.hilt.android)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.kotlinx.serialization)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.google.tink)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
