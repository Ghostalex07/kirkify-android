package com.ghostalex07.kirkify.domain.processing

import com.ghostalex07.kirkify.domain.model.Effect
import com.ghostalex07.kirkify.domain.model.ResultId
import com.ghostalex07.kirkify.domain.photo.PreparedPhoto

/** Pure Kotlin geometry/data types used by the local face pipeline. */
data class LocalPoint(val x: Float, val y: Float)

data class FaceBox(
    val x1: Float,
    val y1: Float,
    val x2: Float,
    val y2: Float,
) {
    val width: Float get() = x2 - x1
    val height: Float get() = y2 - y1
}

data class DetectedFace(
    val box: FaceBox,
    val score: Float,
    val landmarks: List<LocalPoint>,
    val order: Int = 0,
) {
    init {
        require(landmarks.size == 5) { "A face requires exactly 5 landmarks" }
    }
}

/**
 * Affine 2x3 matrix mapping (x,y) -> (a*x + b*y + c, d*x + e*y + f).
 */
data class AffineTransform(
    val a: Float,
    val b: Float,
    val c: Float,
    val d: Float,
    val e: Float,
    val f: Float,
) {
    fun map(point: LocalPoint): LocalPoint = LocalPoint(
        x = a * point.x + b * point.y + c,
        y = d * point.x + e * point.y + f,
    )

    fun invertOrNull(): AffineTransform? {
        val det = a * e - b * d
        if (!det.isFinite() || kotlin.math.abs(det) < 1e-8f) return null
        val ia = e / det
        val ib = -b / det
        val id = -d / det
        val ie = a / det
        val ic = -(ia * c + ib * f)
        val ifv = -(id * c + ie * f)
        val result = AffineTransform(ia, ib, ic, id, ie, ifv)
        return result.takeIf {
            it.a.isFinite() && it.b.isFinite() && it.c.isFinite() &&
                it.d.isFinite() && it.e.isFinite() && it.f.isFinite()
        }
    }

    companion object {
        val IDENTITY = AffineTransform(1f, 0f, 0f, 0f, 1f, 0f)
    }
}

/** Mutable ARGB_8888 pixel buffer (row-major, Android-style int colors). */
class ArgbImage(
    val width: Int,
    val height: Int,
    val pixels: IntArray,
) {
    init {
        require(width > 0 && height > 0) { "Invalid image dimensions" }
        require(pixels.size == width * height) { "Pixel array length mismatch" }
    }

    fun copy(): ArgbImage = ArgbImage(width, height, pixels.copyOf())
}

/** Aligned face crops and diagnostics. Byte arrays are RGB row-major. */
data class AlignedFace(
    val crop224Rgb: ByteArray,
    val target256Rgb: ByteArray,
    /** Maps full prepared-image coordinates -> 224x224 crop coordinates. */
    val forwardM: AffineTransform,
    /** Maps 224x224 crop coordinates -> full prepared-image coordinates. */
    val inverseM: AffineTransform,
    val templateIndex: Int,
    val mappedLandmarks: List<LocalPoint>,
    val mappedBox: FaceBox,
    val insideImageFraction: Float,
    val blackBorderFraction: Float,
    val eyeDistancePx: Float,
    val yawProxy: Float,
    val alignmentErrorSum: Float,
) {
    init {
        require(crop224Rgb.size == 224 * 224 * 3) { "crop224Rgb must be 224x224 RGB" }
        require(target256Rgb.size == 256 * 256 * 3) { "target256Rgb must be 256x256 RGB" }
        require(mappedLandmarks.size == 5) { "mappedLandmarks must have 5 points" }
    }
}

/** Generated 256x256 RGB face output from GHOST (bytes 0..255). */
class GeneratedFace256(val rgb: ByteArray) {
    init {
        require(rgb.size == 256 * 256 * 3) { "Generated face must be 256x256 RGB" }
    }
}

data class CompositeResult(
    val changedPixels: Int,
    val changedBox: FaceBox?,
    val maskCoverage: Float,
)

