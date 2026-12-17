package com.ghostalex07.kirkify.core.processing

import com.ghostalex07.kirkify.domain.model.PhotoDraft
import com.ghostalex07.kirkify.domain.model.ResultId
import com.ghostalex07.kirkify.domain.photo.PreparedPhoto
import com.ghostalex07.kirkify.domain.processing.AffineTransform
import com.ghostalex07.kirkify.domain.processing.AlignedFace
import com.ghostalex07.kirkify.domain.processing.ArgbImage
import com.ghostalex07.kirkify.domain.processing.BlendConfig
import com.ghostalex07.kirkify.domain.processing.CompositeResult
import com.ghostalex07.kirkify.domain.processing.DetectedFace
import com.ghostalex07.kirkify.domain.processing.EffectCatalogState
import com.ghostalex07.kirkify.domain.processing.EffectEmbeddingSet
import com.ghostalex07.kirkify.domain.processing.EffectOption
import com.ghostalex07.kirkify.domain.processing.EffectRepository
import com.ghostalex07.kirkify.domain.processing.FaceAlignmentEngine
import com.ghostalex07.kirkify.domain.processing.FaceBlendEngine
import com.ghostalex07.kirkify.domain.processing.FaceBox
import com.ghostalex07.kirkify.domain.processing.FaceDetectionEngine
import com.ghostalex07.kirkify.domain.processing.FaceRejectReason
import com.ghostalex07.kirkify.domain.processing.FaceSwapEngine
import com.ghostalex07.kirkify.domain.processing.FaceWarning
import com.ghostalex07.kirkify.domain.processing.GeneratedFace256
import com.ghostalex07.kirkify.domain.processing.LocalImageCodec
import com.ghostalex07.kirkify.domain.processing.LocalPoint
import com.ghostalex07.kirkify.domain.processing.LocalProcessingError
import com.ghostalex07.kirkify.domain.processing.LocalProcessingResult
import com.ghostalex07.kirkify.domain.processing.ModelRepository
import com.ghostalex07.kirkify.domain.processing.PipelineStage
import com.ghostalex07.kirkify.domain.processing.PreparedModelBundle
import com.ghostalex07.kirkify.domain.processing.ProcessedPhoto
import com.ghostalex07.kirkify.domain.processing.QualityPolicy
import com.ghostalex07.kirkify.domain.processing.ResultStore
import com.ghostalex07.kirkify.domain.processing.SourceEmbedding
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultLocalPhotoProcessorTest {
    private val modelBundle = PreparedModelBundle(
        bundleVersion = "test",
        manifestSha256 = "0".repeat(64),
        ghostModelPath = "/models/ghost.onnx",
        detectorModelPath = "/models/scrfd.onnx",
        effectManifestJson = "{}",
        effectEmbeddings = ByteArray(0),
    )

    private class FakeModelRepository(
        var result: LocalProcessingResult<PreparedModelBundle> = LocalProcessingResult.Success(
            PreparedModelBundle("test", "0".repeat(64), "/g", "/d", null, null),
        ),
    ) : ModelRepository {
        var calls = 0
        override suspend fun prepare(): LocalProcessingResult<PreparedModelBundle> {
            calls++
            return result
        }
    }

    private class FakeEffectRepository(
        var embeddings: List<SourceEmbedding> = listOf(SourceEmbedding(FloatArray(512) { 0.1f })),
        var fail: LocalProcessingError? = null,
        var isTestOnly: Boolean = false,
    ) : EffectRepository {
        var embeddingCalls = 0
        val requestedEffectIds = ArrayList<String>()
        override suspend fun state(): LocalProcessingResult<EffectCatalogState> =
            LocalProcessingResult.Failure(LocalProcessingError.ModelNotConfigured)
        override suspend fun embeddingsFor(effectId: String): LocalProcessingResult<EffectEmbeddingSet> {
            embeddingCalls++
            requestedEffectIds += effectId
            fail?.let { return LocalProcessingResult.Failure(it) }
            return LocalProcessingResult.Success(EffectEmbeddingSet(effectId, isTestOnly, embeddings))
        }
    }

    private class FakeDetector(
        var faces: List<DetectedFace> = listOf(face(0.9f)),
        var error: LocalProcessingError? = null,
        var onDetect: (suspend () -> Unit)? = null,
    ) : FaceDetectionEngine {
        var calls = 0
        override suspend fun detect(image: ArgbImage): LocalProcessingResult<List<DetectedFace>> {
            calls++
            onDetect?.invoke()
            error?.let { return LocalProcessingResult.Failure(it) }
            return LocalProcessingResult.Success(faces)
        }
    }

    private class FakeAlignment(
        var failureForBox: (FaceBox) -> LocalProcessingError? = { null },
        var templateForBox: (FaceBox) -> Int = { 2 },
    ) : FaceAlignmentEngine {
        val callBoxes = ArrayList<FaceBox>()
        override fun align(image: ArgbImage, face: DetectedFace): LocalProcessingResult<AlignedFace> {
            callBoxes += face.box
            failureForBox(face.box)?.let { return LocalProcessingResult.Failure(it) }
            return LocalProcessingResult.Success(aligned(templateForBox(face.box)))
        }
    }

    private class FakeSwap(
        var failureForTarget: (AlignedFace) -> LocalProcessingError? = { null },
        var failAtCallNumber: Int? = null,
    ) : FaceSwapEngine {
        val calls = ArrayList<Pair<AlignedFace, SourceEmbedding>>()
        override suspend fun swap(
            aligned: AlignedFace,
            embedding: SourceEmbedding,
        ): LocalProcessingResult<GeneratedFace256> {
            calls += aligned to embedding
            if (failAtCallNumber == calls.size) {
                return LocalProcessingResult.Failure(LocalProcessingError.InferenceFailed("test call"))
            }
            failureForTarget(aligned)?.let { return LocalProcessingResult.Failure(it) }
            return LocalProcessingResult.Success(GeneratedFace256(ByteArray(256 * 256 * 3)))
        }
    }

    private class FakeBlend(
        var failureForTarget: (AlignedFace) -> LocalProcessingError? = { null },
    ) : FaceBlendEngine {
        val calls = ArrayList<AlignedFace>()
        override fun blend(
            output: ArgbImage,
            aligned: AlignedFace,
            generated: GeneratedFace256,
            config: BlendConfig,
        ): LocalProcessingResult<CompositeResult> {
            calls += aligned
            failureForTarget(aligned)?.let { return LocalProcessingResult.Failure(it) }
            return LocalProcessingResult.Success(CompositeResult(10, FaceBox(1f, 1f, 10f, 10f), 0.5f))
        }
    }

    private class FakeCodec(
        var decodeError: LocalProcessingError? = null,
        var encodeError: LocalProcessingError? = null,
    ) : LocalImageCodec {
        var encoded = 0
        override suspend fun decodePrepared(
            path: String,
            expectedWidth: Int,
            expectedHeight: Int,
        ): LocalProcessingResult<ArgbImage> {
            decodeError?.let { return LocalProcessingResult.Failure(it) }
            return LocalProcessingResult.Success(ArgbImage(expectedWidth, expectedHeight, IntArray(expectedWidth * expectedHeight)))
        }
        override suspend fun encodeJpeg(image: ArgbImage, quality: Int): LocalProcessingResult<ByteArray> {
            encoded++
            encodeError?.let { return LocalProcessingResult.Failure(it) }
            return LocalProcessingResult.Success(byteArrayOf(1, 2, 3))
        }
    }

    private class FakeStore : ResultStore {
        var calls = 0
        var lastRejections: List<FaceRejectReason> = emptyList()
        var lastWarnings: List<FaceWarning> = emptyList()
        var lastSwapped = -1
        var lastDetected = -1
        var lastTestOnly = false
        override suspend fun saveJpeg(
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
        ): LocalProcessingResult<ProcessedPhoto> {
            calls++
            lastDetected = facesDetected
            lastSwapped = facesSwapped
            lastRejections = rejectionReasons
            lastWarnings = warnings
            lastTestOnly = isTestOnly
            return LocalProcessingResult.Success(
                ProcessedPhoto(
                    ResultId("r-$calls"), "/results/r-$calls.jpg", width, height, effectId,
                    facesDetected, facesSwapped, facesRejected, rejectionReasons, warnings, isTestOnly,
                ),
            )
        }
        override fun delete(resultId: ResultId) = Unit
        override fun cleanupOrphans() = Unit
    }

    private fun photo() = PreparedPhoto(PhotoDraft("p.jpg", "image/jpeg", 100L), "/cache/p.jpg", 64, 64)

    private fun processor(
        modelRepo: FakeModelRepository = FakeModelRepository(),
        effectRepo: FakeEffectRepository = FakeEffectRepository(),
        detector: FakeDetector = FakeDetector(),
        alignment: FakeAlignment = FakeAlignment(),
        swap: FakeSwap = FakeSwap(),
        blend: FakeBlend = FakeBlend(),
        codec: FakeCodec = FakeCodec(),
        store: FakeStore = FakeStore(),
        policy: QualityPolicy = QualityPolicy(),
    ) = DefaultLocalPhotoProcessor(
        modelRepo, effectRepo, detector, alignment, swap, blend, codec, store,
        qualityPolicy = policy,
        processingDispatcher = Dispatchers.Unconfined,
    )

    @Test
    fun `single face happy path runs stages and saves result`() = runBlocking {
        val effects = FakeEffectRepository(isTestOnly = true)
        val store = FakeStore()
        val stages = ArrayList<PipelineStage>()
        val processor = processor(effectRepo = effects, store = store)
        val result = processor.process(photo(), "test_only_fixture") { stages += it }
        assertTrue(result is LocalProcessingResult.Success)
        val out = (result as LocalProcessingResult.Success).value
        assertEquals(1, out.facesDetected)
        assertEquals(1, out.facesSwapped)
        assertEquals(0, out.facesRejected)
        assertTrue(out.isTestOnly)
        assertEquals(1, store.calls)
        assertEquals(1, store.lastSwapped)
        assertEquals(true, store.lastTestOnly)
        assertEquals(
            listOf(
                PipelineStage.LoadingAssets,
                PipelineStage.Detecting,
                PipelineStage.SwappingFace(1, 1),
                PipelineStage.BlendingFace(1, 1),
                PipelineStage.Saving,
            ),
            stages,
        )
    }

    @Test
    fun `average raw embedding is deterministic elementwise mean without renormalization`() {
        val a = SourceEmbedding(FloatArray(512) { 18f })
        val b = SourceEmbedding(FloatArray(512) { 22f })
        val c = SourceEmbedding(FloatArray(512) { 20f })
        val mean = DefaultLocalPhotoProcessor.averageRawEmbedding(listOf(a, b, c))
        assertEquals(20f, mean.values[0], 0f)
        assertEquals(20f, mean.values[511], 0f)
        // Raw scale is preserved (not unit-normalized).
        assertTrue(mean.values.all { it == 20f })
        // Inputs are not mutated.
        assertEquals(18f, a.values[0], 0f)
    }

    @Test
    fun `single source embedding is passed through unchanged`() = runBlocking {
        val embedding = SourceEmbedding(FloatArray(512) { 0.1f })
        val swap = FakeSwap()
        val processor = processor(effectRepo = FakeEffectRepository(embeddings = listOf(embedding)), swap = swap)
        val result = processor.process(photo(), "kirk")
        assertTrue(result is LocalProcessingResult.Success)
        assertEquals(1, swap.calls.size)
        assertTrue(swap.calls[0].second.values.all { it == 0.1f })
    }

    @Test
    fun `multi face processes deterministic score order with one embedding and caps at ten`() = runBlocking {
        val faces = (0 until 12).map { i -> face(0.5f + i * 0.03f, boxX = i * 10f) }
        val detector = FakeDetector(faces = faces.reversed())
        val alignment = FakeAlignment()
        val swap = FakeSwap()
        val store = FakeStore()
        val embeddings = listOf(
            SourceEmbedding(FloatArray(512) { 1f }),
            SourceEmbedding(FloatArray(512) { 2f }),
        )
        val processor = processor(
            effectRepo = FakeEffectRepository(embeddings = embeddings),
            detector = detector,
            alignment = alignment,
            swap = swap,
            store = store,
        )
        val result = processor.process(photo(), "kirk")
        assertTrue(result is LocalProcessingResult.Success)
        val out = (result as LocalProcessingResult.Success).value
        assertEquals(10, out.facesDetected)
        assertEquals(10, out.facesSwapped)
        assertEquals(10, swap.calls.size)
        val scoresProcessed = alignment.callBoxes.map { box -> faces.first { it.box == box }.score }
        assertEquals(scoresProcessed.sortedDescending(), scoresProcessed)
        // Same mean source embedding must be applied to every face.
        assertTrue(swap.calls.all { it.second === swap.calls[0].second })
        assertEquals(1.5f, swap.calls[0].second.values[0], 0f)
        assertTrue(swap.calls[0].second.values.all { it == 1.5f })
    }

    @Test
    fun `strong profile face is rejected while other group faces succeed`() = runBlocking {
        val f0 = face(0.95f, boxX = 0f)
        val f1 = face(0.90f, boxX = 100f)
        val alignment = FakeAlignment(templateForBox = { box -> if (box == f1.box) 4 else 2 })
        val swap = FakeSwap()
        val store = FakeStore()
        val processor = processor(
            detector = FakeDetector(faces = listOf(f0, f1)),
            alignment = alignment,
            swap = swap,
            store = store,
        )
        val result = processor.process(photo(), "kirk")
        assertTrue(result is LocalProcessingResult.Success)
        val out = (result as LocalProcessingResult.Success).value
        assertEquals(2, out.facesDetected)
        assertEquals(1, out.facesSwapped)
        assertEquals(1, out.facesRejected)
        assertEquals(listOf(FaceRejectReason.STRONG_PROFILE), store.lastRejections)
        assertEquals(1, swap.calls.size)
    }

    @Test
    fun `per face swap failure skips that face and continues`() = runBlocking {
        val f0 = face(0.95f, boxX = 0f)
        val f1 = face(0.90f, boxX = 100f)
        val alignment = FakeAlignment()
        val swap = FakeSwap(failAtCallNumber = 1)
        val store = FakeStore()
        val processor = processor(
            detector = FakeDetector(faces = listOf(f0, f1)),
            alignment = alignment,
            swap = swap,
            store = store,
        )
        val result = processor.process(photo(), "kirk")
        assertTrue(result is LocalProcessingResult.Success)
        val out = (result as LocalProcessingResult.Success).value
        assertEquals(1, out.facesSwapped)
        assertEquals(1, out.facesRejected)
        assertEquals(listOf(FaceRejectReason.INFERENCE_FAILED), store.lastRejections)
    }

    @Test
    fun `all faces rejected returns NoUsableFace and does not save`() = runBlocking {
        val store = FakeStore()
        val processor = processor(
            detector = FakeDetector(faces = listOf(face(0.9f))),
            alignment = FakeAlignment(templateForBox = { 0 }),
            store = store,
        )
        val result = processor.process(photo(), "kirk")
        assertTrue(result is LocalProcessingResult.Failure)
        val error = (result as LocalProcessingResult.Failure).error
        assertTrue(error is LocalProcessingError.NoUsableFace)
        assertEquals(listOf("STRONG_PROFILE"), (error as LocalProcessingError.NoUsableFace).reasons)
        assertEquals(0, store.calls)
    }

    @Test
    fun `no faces returns NoFacesDetected`() = runBlocking {
        val result = processor(detector = FakeDetector(faces = emptyList())).process(photo(), "kirk")
        assertEquals(
            LocalProcessingError.NoFacesDetected,
            (result as LocalProcessingResult.Failure).error,
        )
    }

    @Test
    fun `missing models returns ModelNotConfigured before effect or decode`() = runBlocking {
        val modelRepo = FakeModelRepository(result = LocalProcessingResult.Failure(LocalProcessingError.ModelNotConfigured))
        val effects = FakeEffectRepository()
        val codec = FakeCodec()
        val result = processor(modelRepo = modelRepo, effectRepo = effects, codec = codec).process(photo(), "kirk")
        assertEquals(
            LocalProcessingError.ModelNotConfigured,
            (result as LocalProcessingResult.Failure).error,
        )
        assertEquals(0, effects.embeddingCalls)
        assertEquals(0, codec.encoded)
    }

    @Test
    fun `unavailable effect returns EffectUnavailable`() = runBlocking {
        val effects = FakeEffectRepository(fail = LocalProcessingError.EffectUnavailable)
        val result = processor(effectRepo = effects).process(photo(), "beast")
        assertEquals(
            LocalProcessingError.EffectUnavailable,
            (result as LocalProcessingResult.Failure).error,
        )
        assertEquals(listOf("beast"), effects.requestedEffectIds)
        assertEquals(1, effects.embeddingCalls)
    }

    @Test
    fun `fatal swap error aborts job without saving`() = runBlocking {
        val store = FakeStore()
        val result = processor(
            swap = FakeSwap(failureForTarget = { LocalProcessingError.SessionClosed }),
            store = store,
        ).process(photo(), "kirk")
        assertEquals(
            LocalProcessingError.SessionClosed,
            (result as LocalProcessingResult.Failure).error,
        )
        assertEquals(0, store.calls)
    }

    @Test
    fun `out of memory from stage maps to OutOfMemory`() = runBlocking {
        val detector = FakeDetector(onDetect = { throw OutOfMemoryError("test") })
        val result = processor(detector = detector).process(photo(), "kirk")
        assertEquals(
            LocalProcessingError.OutOfMemory,
            (result as LocalProcessingResult.Failure).error,
        )
    }

    @Test
    fun `cancellation propagates and does not save a result`() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val gate = CompletableDeferred<Unit>()
        val detector = FakeDetector(onDetect = {
            started.complete(Unit)
            gate.await()
        })
        val store = FakeStore()
        val processor = processor(detector = detector, store = store)
        var cancelled = false
        val job = launch(Dispatchers.Default) {
            try {
                processor.process(photo(), "kirk")
            } catch (e: CancellationException) {
                cancelled = true
                throw e
            }
        }
        started.await()
        job.cancelAndJoin()
        assertTrue(cancelled)
        assertEquals(0, store.calls)
    }

    private companion object {
        fun face(score: Float, boxX: Float = 40f): DetectedFace = DetectedFace(
            box = FaceBox(boxX, 40f, boxX + 100f, 140f),
            score = score,
            landmarks = listOf(
                LocalPoint(boxX + 20f, 70f), LocalPoint(boxX + 70f, 70f),
                LocalPoint(boxX + 45f, 90f), LocalPoint(boxX + 25f, 115f),
                LocalPoint(boxX + 65f, 115f),
            ),
        )

        fun aligned(templateIndex: Int): AlignedFace = AlignedFace(
            crop224Rgb = ByteArray(224 * 224 * 3),
            target256Rgb = ByteArray(256 * 256 * 3),
            forwardM = AffineTransform.IDENTITY,
            inverseM = AffineTransform.IDENTITY,
            templateIndex = templateIndex,
            mappedLandmarks = listOf(
                LocalPoint(70f, 80f), LocalPoint(130f, 80f), LocalPoint(100f, 110f),
                LocalPoint(75f, 140f), LocalPoint(125f, 140f),
            ),
            mappedBox = FaceBox(40f, 40f, 160f, 170f),
            insideImageFraction = 1f,
            blackBorderFraction = 0f,
            eyeDistancePx = 60f,
            yawProxy = 0f,
            alignmentErrorSum = 5f,
        )
    }
}
