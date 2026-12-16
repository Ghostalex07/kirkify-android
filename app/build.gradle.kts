import groovy.json.JsonSlurper
import java.security.MessageDigest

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

// Phase 5.1 private ONNX model injection. The owner supplies the absolute local
// path through a Gradle property (-PkirkifyGhostModelPath=... or ~/.gradle/gradle.properties)
// or the KIRKIFY_GHOST_MODEL_PATH environment variable. The path is never
// written to source control; the optional generated asset lives under build/.
val ghostModelPathProperty: String? = providers.gradleProperty("kirkifyGhostModelPath")
    .orElse(providers.environmentVariable("KIRKIFY_GHOST_MODEL_PATH"))
    .orNull
    ?.trim()
val ghostModelFile: File? = ghostModelPathProperty
    ?.takeIf { it.isNotEmpty() }
    ?.let { path ->
        val file = rootProject.file(path)
        if (!file.isFile) {
            throw GradleException(
                "kirkifyGhostModelPath/KIRKIFY_GHOST_MODEL_PATH points to a missing file: $path",
            )
        }
        file
    }
val ghostModelSizeBytes: Long = ghostModelFile?.length() ?: 0L
val ghostModelSha256: String = if (ghostModelFile != null) {
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(1 shl 20)
    ghostModelFile.inputStream().use { input ->
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            digest.update(buffer, 0, read)
        }
    }
    digest.digest().joinToString("") { "%02x".format(it) }
} else {
    ""
}
val privateModelAssetsDir = layout.buildDirectory.dir("generated/privateModelAssets").get().asFile
val copyPrivateGhostModel = if (ghostModelFile != null) {
    val sourceFile: File = ghostModelFile
    val outputDir: File = privateModelAssetsDir
    tasks.register<Copy>("copyPrivateGhostModel") {
        from(sourceFile) {
            into("private-models")
            rename { "ghost_1_256.onnx" }
        }
        into(outputDir)
    }
} else {
    tasks.register<Delete>("copyPrivateGhostModel") {
        delete(File(privateModelAssetsDir, "private-models"))
    }
}

// Phase 5.3 private offline bundle (models + effect manifest/embeddings + notices).
// The directory is outside version control and supplied only for local private builds.
val privateBundlePathProperty: String? = providers.gradleProperty("kirkifyPrivateBundleDir")
    .orElse(providers.environmentVariable("KIRKIFY_PRIVATE_BUNDLE_DIR"))
    .orNull
    ?.trim()
val privateBundleDir: File? = privateBundlePathProperty
    ?.takeIf { it.isNotEmpty() }
    ?.let { path ->
        val dir = rootProject.file(path)
        if (!dir.isDirectory) {
            throw GradleException("kirkifyPrivateBundleDir/KIRKIFY_PRIVATE_BUNDLE_DIR is not a directory: $path")
        }
        dir
    }