data class BlendConfig(
    val erodePx: Int = 5,
    val sigma: Float = 5f,
    val borderFadePx: Int = 10,
    val luminanceCorrection: Boolean = true,
)

enum class FaceRejectReason {
    STRONG_PROFILE,
    FACE_TOO_SMALL,
    BORDER_CROP,
    DEGENERATE_ALIGNMENT,
    ALIGNMENT_FAILED,
    INFERENCE_FAILED,
    BLEND_FAILED,
}

enum class FaceWarning {
    MODERATE_YAW,
    SMALL_FACE_OR_LOW_RESOLUTION,
    BORDER_CROP,
    MANUAL_REVIEW_RECOMMENDED,
}

data class QualityPolicy(
    val rejectStrongProfile: Boolean = true,
    val rejectTemplates: Set<Int> = setOf(0, 4),
    /** Numeric guards are intentionally calibration-gated (null = disabled). */
    val minEyeDistancePx: Float? = null,
    val warnEyeDistancePx: Float? = null,
    val minInsideImageFraction: Float? = null,
    val warnInsideImageFraction: Float? = null,
) {
    init {
        require(minEyeDistancePx == null || minEyeDistancePx >= 0f)
        require(warnEyeDistancePx == null || warnEyeDistancePx >= 0f)
        require(minInsideImageFraction == null || minInsideImageFraction in 0f..1f)
        require(warnInsideImageFraction == null || warnInsideImageFraction in 0f..1f)
    }
}

data class FaceQualityDecision(
    val accepted: Boolean,
    val rejectionReason: FaceRejectReason? = null,
    val warnings: List<FaceWarning> = emptyList(),
)

sealed interface PipelineStage {
    data object LoadingAssets : PipelineStage
    data object Detecting : PipelineStage
    data class SwappingFace(val index: Int, val total: Int) : PipelineStage
    data class BlendingFace(val index: Int, val total: Int) : PipelineStage
    data object Saving : PipelineStage
}

sealed interface LocalProcessingError {
    data object ModelNotConfigured : LocalProcessingError
    data class ModelMissing(val component: String) : LocalProcessingError
    data class ModelUnreadable(val component: String, val reason: String) : LocalProcessingError
    data class ModelSizeMismatch(
        val component: String,
        val expectedBytes: Long,
        val actualBytes: Long,
    ) : LocalProcessingError

    data class ModelIntegrityMismatch(
        val component: String,
        val expectedSha256: String,
        val actualSha256: String,
    ) : LocalProcessingError

    data class InsufficientStorage(
        val requiredBytes: Long,
        val availableBytes: Long,
    ) : LocalProcessingError

    data class StorageFailure(val reason: String) : LocalProcessingError
    data class RuntimeInitializationFailed(val reason: String) : LocalProcessingError
    data class ModelLoadFailed(val reason: String) : LocalProcessingError
    data object SessionClosed : LocalProcessingError
    data class InvalidManifest(val reason: String) : LocalProcessingError
    data class InvalidInput(val reason: String) : LocalProcessingError
    data object EffectUnavailable : LocalProcessingError
    data object NoFacesDetected : LocalProcessingError
    data class NoUsableFace(val reasons: List<String>) : LocalProcessingError
    data class DetectorFailed(val reason: String) : LocalProcessingError
    data class AlignmentFailed(val reason: String) : LocalProcessingError
    data class InferenceFailed(val reason: String) : LocalProcessingError
    data class ProcessingFailed(val reason: String) : LocalProcessingError
    data object OutOfMemory : LocalProcessingError
    data class ResultMissing(val resultId: String) : LocalProcessingError
}

sealed interface LocalProcessingResult<out T> {
    data class Success<T>(val value: T) : LocalProcessingResult<T>
    data class Failure(val error: LocalProcessingError) : LocalProcessingResult<Nothing>
}

data class PreparedModelBundle(
    val bundleVersion: String,
    val manifestSha256: String,
    val ghostModelPath: String,
    val detectorModelPath: String,
    val effectManifestJson: String?,
    val effectEmbeddings: ByteArray?,
)

