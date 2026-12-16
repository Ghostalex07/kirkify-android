package com.ghostalex07.kirkify.core.inference

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtException
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import com.ghostalex07.kirkify.domain.processing.LocalProcessingError
import com.ghostalex07.kirkify.domain.processing.LocalProcessingResult
import com.ghostalex07.kirkify.domain.processing.ModelRepository
import com.ghostalex07.kirkify.domain.processing.PreparedModelBundle
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class GhostOutput0(
    val values: FloatArray,
    val inferenceMillis: Long,
)

/**
 * Process-wide ORT CPU runtime: one persistent GHOST session and one SCRFD
 * session, lazy-loaded with duplicate-load protection and serialized runs.
 * Sessions are closed only on explicit shutdown, never on job cancellation.
 */
class LocalInferenceRuntime(
    private val modelRepository: ModelRepository,
    private val config: GhostRuntimeConfig = GhostRuntimeConfig(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : AutoCloseable {
    private val mutex = Mutex()
    @Volatile private var closed = false
    private var preparedBundle: PreparedModelBundle? = null
    private var environment: OrtEnvironment? = null
    private var ghostSession: OrtSession? = null
    private var ghostOptions: OrtSession.SessionOptions? = null
    private var detectorSession: OrtSession? = null
    private var detectorOptions: OrtSession.SessionOptions? = null
    private var detectorInputName: String? = null

    fun isClosed(): Boolean = closed

    suspend fun runGhost(
        targetNchw: FloatArray,
        sourceEmbedding: FloatArray,
    ): LocalProcessingResult<GhostOutput0> = withContext(ioDispatcher) {
        if (targetNchw.size != 3 * 256 * 256) {
            return@withContext LocalProcessingResult.Failure(
                LocalProcessingError.InvalidInput("GHOST target must be 1x3x256x256"),
            )
        }
        if (sourceEmbedding.size != 512) {
            return@withContext LocalProcessingResult.Failure(
                LocalProcessingError.InvalidInput("GHOST source must be 512 floats"),
            )
        }
        if (targetNchw.any { !it.isFinite() } || sourceEmbedding.any { !it.isFinite() }) {
            return@withContext LocalProcessingResult.Failure(
                LocalProcessingError.InvalidInput("GHOST input contains non-finite values"),
            )
        }
        mutex.withLock {
            currentCoroutineContext().ensureActive()
            if (closed) {
                return@withLock LocalProcessingResult.Failure(LocalProcessingError.SessionClosed)
            }
            val session = when (val ensured = ensureGhostLocked()) {
                is LocalProcessingResult.Success -> ensured.value
                is LocalProcessingResult.Failure -> return@withLock ensured
            }
            val env = environment ?: return@withLock LocalProcessingResult.Failure(
                LocalProcessingError.RuntimeInitializationFailed("Runtime not initialized"),
            )
            var result: OrtSession.Result? = null
            var targetTensor: OnnxTensor? = null
            var sourceTensor: OnnxTensor? = null
            try {
                val targetBuffer = ByteBuffer.allocateDirect(targetNchw.size * Float.SIZE_BYTES)
                    .order(ByteOrder.nativeOrder())
                targetBuffer.asFloatBuffer().put(targetNchw)
                targetBuffer.rewind()
                targetTensor = OnnxTensor.createTensor(
                    env,
                    targetBuffer.asFloatBuffer(),
                    longArrayOf(1, 3, 256, 256),
                )
                val sourceBuffer = ByteBuffer.allocateDirect(sourceEmbedding.size * Float.SIZE_BYTES)
                    .order(ByteOrder.nativeOrder())
                sourceBuffer.asFloatBuffer().put(sourceEmbedding)
                sourceBuffer.rewind()
                sourceTensor = OnnxTensor.createTensor(
                    env,
                    sourceBuffer.asFloatBuffer(),
                    longArrayOf(1, 512),
                )
                val inputs = LinkedHashMap<String, OnnxTensor>()
                inputs["target"] = targetTensor
                inputs["source"] = sourceTensor
                val started = System.nanoTime()
                result = session.run(inputs, setOf("0"))
                val elapsed = (System.nanoTime() - started) / 1_000_000L
                val outputValue = result.get("0").orElse(null)
                if (outputValue !is OnnxTensor) {
                    return@withLock LocalProcessingResult.Failure(
                        LocalProcessingError.InferenceFailed("Missing output 0 tensor"),
                    )
                }
                val info: TensorInfo = outputValue.info
                if (info.type != ai.onnxruntime.OnnxJavaType.FLOAT) {
                    return@withLock LocalProcessingResult.Failure(
                        LocalProcessingError.InferenceFailed("Output 0 is not float32"),
                    )
                }
                val shape = info.shape
                if (shape.size != 4 || shape[0] != 1L || shape[1] != 3L || shape[2] != 256L || shape[3] != 256L) {
                    return@withLock LocalProcessingResult.Failure(
                        LocalProcessingError.InferenceFailed("Unexpected output0 shape"),
                    )
                }
                val fb = outputValue.floatBuffer
                    ?: return@withLock LocalProcessingResult.Failure(
                        LocalProcessingError.InferenceFailed("Output 0 not readable"),
                    )
                val values = FloatArray(fb.remaining())
                fb.get(values)
                if (values.size != 3 * 256 * 256 || values.any { !it.isFinite() }) {
                    return@withLock LocalProcessingResult.Failure(
                        LocalProcessingError.InferenceFailed("Invalid output0 values"),
                    )
                }
                LocalProcessingResult.Success(GhostOutput0(values, elapsed))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: OutOfMemoryError) {
                LocalProcessingResult.Failure(LocalProcessingError.OutOfMemory)
            } catch (error: OrtException) {
                LocalProcessingResult.Failure(
                    LocalProcessingError.InferenceFailed(error.safeDetail()),
                )
            } catch (error: Throwable) {
                LocalProcessingResult.Failure(
                    LocalProcessingError.InferenceFailed(error.safeDetail()),
                )
            } finally {
                quietClose(result)
                quietClose(targetTensor)
                quietClose(sourceTensor)
            }
        }
    }

    suspend fun runDetector(
        inputNchw: FloatArray,
        inputSize: Int,
    ): LocalProcessingResult<ScrfdRawOutput> = withContext(ioDispatcher) {
        if (inputSize <= 0 || inputSize % 32 != 0 || inputNchw.size != 3 * inputSize * inputSize) {
            return@withContext LocalProcessingResult.Failure(
                LocalProcessingError.InvalidInput("Invalid detector input tensor dimensions"),
            )
        }
        if (inputNchw.any { !it.isFinite() }) {
            return@withContext LocalProcessingResult.Failure(
                LocalProcessingError.InvalidInput("Detector input contains non-finite values"),
            )
        }
        mutex.withLock {
            currentCoroutineContext().ensureActive()
            if (closed) {
                return@withLock LocalProcessingResult.Failure(LocalProcessingError.SessionClosed)
            }
            val session = when (val ensured = ensureDetectorLocked()) {
                is LocalProcessingResult.Success -> ensured.value
                is LocalProcessingResult.Failure -> return@withLock ensured
            }
            val env = environment ?: return@withLock LocalProcessingResult.Failure(
                LocalProcessingError.RuntimeInitializationFailed("Runtime not initialized"),
            )
            val inputName = detectorInputName ?: return@withLock LocalProcessingResult.Failure(
                LocalProcessingError.ModelLoadFailed("Detector input name missing"),
            )
            var result: OrtSession.Result? = null
            var tensor: OnnxTensor? = null
            try {
                val buffer = ByteBuffer.allocateDirect(inputNchw.size * Float.SIZE_BYTES)
                    .order(ByteOrder.nativeOrder())
                buffer.asFloatBuffer().put(inputNchw)
                buffer.rewind()
                tensor = OnnxTensor.createTensor(
                    env,
                    buffer.asFloatBuffer(),
                    longArrayOf(1, 3, inputSize.toLong(), inputSize.toLong()),
                )
                result = session.run(LinkedHashMap<String, OnnxTensor>().apply { put(inputName, tensor!!) })
                val input = result ?: return@withLock LocalProcessingResult.Failure(
                    LocalProcessingError.DetectorFailed("Missing detector result"),
                )
                fun readOutput(name: String): FloatArray {
                    val v = input.get(name).orElse(null)
                    if (v !is OnnxTensor) {
                        throw DetectorShapeException("Missing/ non-tensor output $name")
                    }
                    val info = v.info
                    if (info.type != ai.onnxruntime.OnnxJavaType.FLOAT) {
                        throw DetectorShapeException("Output $name is not float32")
                    }
                    val fb = v.floatBuffer ?: throw DetectorShapeException("Output $name unreadable")
                    val arr = FloatArray(fb.remaining())
                    fb.get(arr)
                    return arr
                }
                fun expected(component: String, stride: Int, multiplier: Int): Int {
                    val side = inputSize / stride
                    return side * side * 2 * multiplier
                }
                val score8 = readOutput(ScrfdContract.SCORE_NAMES[0]).also {
                    if (it.size != expected("score8", 8, 1)) throw DetectorShapeException("score8 shape mismatch")
                }
                val score16 = readOutput(ScrfdContract.SCORE_NAMES[1]).also {
                    if (it.size != expected("score16", 16, 1)) throw DetectorShapeException("score16 shape mismatch")
                }
                val score32 = readOutput(ScrfdContract.SCORE_NAMES[2]).also {
                    if (it.size != expected("score32", 32, 1)) throw DetectorShapeException("score32 shape mismatch")
                }
                val bbox8 = readOutput(ScrfdContract.BBOX_NAMES[0]).also {
                    if (it.size != expected("bbox8", 8, 4)) throw DetectorShapeException("bbox8 shape mismatch")
                }
                val bbox16 = readOutput(ScrfdContract.BBOX_NAMES[1]).also {
                    if (it.size != expected("bbox16", 16, 4)) throw DetectorShapeException("bbox16 shape mismatch")
                }
                val bbox32 = readOutput(ScrfdContract.BBOX_NAMES[2]).also {
                    if (it.size != expected("bbox32", 32, 4)) throw DetectorShapeException("bbox32 shape mismatch")
                }
                val kps8 = readOutput(ScrfdContract.KPS_NAMES[0]).also {
                    if (it.size != expected("kps8", 8, 10)) throw DetectorShapeException("kps8 shape mismatch")
                }
                val kps16 = readOutput(ScrfdContract.KPS_NAMES[1]).also {
                    if (it.size != expected("kps16", 16, 10)) throw DetectorShapeException("kps16 shape mismatch")
                }
                val kps32 = readOutput(ScrfdContract.KPS_NAMES[2]).also {
                    if (it.size != expected("kps32", 32, 10)) throw DetectorShapeException("kps32 shape mismatch")
                }
                LocalProcessingResult.Success(
                    ScrfdRawOutput(
                        inputSize = inputSize,
                        score8 = score8, score16 = score16, score32 = score32,
                        bbox8 = bbox8, bbox16 = bbox16, bbox32 = bbox32,
                        kps8 = kps8, kps16 = kps16, kps32 = kps32,
                    ),
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: OutOfMemoryError) {
                LocalProcessingResult.Failure(LocalProcessingError.OutOfMemory)
            } catch (error: DetectorShapeException) {
                LocalProcessingResult.Failure(LocalProcessingError.DetectorFailed(error.message ?: "shape"))
            } catch (error: OrtException) {
                LocalProcessingResult.Failure(LocalProcessingError.DetectorFailed(error.safeDetail()))
            } catch (error: Throwable) {
                LocalProcessingResult.Failure(LocalProcessingError.DetectorFailed(error.safeDetail()))
            } finally {
                quietClose(result)
                quietClose(tensor)
            }
        }
    }

    private suspend fun ensureGhostLocked(): LocalProcessingResult<OrtSession> {
        ghostSession?.let { return LocalProcessingResult.Success(it) }
        val bundle = when (val prepared = ensureBundleLocked()) {
            is LocalProcessingResult.Success -> prepared.value
            is LocalProcessingResult.Failure -> return prepared
        }
        val env = environment ?: run {
            val init = initializeEnvironmentLocked()
            if (init is LocalProcessingResult.Failure) return init
            environment!!
        }
        var options: OrtSession.SessionOptions? = null
        var session: OrtSession? = null
        try {
            options = createOptions()
            session = env.createSession(bundle.ghostModelPath, options)
            val metadata = when (val meta = GhostModelMetadata.fromSession(session)) {
                is GhostPocResult.Success -> meta.value
                is GhostPocResult.Failure -> {
                    quietClose(session)
                    quietClose(options)
                    return LocalProcessingResult.Failure(
                        LocalProcessingError.ModelLoadFailed("Invalid GHOST metadata"),
                    )
                }
            }
            val target = metadata.inputs.firstOrNull { it.name == "target" }
            val source = metadata.inputs.firstOrNull { it.name == "source" }
            val output0 = metadata.outputs.firstOrNull { it.name == "0" }
            if (target == null || target.shape != listOf(1L, 3L, 256L, 256L) ||
                source == null || source.shape != listOf(1L, 512L) ||
                output0 == null || output0.shape != listOf(1L, 3L, 256L, 256L)
            ) {
                quietClose(session)
                quietClose(options)
                return LocalProcessingResult.Failure(
                    LocalProcessingError.ModelLoadFailed("Unexpected GHOST input/output contract"),
                )
            }
            ghostOptions = options
            ghostSession = session
            return LocalProcessingResult.Success(session)
        } catch (cancelled: CancellationException) {
            quietClose(session)
            quietClose(options)
            throw cancelled
        } catch (error: OutOfMemoryError) {
            quietClose(session)
            quietClose(options)
            return LocalProcessingResult.Failure(LocalProcessingError.OutOfMemory)
        } catch (error: Throwable) {
            quietClose(session)
            quietClose(options)
            return LocalProcessingResult.Failure(LocalProcessingError.ModelLoadFailed(error.safeDetail()))
        }
    }

    private suspend fun ensureDetectorLocked(): LocalProcessingResult<OrtSession> {
        detectorSession?.let { return LocalProcessingResult.Success(it) }
        val bundle = when (val prepared = ensureBundleLocked()) {
            is LocalProcessingResult.Success -> prepared.value
            is LocalProcessingResult.Failure -> return prepared
        }
        val env = environment ?: run {
            val init = initializeEnvironmentLocked()
            if (init is LocalProcessingResult.Failure) return init
            environment!!
        }
        var options: OrtSession.SessionOptions? = null
        var session: OrtSession? = null
        try {
            options = createOptions()
            session = env.createSession(bundle.detectorModelPath, options)
            val inputKeys = session.inputInfo.keys
            val outputKeys = session.outputNames
            if (inputKeys.size != 1 || outputKeys != ScrfdContract.OUTPUT_NAMES) {
                quietClose(session)
                quietClose(options)
                return LocalProcessingResult.Failure(
                    LocalProcessingError.ModelLoadFailed("Unexpected SCRFD input/output contract"),
                )
            }
            for ((_, node) in session.inputInfo) {
                val info = node.info
                if (info is TensorInfo) {
                    val shape = info.shape
                    if (shape.isEmpty() || shape[0] != 1L || shape[1] != 3L) {
                        quietClose(session)
                        quietClose(options)
                        return LocalProcessingResult.Failure(
                            LocalProcessingError.ModelLoadFailed("Unexpected SCRFD input shape"),
                        )
                    }
                }
            }
            detectorInputName = inputKeys.first()
            detectorOptions = options
            detectorSession = session
            return LocalProcessingResult.Success(session)
        } catch (cancelled: CancellationException) {
            quietClose(session)
            quietClose(options)
            throw cancelled
        } catch (error: OutOfMemoryError) {
            quietClose(session)
            quietClose(options)
            return LocalProcessingResult.Failure(LocalProcessingError.OutOfMemory)
        } catch (error: Throwable) {
            quietClose(session)
            quietClose(options)
            return LocalProcessingResult.Failure(LocalProcessingError.ModelLoadFailed(error.safeDetail()))
        }
    }

    private suspend fun ensureBundleLocked(): LocalProcessingResult<PreparedModelBundle> {
        preparedBundle?.let { return LocalProcessingResult.Success(it) }
        return when (val result = modelRepository.prepare()) {
            is LocalProcessingResult.Success -> {
                preparedBundle = result.value
                result
            }
            is LocalProcessingResult.Failure -> result
        }
    }

    private fun initializeEnvironmentLocked(): LocalProcessingResult<Unit> = try {
        environment = OrtEnvironment.getEnvironment()
        LocalProcessingResult.Success(Unit)
    } catch (error: OutOfMemoryError) {
        LocalProcessingResult.Failure(LocalProcessingError.OutOfMemory)
    } catch (error: Throwable) {
        LocalProcessingResult.Failure(
            LocalProcessingError.RuntimeInitializationFailed(error.safeDetail()),
        )
    }

    private fun createOptions(): OrtSession.SessionOptions {
        val options = OrtSession.SessionOptions()
        options.setOptimizationLevel(config.optimizationLevel)
        options.setIntraOpNumThreads(config.intraOpNumThreads)
        options.setInterOpNumThreads(config.interOpNumThreads)
        options.setCPUArenaAllocator(config.useArena)
        return options
    }

    @Synchronized
    override fun close() {
        if (closed) return
        closed = true
        quietClose(ghostSession); ghostSession = null
        quietClose(ghostOptions); ghostOptions = null
        quietClose(detectorSession); detectorSession = null
        quietClose(detectorOptions); detectorOptions = null
        preparedBundle = null
        detectorInputName = null
    }

    private class DetectorShapeException(message: String) : RuntimeException(message)
}