val computeSha256: (File) -> String = { file ->
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(1 shl 20)
    file.inputStream().use { input ->
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            if (read > 0) digest.update(buffer, 0, read)
        }
    }
    digest.digest().joinToString("") { "%02x".format(it) }
}
val privateBundleMetadata: Pair<String, String> = if (privateBundleDir != null) {
    val manifestFile = File(privateBundleDir, "bundle-manifest.json")
    if (!manifestFile.isFile) {
        throw GradleException("Private bundle is missing bundle-manifest.json")
    }
    val root = try {
        JsonSlurper().parse(manifestFile) as? Map<*, *>
    } catch (error: Exception) {
        throw GradleException("Private bundle manifest is not valid JSON: ${error.message}")
    } ?: throw GradleException("Private bundle manifest root must be an object")
    val schema = (root["schemaVersion"] as? Number)?.toInt()
    if (schema != 1) throw GradleException("Private bundle manifest schemaVersion must be 1")
    val version = (root["bundleVersion"] as? String)?.trim().orEmpty()
    if (!version.matches(Regex("[A-Za-z0-9._-]{1,128}"))) {
        throw GradleException("Private bundle manifest bundleVersion is invalid")
    }
    val files = root["files"] as? List<*>
        ?: throw GradleException("Private bundle manifest files array is missing")
    if (files.isEmpty()) throw GradleException("Private bundle manifest files array is empty")
    val declaredPaths = linkedSetOf<String>()
    val declaredKeys = linkedSetOf<String>()
    var sawGhost = false
    var sawDetector = false
    var sawEffectManifest = false
    var sawEffectEmbeddings = false
    val knownKinds = setOf(
        "ghost_model", "detector_model", "effect_manifest", "effect_embeddings", "test_image", "notice",
    )
    for (rawEntry in files) {
        val entry = rawEntry as? Map<*, *>
            ?: throw GradleException("Private bundle file entry is not an object")
        val kind = (entry["kind"] as? String)?.trim().orEmpty()
        if (kind !in knownKinds) throw GradleException("Unsupported private bundle kind: $kind")
        if (kind == "ghost_model") sawGhost = true
        if (kind == "detector_model") sawDetector = true
        if (kind == "effect_manifest") sawEffectManifest = true
        if (kind == "effect_embeddings") sawEffectEmbeddings = true
        val path = (entry["path"] as? String)?.trim().orEmpty()
        if (path.isEmpty() || path.startsWith("/") || path.contains('\\') ||
            path.split('/').any { it.isEmpty() || it == "." || it == ".." || it.contains(':') }
        ) {
            throw GradleException("Unsafe private bundle path: $path")
        }
        if (!declaredPaths.add(path)) throw GradleException("Duplicate private bundle path: $path")
        val key = (entry["key"] as? String)?.trim().orEmpty().ifEmpty { path }
        if (!declaredKeys.add(key)) throw GradleException("Duplicate private bundle key: $key")
        val file = File(privateBundleDir, path)
        if (!file.isFile) throw GradleException("Private bundle file missing: $path")
        val expectedSize = (entry["sizeBytes"] as? Number)?.toLong()
            ?: throw GradleException("Private bundle entry missing sizeBytes: $path")
        if (file.length() != expectedSize) {
            throw GradleException("Private bundle size mismatch for $path: ${file.length()} != $expectedSize")
        }
        val expectedSha = (entry["sha256"] as? String)?.trim()?.lowercase().orEmpty()
        if (!expectedSha.matches(Regex("[0-9a-f]{64}"))) {
            throw GradleException("Private bundle entry has invalid sha256: $path")
        }
        val actualSha = computeSha256(file)
        if (actualSha != expectedSha) {
            throw GradleException("Private bundle SHA-256 mismatch for $path")
        }
    }
    if (!sawGhost || !sawDetector) {
        throw GradleException("Private bundle must include ghost_model and detector_model")
    }
    if (sawEffectManifest != sawEffectEmbeddings) {
        throw GradleException("Private bundle effect_manifest and effect_embeddings must be paired")
    }
    val actualPaths = linkedSetOf<String>()
    privateBundleDir.walkTopDown().forEach { file ->
        if (file.isFile && file != manifestFile) {
            actualPaths += file.relativeTo(privateBundleDir).invariantSeparatorsPath
        }
    }
    val undeclared = actualPaths - declaredPaths
    if (undeclared.isNotEmpty()) {
        throw GradleException("Private bundle contains undeclared files: $undeclared")
    }
    version to computeSha256(manifestFile)
} else {
    "" to ""
}
val privateBundleVersion: String = privateBundleMetadata.first
val privateBundleManifestSha256: String = privateBundleMetadata.second
val privateBundleAssetsDir = layout.buildDirectory.dir("generated/privateBundleAssets").get().asFile
val stagePrivateBundleTask = if (privateBundleDir != null) {
    tasks.register<Sync>("stagePrivateBundle") {
        from(privateBundleDir)
        into(File(privateBundleAssetsDir, "private-bundle"))
    }
} else {
    tasks.register<Delete>("stagePrivateBundle") {
        delete(privateBundleAssetsDir)
    }
}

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

        // Empty when no local private model is configured; CI remains weight-free.
        buildConfigField("boolean", "GHOST_MODEL_BUNDLED", (ghostModelFile != null).toString())
        buildConfigField("String", "GHOST_MODEL_SHA256", "\"$ghostModelSha256\"")
        buildConfigField("long", "GHOST_MODEL_SIZE", "${ghostModelSizeBytes}L")
        buildConfigField("boolean", "PRIVATE_BUNDLE_BUNDLED", (privateBundleDir != null).toString())
        buildConfigField("String", "PRIVATE_BUNDLE_VERSION", "\"$privateBundleVersion\"")
        buildConfigField("String", "PRIVATE_BUNDLE_MANIFEST_SHA256", "\"$privateBundleManifestSha256\"")
    }

    sourceSets {
        getByName("main").assets.srcDir(privateModelAssetsDir)
        getByName("main").assets.srcDir(privateBundleAssetsDir)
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
            ndk {
                abiFilters.clear()
                abiFilters += listOf("arm64-v8a", "x86_64")
            }
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            ndk {
                abiFilters.clear()
                abiFilters += listOf("arm64-v8a")
            }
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

val privateModelCopyTask = copyPrivateGhostModel
tasks.configureEach {
    if (name.contains("Assets") && (name.startsWith("merge") || name.startsWith("package"))) {
        dependsOn(privateModelCopyTask, stagePrivateBundleTask)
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
    implementation(libs.onnxruntime.android)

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
