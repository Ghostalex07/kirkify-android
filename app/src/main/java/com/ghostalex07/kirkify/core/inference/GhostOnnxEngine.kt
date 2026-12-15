package com.ghostalex07.kirkify.core.inference

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtException
import ai.onnxruntime.OrtSession
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

data class GhostRuntimeConfig(
    val intraOpNumThreads: Int = 2,
    val interOpNumThreads: Int = 1,
    val optimizationLevel: OrtSession.SessionOptions.OptLevel =
        OrtSession.SessionOptions.OptLevel.ALL_OPT,
    val useArena: Boolean = true,
) {
    init {
        require(intraOpNumThreads >= 1) { "intraOpNumThreads must be >= 1" }
        require(interOpNumThreads >= 1) { "interOpNumThreads must be >= 1" }
    }
}

data class GhostLoadMetrics(
    val integrityCheckMillis: Long,
    val sessionCreateMillis: Long,
    val totalLoadMillis: Long,
    val modelSizeBytes: Long,
    val modelSha256: String,
)

data class GhostInferenceResult(
    val inferenceMillis: Long,
    val outputs: List<GhostInferenceOutput>,
) {
    val hasNonFiniteValues: Boolean get() = outputs.any { it.nonFiniteCount > 0 }

    override fun toString(): String =
        "GhostInferenceResult(inferenceMillis=$inferenceMillis, outputs=$outputs)"
}

/**
 * Isolated Phase 5.1 ONNX Runtime session wrapper for the owner-provided GHOST
 * 1-block ONNX model.
 *
 * It only verifies/holds the model, inspects its input/output contract and runs
 * caller-supplied tensors. It does not implement face detection, alignment,
 * blending, effects, image decoding or any UI flow.
 */
