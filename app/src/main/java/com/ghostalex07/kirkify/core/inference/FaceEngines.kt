package com.ghostalex07.kirkify.core.inference

import com.ghostalex07.kirkify.domain.processing.AlignedFace
import com.ghostalex07.kirkify.domain.processing.ArgbImage
import com.ghostalex07.kirkify.domain.processing.DetectedFace
import com.ghostalex07.kirkify.domain.processing.FaceDetectionEngine
import com.ghostalex07.kirkify.domain.processing.FaceSwapEngine
import com.ghostalex07.kirkify.domain.processing.GeneratedFace256
import com.ghostalex07.kirkify.domain.processing.LocalProcessingError
import com.ghostalex07.kirkify.domain.processing.LocalProcessingResult
import com.ghostalex07.kirkify.domain.processing.SourceEmbedding
import kotlin.math.roundToInt

/** Real SCRFD ONNX detector wrapper. */
class ScrfdFaceDetectionEngine(
    private val runtime: LocalInferenceRuntime,
    private val inputSize: Int = 640,
    private val threshold: Float = 0.6f,
    private val nmsThreshold: Float = 0.4f,
    private val maxFaces: Int = 10,
) : FaceDetectionEngine {
    override suspend fun detect(image: ArgbImage): LocalProcessingResult<List<DetectedFace>> {
        val preprocessed = try {
            ScrfdPreprocessor.preprocess(image, inputSize)
        } catch (error: OutOfMemoryError) {
            return LocalProcessingResult.Failure(LocalProcessingError.OutOfMemory)
        } catch (error: Throwable) {
            return LocalProcessingResult.Failure(
                LocalProcessingError.DetectorFailed(error.javaClass.simpleName),
            )
        }
        val raw = when (val result = runtime.runDetector(preprocessed.input, inputSize)) {
            is LocalProcessingResult.Success -> result.value
            is LocalProcessingResult.Failure -> return result
        }
        return ScrfdDecoder.decode(
            output = raw,
            detScale = preprocessed.detScale,
            threshold = threshold,
            nmsThreshold = nmsThreshold,
            maxFaces = maxFaces,
        )
    }
}

/** Real GHOST ONNX swap wrapper: target/source tensors -> output0 -> RGB bytes. */
class GhostFaceSwapEngine(
    private val runtime: LocalInferenceRuntime,
) : FaceSwapEngine {
    override suspend fun swap(
        aligned: AlignedFace,
        embedding: SourceEmbedding,
    ): LocalProcessingResult<GeneratedFace256> {
        val input = try {
            toNchwNormalized(aligned.target256Rgb)
        } catch (error: OutOfMemoryError) {
            return LocalProcessingResult.Failure(LocalProcessingError.OutOfMemory)
        }
        val output = when (val result = runtime.runGhost(input, embedding.values)) {
            is LocalProcessingResult.Success -> result.value
            is LocalProcessingResult.Failure -> return result
        }
        return try {
            LocalProcessingResult.Success(GeneratedFace256(fromNchwNormalized(output.values)))
        } catch (error: OutOfMemoryError) {
            LocalProcessingResult.Failure(LocalProcessingError.OutOfMemory)
        }
    }

    private fun toNchwNormalized(target256Rgb: ByteArray): FloatArray {
        require(target256Rgb.size == 256 * 256 * 3)
        val out = FloatArray(3 * 256 * 256)
        val plane = 256 * 256
        for (i in 0 until plane) {
            val base = i * 3
            out[i] = normalize(target256Rgb[base].toInt() and 0xFF)
            out[plane + i] = normalize(target256Rgb[base + 1].toInt() and 0xFF)
            out[2 * plane + i] = normalize(target256Rgb[base + 2].toInt() and 0xFF)
        }
        return out
    }

    private fun normalize(channel: Int): Float = (channel / 255f - 0.5f) / 0.5f

    private fun fromNchwNormalized(values: FloatArray): ByteArray {
        require(values.size == 3 * 256 * 256)
        val plane = 256 * 256
        val out = ByteArray(3 * plane)
        for (i in 0 until plane) {
            val base = i * 3
            out[base] = denormalize(values[i])
            out[base + 1] = denormalize(values[plane + i])
            out[base + 2] = denormalize(values[2 * plane + i])
        }
        return out
    }

    private fun denormalize(value: Float): Byte =
        ((value * 0.5f + 0.5f).coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255).toByte()
}
