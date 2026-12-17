package com.ghostalex07.kirkify.core.processing

import com.ghostalex07.kirkify.core.face.QualityPolicyEvaluator
import com.ghostalex07.kirkify.domain.photo.PreparedPhoto
import com.ghostalex07.kirkify.domain.processing.BlendConfig
import com.ghostalex07.kirkify.domain.processing.EffectRepository
import com.ghostalex07.kirkify.domain.processing.FaceAlignmentEngine
import com.ghostalex07.kirkify.domain.processing.FaceBlendEngine
import com.ghostalex07.kirkify.domain.processing.FaceDetectionEngine
import com.ghostalex07.kirkify.domain.processing.FaceRejectReason
import com.ghostalex07.kirkify.domain.processing.FaceSwapEngine
import com.ghostalex07.kirkify.domain.processing.FaceWarning
import com.ghostalex07.kirkify.domain.processing.LocalImageCodec
import com.ghostalex07.kirkify.domain.processing.LocalPhotoProcessor
import com.ghostalex07.kirkify.domain.processing.LocalProcessingError
import com.ghostalex07.kirkify.domain.processing.LocalProcessingResult
import com.ghostalex07.kirkify.domain.processing.ModelRepository
import com.ghostalex07.kirkify.domain.processing.PipelineStage
import com.ghostalex07.kirkify.domain.processing.ProcessedPhoto
import com.ghostalex07.kirkify.domain.processing.QualityPolicy
import com.ghostalex07.kirkify.domain.processing.ResultStore
import com.ghostalex07.kirkify.domain.processing.SourceEmbedding
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * Orchestrates the local offline pipeline: models -> effect embedding ->
 * detection -> deterministic sequential align/quality/swap/blend -> save.
 * Per-face failures are skipped while at least one face succeeds; blocking
 * ORT inference is cancelled cooperatively between stages.
 */
