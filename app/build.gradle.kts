plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}


// Release builds may be pointed at an independent backend without committing a
// host: ./gradlew :app:assembleRelease -PkirkifyServerUrl=https://...
// The value is validated again by ServerConfig at runtime (HTTPS required).
val releaseServerUrl: String = providers.gradleProperty("kirkifyServerUrl")
    .orNull
    ?.trim()
    .orEmpty()
val releaseServerUrlLiteral: String = "\"" +
    releaseServerUrl.replace("\\", "\\\\").replace("\"", "\\\"") +
    "\""

android {
    namespace = "com.ghostalex07.kirkify"

    // Compose 2026.12 and AndroidX 1.19 require API 37.1+; compile against the
    // latest stable minor platform while targeting the stable API 37 contract.
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.ghostalex07.kirkify"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            // Debug points at the host machine from the Android emulator only.
            // Nothing is uploaded in Phase 1; this is a typed seam for Phase 2.
            buildConfigField("String", "SERVER_ENVIRONMENT", "\"development\"")
            buildConfigField("String", "SERVER_BASE_URL", "\"http://10.0.2.2:3000/\"")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // No production URL is invented. An independent backend must be
            // configured before release networking is enabled.
            buildConfigField("String", "SERVER_ENVIRONMENT", "\"production\"")
            buildConfigField("String", "SERVER_BASE_URL", releaseServerUrlLiteral)
        }
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            // OkHttp's Android platform probes android.util.Log; stubs must
            // return defaults instead of throwing in plain JVM tests.
            isReturnDefaultValues = true
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    lint {
        abortOnError = true
        checkReleaseBuilds = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    // Build runs on the installed JDK 21; bytecode targets Java 17 for the
    // broadest Android toolchain compatibility.
    jvmToolchain(21)
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.exifinterface)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core.ktx)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.androidx.compose.ui.tooling)
    testImplementation(libs.okhttp.mockwebserver)

    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