class GhostOnnxEngine private constructor(
    private val environment: OrtEnvironment,
    private val options: OrtSession.SessionOptions,
    private val session: OrtSession,
    val metadata: GhostModelMetadata,
    val verifiedModel: VerifiedGhostModel,
    val loadMetrics: GhostLoadMetrics,
) : AutoCloseable {
    private var closed = false

    fun isClosed(): Boolean = closed

    suspend fun infer(
        inputs: List<GhostInferenceInput>,
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    ): GhostPocResult<GhostInferenceResult> = withContext(ioDispatcher) {
        currentCoroutineContext().ensureActive()
        if (closed) return@withContext GhostPocResult.Failure(GhostPocError.SessionClosed)
        metadata.validateInputs(inputs)?.let { error ->
            return@withContext GhostPocResult.Failure(error)
        }

        val tensors = mutableListOf<OnnxTensor>()
        var result: OrtSession.Result? = null
        try {
            val inputMap = LinkedHashMap<String, OnnxTensor>()
            for (input in inputs) {
                val direct = ByteBuffer.allocateDirect(input.values.size * Float.SIZE_BYTES)
                    .order(ByteOrder.nativeOrder())
                    .asFloatBuffer()
                direct.put(input.values)
                direct.rewind()
                val tensor = OnnxTensor.createTensor(
                    environment,
                    direct as FloatBuffer,
                    input.shape.toLongArray(),
                )
                tensors += tensor
                inputMap[input.name] = tensor
            }

            currentCoroutineContext().ensureActive()
            val started = System.nanoTime()
            result = session.run(inputMap)
            val elapsedNanos = System.nanoTime() - started
            currentCoroutineContext().ensureActive()

            val outputs = mutableListOf<GhostInferenceOutput>()
            for ((name, value) in result) {
                if (value !is OnnxTensor) {
                    return@withContext GhostPocResult.Failure(
                        GhostPocError.UnsupportedOutput("Output $name is not a tensor"),
                    )
                }
                val info = value.info
                if (info.type != ai.onnxruntime.OnnxJavaType.FLOAT) {
                    return@withContext GhostPocResult.Failure(
                        GhostPocError.UnsupportedOutput(
                            "Only float32 outputs are supported; output $name is ${info.type.name}",
                        ),
                    )
                }
                val buffer = value.floatBuffer
                    ?: return@withContext GhostPocResult.Failure(
                        GhostPocError.UnsupportedOutput("Output $name cannot be read as float32"),
                    )
                val values = FloatArray(buffer.remaining())
                buffer.get(values)
                val actualShape = info.getShape().toList()
                val expectedSpec = metadata.outputs.firstOrNull { it.name == name }
                    ?: GhostTensorSpec.fromTensorInfo(name, info)
                if (expectedSpec.shape.any { it != null } &&
                    !expectedSpec.matchesShape(actualShape.filter { it > 0 })
                ) {
                    return@withContext GhostPocResult.Failure(
                        GhostPocError.UnsupportedOutput(
                            "Output $name shape $actualShape does not match ${expectedSpec.displayShape()}",
                        ),
                    )
                }
                outputs += GhostInferenceOutput(
                    name = name,
                    spec = expectedSpec,
                    shape = actualShape,
                    values = values,
                    nonFiniteCount = values.count { !it.isFinite() },
                )
            }
            GhostPocResult.Success(
                GhostInferenceResult(
                    inferenceMillis = elapsedNanos / 1_000_000L,
                    outputs = outputs,
                ),
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: OutOfMemoryError) {
            GhostPocResult.Failure(GhostPocError.OutOfMemory)
        } catch (error: OrtException) {
            GhostPocResult.Failure(GhostPocError.InferenceFailed(error.safeDetail()))
        } catch (error: IllegalArgumentException) {
            GhostPocResult.Failure(GhostPocError.InvalidInput(error.safeDetail()))
        } catch (error: IllegalStateException) {
            GhostPocResult.Failure(
                if (closed) GhostPocError.SessionClosed
                else GhostPocError.InferenceFailed(error.safeDetail()),
            )
        } catch (error: Exception) {
            GhostPocResult.Failure(GhostPocError.InferenceFailed(error.safeDetail()))
        } finally {
            quietClose(result)
            tensors.forEach(::quietClose)
        }
    }

    override fun close() {
        if (closed) return
        closed = true
        quietClose(session)
        quietClose(options)
    }

    companion object {
        suspend fun load(
            store: GhostModelStore,
            spec: GhostModelSpec,
            runtimeConfig: GhostRuntimeConfig = GhostRuntimeConfig(),
            ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
        ): GhostPocResult<GhostOnnxEngine> = withContext(ioDispatcher) {
            currentCoroutineContext().ensureActive()
            val totalStarted = System.nanoTime()
            val verified = when (val result = store.verifyExisting(spec)) {
                is GhostPocResult.Success -> result.value
                is GhostPocResult.Failure -> return@withContext result
            }
            currentCoroutineContext().ensureActive()

            var options: OrtSession.SessionOptions? = null
            var session: OrtSession? = null
            try {
                val host = OnnxRuntimeHost()
                when (val init = host.initialize()) {
                    is GhostPocResult.Failure -> return@withContext init
                    is GhostPocResult.Success -> Unit
                }
                val environment = host.environment()
                val createdOptions = OrtSession.SessionOptions()
                options = createdOptions
                createdOptions.setOptimizationLevel(runtimeConfig.optimizationLevel)
                createdOptions.setIntraOpNumThreads(runtimeConfig.intraOpNumThreads)
                createdOptions.setInterOpNumThreads(runtimeConfig.interOpNumThreads)
                createdOptions.setCPUArenaAllocator(runtimeConfig.useArena)

                val sessionStarted = System.nanoTime()
                val createdSession = environment.createSession(
                    verified.file.absolutePath,
                    createdOptions,
                )
                session = createdSession
                val sessionCreateMillis = (System.nanoTime() - sessionStarted) / 1_000_000L
                currentCoroutineContext().ensureActive()

                val metadata = when (val result = GhostModelMetadata.fromSession(createdSession)) {
                    is GhostPocResult.Success -> result.value
                    is GhostPocResult.Failure -> {
                        quietClose(createdSession)
                        session = null
                        quietClose(createdOptions)
                        options = null
                        return@withContext result
                    }
                }
                val totalLoadMillis = (System.nanoTime() - totalStarted) / 1_000_000L
                GhostPocResult.Success(
                    GhostOnnxEngine(
                        environment = environment,
                        options = createdOptions,
                        session = createdSession,
                        metadata = metadata,
                        verifiedModel = verified,
                        loadMetrics = GhostLoadMetrics(
                            integrityCheckMillis = verified.verifyMillis,
                            sessionCreateMillis = sessionCreateMillis,
                            totalLoadMillis = totalLoadMillis,
                            modelSizeBytes = verified.sizeBytes,
                            modelSha256 = verified.sha256,
                        ),
                    ),
                )
            } catch (cancelled: CancellationException) {
                quietClose(session)
                quietClose(options)
                throw cancelled
            } catch (error: OutOfMemoryError) {
                quietClose(session)
                quietClose(options)
                GhostPocResult.Failure(GhostPocError.OutOfMemory)
            } catch (error: OrtException) {
                quietClose(session)
                quietClose(options)
                GhostPocResult.Failure(GhostPocError.ModelLoadFailed(error.safeDetail()))
            } catch (error: Exception) {
                quietClose(session)
                quietClose(options)
                GhostPocResult.Failure(GhostPocError.ModelLoadFailed(error.safeDetail()))
            }
        }
    }
}