class DefaultLocalPhotoProcessor(
    private val modelRepository: ModelRepository,
    private val effectRepository: EffectRepository,
    private val detectionEngine: FaceDetectionEngine,
    private val alignmentEngine: FaceAlignmentEngine,
    private val swapEngine: FaceSwapEngine,
    private val blendEngine: FaceBlendEngine,
    private val imageCodec: LocalImageCodec,
    private val resultStore: ResultStore,
    private val qualityPolicy: QualityPolicy = QualityPolicy(),
    private val blendConfig: BlendConfig = BlendConfig(),
    private val processingDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : LocalPhotoProcessor {
    private val qualityEvaluator = QualityPolicyEvaluator(qualityPolicy)

    override suspend fun process(
        photo: PreparedPhoto,
        effectId: String,
        onProgress: (PipelineStage) -> Unit,
    ): LocalProcessingResult<ProcessedPhoto> = withContext(processingDispatcher) {
        val rejectionReasons = ArrayList<FaceRejectReason>()
        val warnings = ArrayList<FaceWarning>()
        try {
            currentCoroutineContext().ensureActive()
            onProgress(PipelineStage.LoadingAssets)
            when (val bundle = modelRepository.prepare()) {
                is LocalProcessingResult.Failure -> return@withContext bundle
                is LocalProcessingResult.Success -> Unit
            }
            currentCoroutineContext().ensureActive()
            val embeddingSet = when (val result = effectRepository.embeddingsFor(effectId)) {
                is LocalProcessingResult.Failure -> return@withContext result
                is LocalProcessingResult.Success -> result.value
            }
            if (embeddingSet.embeddings.isEmpty()) {
                return@withContext LocalProcessingResult.Failure(LocalProcessingError.EffectUnavailable)
            }
            val sourceEmbedding = averageRawEmbedding(embeddingSet.embeddings)
            val output = when (
                val decoded = imageCodec.decodePrepared(
                    photo.localPath, photo.widthPx, photo.heightPx,
                )
            ) {
                is LocalProcessingResult.Failure -> return@withContext decoded
                is LocalProcessingResult.Success -> decoded.value
            }
            currentCoroutineContext().ensureActive()
            onProgress(PipelineStage.Detecting)
            val detected = when (val result = detectionEngine.detect(output)) {
                is LocalProcessingResult.Failure -> return@withContext result
                is LocalProcessingResult.Success -> result.value
            }
            if (detected.isEmpty()) {
                return@withContext LocalProcessingResult.Failure(LocalProcessingError.NoFacesDetected)
            }
            val faces = detected.sortedWith(
                compareByDescending<com.ghostalex07.kirkify.domain.processing.DetectedFace> { it.score }
                    .thenBy { it.box.y1 }
                    .thenBy { it.box.x1 },
            ).take(MAX_FACES).mapIndexed { index, face -> face.copy(order = index) }
            var swapped = 0
            var rejected = 0
            for ((index, face) in faces.withIndex()) {
                currentCoroutineContext().ensureActive()
                val aligned = when (val result = alignmentEngine.align(output, face)) {
                    is LocalProcessingResult.Failure -> {
                        rejected++
                        rejectionReasons += FaceRejectReason.ALIGNMENT_FAILED
                        continue
                    }
                    is LocalProcessingResult.Success -> result.value
                }
                val quality = qualityEvaluator.evaluate(aligned)
                warnings += quality.warnings
                if (!quality.accepted) {
                    rejected++
                    rejectionReasons += quality.rejectionReason ?: FaceRejectReason.DEGENERATE_ALIGNMENT
                    continue
                }
                currentCoroutineContext().ensureActive()
                onProgress(PipelineStage.SwappingFace(index + 1, faces.size))
                val generated = when (val result = swapEngine.swap(aligned, sourceEmbedding)) {
                    is LocalProcessingResult.Failure -> {
                        when (result.error) {
                            is LocalProcessingError.InferenceFailed,
                            is LocalProcessingError.InvalidInput,
                            -> {
                                rejected++
                                rejectionReasons += FaceRejectReason.INFERENCE_FAILED
                                continue
                            }
                            else -> return@withContext result
                        }
                    }
                    is LocalProcessingResult.Success -> result.value
                }
                currentCoroutineContext().ensureActive()
                onProgress(PipelineStage.BlendingFace(index + 1, faces.size))
                when (val blended = blendEngine.blend(output, aligned, generated, blendConfig)) {
                    is LocalProcessingResult.Failure -> {
                        if (blended.error is LocalProcessingError.OutOfMemory) {
                            return@withContext blended
                        }
                        rejected++
                        rejectionReasons += FaceRejectReason.BLEND_FAILED
                        continue
                    }
                    is LocalProcessingResult.Success -> swapped++
                }
            }
            currentCoroutineContext().ensureActive()
            if (swapped == 0) {
                return@withContext LocalProcessingResult.Failure(
                    LocalProcessingError.NoUsableFace(rejectionReasons.map { it.name }),
                )
            }
            onProgress(PipelineStage.Saving)
            val jpeg = when (val encoded = imageCodec.encodeJpeg(output, quality = 90)) {
                is LocalProcessingResult.Failure -> return@withContext encoded
                is LocalProcessingResult.Success -> encoded.value
            }
            currentCoroutineContext().ensureActive()
            when (
                val saved = resultStore.saveJpeg(
                    jpegBytes = jpeg,
                    effectId = effectId,
                    width = output.width,
                    height = output.height,
                    facesDetected = faces.size,
                    facesSwapped = swapped,
                    facesRejected = rejected,
                    rejectionReasons = rejectionReasons.toList(),
                    warnings = warnings.distinct(),
                    isTestOnly = embeddingSet.isTestOnly,
                )
            ) {
                is LocalProcessingResult.Failure -> saved
                is LocalProcessingResult.Success -> LocalProcessingResult.Success(saved.value)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: OutOfMemoryError) {
            LocalProcessingResult.Failure(LocalProcessingError.OutOfMemory)
        } catch (error: Throwable) {
            LocalProcessingResult.Failure(
                LocalProcessingError.ProcessingFailed(error.javaClass.simpleName),
            )
        }
    }

    companion object {
        const val MAX_FACES = 10

        /**
         * Deterministic raw mean of the 512-d source embeddings (no L2
         * normalization; GHOST expects raw ArcFace-scale vectors).
         */
        internal fun averageRawEmbedding(embeddings: List<SourceEmbedding>): SourceEmbedding {
            require(embeddings.isNotEmpty()) { "At least one source embedding is required" }
            val dimensions = embeddings.first().values.size
            require(embeddings.all { it.values.size == dimensions }) {
                "Source embeddings must share the same dimension"
            }
            val count = embeddings.size.toFloat()
            val mean = FloatArray(dimensions) { index ->
                var sum = 0f
                for (embedding in embeddings) sum += embedding.values[index]
                sum / count
            }
            return SourceEmbedding(mean)
        }
    }
}
