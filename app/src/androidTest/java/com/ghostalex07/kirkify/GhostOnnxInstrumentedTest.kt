package com.ghostalex07.kirkify

import android.content.Context
import android.os.Build
import android.os.Debug
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ghostalex07.kirkify.core.inference.GhostInferenceInput
import com.ghostalex07.kirkify.core.inference.GhostModelPreparation
import com.ghostalex07.kirkify.core.inference.GhostModelSpec
import com.ghostalex07.kirkify.core.inference.GhostModelStore
import com.ghostalex07.kirkify.core.inference.GhostOnnxEngine
import com.ghostalex07.kirkify.core.inference.GhostPocError
import com.ghostalex07.kirkify.core.inference.GhostPocResult
import com.ghostalex07.kirkify.core.inference.OnnxRuntimeHost
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GhostOnnxInstrumentedTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext

    private fun log(message: String) {
        android.util.Log.i("GhostOnnxPoC", message)
    }

    @Test
    fun runtimeInitializesAndReportsCpuProvider() {
        val pssBefore = Debug.getPss()
        val started = System.nanoTime()
        val result = OnnxRuntimeHost().initialize()
        val initMillis = (System.nanoTime() - started) / 1_000_000L
        val pssAfter = Debug.getPss()
        log(
            "device=${Build.MANUFACTURER} ${Build.MODEL} android=${Build.VERSION.RELEASE} " +
                "abi=${Build.SUPPORTED_ABIS.joinToString(",")}",
        )
        assertTrue("ORT initialization failed: $result", result is GhostPocResult.Success)
        val descriptor = (result as GhostPocResult.Success).value
        log(
            "ortVersion=${descriptor.version} providers=${descriptor.availableProviders} " +
                "emulatorRuntimeInitMs=$initMillis pssBeforeKb=$pssBefore pssAfterKb=$pssAfter",
        )
        assertTrue(descriptor.version.isNotBlank())
        assertTrue(descriptor.availableProviders.contains("CPUExecutionProvider"))
    }

    @Test
    fun missingPrivateModelReturnsBlockedErrorNotSuccess() = runBlocking {
        val testBytes = "phase51-missing-model-test".toByteArray()
        val spec = GhostModelSpec(
            fileName = "phase51-missing-${System.nanoTime()}.onnx",
            assetPath = GhostModelSpec.DEFAULT_ASSET_PATH,
            expectedSizeBytes = testBytes.size.toLong(),
            expectedSha256 = com.ghostalex07.kirkify.core.inference.Sha256.hex(testBytes),
        )
        val store = GhostModelStore(File(context.filesDir, "phase51-test-missing"))
        assertTrue(store.verifyExisting(spec) is GhostPocResult.Failure)
        val result = GhostOnnxEngine.load(store, spec)
        assertTrue(result is GhostPocResult.Failure)
        assertEqualsError(GhostPocError.ModelMissing, (result as GhostPocResult.Failure).error)
        assertFalse(store.modelFile(spec).exists())
        log("missingModelResult=BLOCKED:${result.error}")
    }

    @Test
    fun runtimeWithoutModelIsOfflineAndHasNoOnnxTelemetryPermissions() {
        val info = context.packageManager.getPackageInfo(
            context.packageName,
            android.content.pm.PackageManager.GET_PERMISSIONS,
        )
        val permissions = info.requestedPermissions?.toList().orEmpty()
        assertFalse(permissions.contains(android.Manifest.permission.ACCESS_NETWORK_STATE))
        assertFalse(permissions.contains(android.Manifest.permission.INTERNET))
        assertTrue(
            context.packageManager.resolveContentProvider(
                "${context.packageName}.onnxruntime_telemetry_initializer",
                0,
            ) == null,
        )
    }

    /**
     * Runs only in a local build that injected the owner-provided private model
     * via kirkifyGhostModelPath/KIRKIFY_GHOST_MODEL_PATH. Skipped in CI.
     */
    @Test
    fun bundledGhostModelLoadsMetadataAndRunsSyntheticCpuInferenceWhenPresent() = runBlocking {
        assumeTrue("No private GHOST model bundled in this build", BuildConfig.GHOST_MODEL_BUNDLED)
        val specResult = GhostModelSpec.fromBuildConfig(
            bundled = BuildConfig.GHOST_MODEL_BUNDLED,
            sha256 = BuildConfig.GHOST_MODEL_SHA256,
            sizeBytes = BuildConfig.GHOST_MODEL_SIZE,
        )
        assertTrue(specResult is GhostPocResult.Success)
        val spec = (specResult as GhostPocResult.Success).value
        val store = GhostModelPreparation.storeFor(context)
        val prepared = GhostModelPreparation.prepareBundledModel(context, spec, store)
        assertTrue("Model preparation failed: $prepared", prepared is GhostPocResult.Success)
        val pssBefore = Debug.getPss()
        val engineResult = GhostOnnxEngine.load(store, spec)
        assertTrue("Model load failed: $engineResult", engineResult is GhostPocResult.Success)
        val engine = (engineResult as GhostPocResult.Success).value
        try {
            val metadata = engine.metadata
            log(
                "modelSize=${engine.loadMetrics.modelSizeBytes} " +
                    "sha256=${engine.loadMetrics.modelSha256} " +
                    "integrityMs=${engine.loadMetrics.integrityCheckMillis} " +
                    "sessionCreateMs=${engine.loadMetrics.sessionCreateMillis} " +
                    "totalLoadMs=${engine.loadMetrics.totalLoadMillis} " +
                    "producer=${metadata.producerName} graph=${metadata.graphName}",
            )
            metadata.inputs.forEach { log("input=${it.name} type=${it.javaType}/${it.onnxType} shape=${it.displayShape()}") }
            metadata.outputs.forEach { log("output=${it.name} type=${it.javaType}/${it.onnxType} shape=${it.displayShape()}") }
            assertTrue(metadata.inputs.isNotEmpty())
            assertTrue(metadata.outputs.isNotEmpty())

            val syntheticInputs = mutableListOf<GhostInferenceInput>()
            for (input in metadata.inputs) {
                assumeTrue(
                    "Only float32 synthetic tensors are used in this PoC: ${input.name}=${input.javaType}",
                    input.isFloat32 && !input.hasDynamicDimensions,
                )
                val shape = input.shape.map { it ?: error("dynamic dimension") }
                val count = shape.fold(1L) { acc, dim -> acc * dim }
                assumeTrue("Input too large for synthetic PoC tensor: $count", count in 1..4_000_000L)
                val values = FloatArray(count.toInt()) { index -> ((index % 17) - 8) / 100f }
                syntheticInputs += GhostInferenceInput(input.name, shape, values)
            }
            val pssAfterLoad = Debug.getPss()
            val first = engine.infer(syntheticInputs)
            assertTrue(
                "First inference failed: ${(first as? GhostPocResult.Failure)?.error}",
                first is GhostPocResult.Success,
            )
            val firstResult = (first as GhostPocResult.Success).value
            assertFalse("Output contains NaN/Inf", firstResult.hasNonFiniteValues)
            assertTrue(firstResult.outputs.isNotEmpty())
            firstResult.outputs.forEach { output ->
                log(
                    "output=${output.name} shape=${output.shape} values=${output.values.size} " +
                        "min=${output.values.minOrNull()} max=${output.values.maxOrNull()} " +
                        "nonFinite=${output.nonFiniteCount}",
                )
            }
            val times = mutableListOf<Long>()
            repeat(3) {
                val run = engine.infer(syntheticInputs)
                assertTrue(
                    "Repeat inference failed: ${(run as? GhostPocResult.Failure)?.error}",
                    run is GhostPocResult.Success,
                )
                val result = (run as GhostPocResult.Success).value
                assertFalse(result.hasNonFiniteValues)
                times += result.inferenceMillis
            }
            times.sort()
            val pssAfterInference = Debug.getPss()
            log(
                "firstInferenceMs=${firstResult.inferenceMillis} repeatMs=${times} " +
                    "medianMs=${times[times.size / 2]} pssBeforeKb=$pssBefore " +
                    "pssAfterLoadKb=$pssAfterLoad pssAfterInferenceKb=$pssAfterInference",
            )
            log(
                "device=${Build.MANUFACTURER} ${Build.MODEL} android=${Build.VERSION.RELEASE} " +
                    "abi=${Build.SUPPORTED_ABIS.joinToString(",")} runtime=${runtimeVersion()}",
            )
        } finally {
            engine.close()
            assertTrue(engine.isClosed())
        }
        val afterClose = engine.infer(emptyList())
        assertTrue(afterClose is GhostPocResult.Failure)
        assertEqualsError(GhostPocError.SessionClosed, (afterClose as GhostPocResult.Failure).error)
    }

    private fun runtimeVersion(): String =
        when (val result = OnnxRuntimeHost().initialize()) {
            is GhostPocResult.Success -> result.value.version
            is GhostPocResult.Failure -> "unavailable"
        }

    private fun assertEqualsError(expected: GhostPocError, actual: GhostPocError) {
        assertNotNull(actual)
        assertTrue("Expected $expected but was $actual", expected == actual)
    }

    @Suppress("unused")
    private fun formatDuration(nanos: Long): String =
        String.format(Locale.US, "%.2f ms", TimeUnit.NANOSECONDS.toMicros(nanos) / 1000.0)
}