interface ModelRepository {
    suspend fun prepare(): LocalProcessingResult<PreparedModelBundle>
}

class SourceEmbedding(val values: FloatArray) {
    init {
        require(values.size == 512) { "Source embedding must be 512 float32 values" }
    }
}

enum class EffectAvailability {
    PendingResources,
    AvailablePrivate,
    AvailableTestOnly,
    Disabled,
}

data class EffectOption(
    val effect: Effect,
    val availability: EffectAvailability,
    val statusReason: String? = null,
    val isTestOnly: Boolean = false,
    val embeddingCount: Int = 0,
    val provenance: String? = null,
) {
    val isAvailable: Boolean
        get() = availability == EffectAvailability.AvailablePrivate ||
            availability == EffectAvailability.AvailableTestOnly
}

data class EffectCatalogState(
    val options: List<EffectOption>,
    val testFixture: EffectOption? = null,
    val bundleVersion: String? = null,
    val message: String? = null,
) {
    fun find(effectId: String): EffectOption? =
        options.firstOrNull { it.effect.id == effectId }
            ?: testFixture?.takeIf { it.effect.id == effectId }

    fun firstAvailable(): EffectOption? =
        options.firstOrNull { it.isAvailable }
            ?: testFixture?.takeIf { it.isAvailable }
}

data class EffectEmbeddingSet(
    val effectId: String,
    val isTestOnly: Boolean,
    val embeddings: List<SourceEmbedding>,
    val provenance: String? = null,
)

interface EffectRepository {
    suspend fun state(): LocalProcessingResult<EffectCatalogState>
    suspend fun embeddingsFor(effectId: String): LocalProcessingResult<EffectEmbeddingSet>
}

interface FaceDetectionEngine {
    suspend fun detect(image: ArgbImage): LocalProcessingResult<List<DetectedFace>>
}

interface FaceAlignmentEngine {
    fun align(image: ArgbImage, face: DetectedFace): LocalProcessingResult<AlignedFace>
}

interface FaceSwapEngine {
    suspend fun swap(
        aligned: AlignedFace,
        embedding: SourceEmbedding,
    ): LocalProcessingResult<GeneratedFace256>
}

interface FaceBlendEngine {
    fun blend(
        output: ArgbImage,
        aligned: AlignedFace,
        generated: GeneratedFace256,
        config: BlendConfig = BlendConfig(),
    ): LocalProcessingResult<CompositeResult>
}

interface LocalImageCodec {
    suspend fun decodePrepared(
        path: String,
        expectedWidth: Int,
        expectedHeight: Int,
    ): LocalProcessingResult<ArgbImage>

    suspend fun encodeJpeg(image: ArgbImage, quality: Int = 90): LocalProcessingResult<ByteArray>
}

interface ResultStore {
    suspend fun saveJpeg(
        jpegBytes: ByteArray,
        effectId: String,
        width: Int,
        height: Int,
        facesDetected: Int,
        facesSwapped: Int,
        facesRejected: Int,
        rejectionReasons: List<FaceRejectReason>,
        warnings: List<FaceWarning>,
        isTestOnly: Boolean,
    ): LocalProcessingResult<ProcessedPhoto>

    fun delete(resultId: ResultId)
    fun cleanupOrphans()
}

data class ProcessedPhoto(
    val resultId: ResultId,
    val localPath: String,
    val width: Int,
    val height: Int,
    val effectId: String,
    val facesDetected: Int,
    val facesSwapped: Int,
    val facesRejected: Int,
    val rejectionReasons: List<FaceRejectReason>,
    val warnings: List<FaceWarning>,
    val isTestOnly: Boolean,
)

interface LocalPhotoProcessor {
    suspend fun process(
        photo: PreparedPhoto,
        effectId: String,
        onProgress: (PipelineStage) -> Unit = {},
    ): LocalProcessingResult<ProcessedPhoto>
}

interface ResultExporter {
    suspend fun exportToGallery(photo: ProcessedPhoto): LocalProcessingResult<String>
}
