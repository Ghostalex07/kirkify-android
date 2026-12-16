package com.ghostalex07.kirkify.presentation.casting

import com.ghostalex07.kirkify.domain.model.Effect
import com.ghostalex07.kirkify.domain.model.EffectCatalog
import com.ghostalex07.kirkify.domain.model.PhotoDraft
import com.ghostalex07.kirkify.domain.model.ProcessingState
import com.ghostalex07.kirkify.domain.photo.CameraCaptureStore
import com.ghostalex07.kirkify.domain.photo.CameraCaptureTarget
import com.ghostalex07.kirkify.domain.photo.PhotoPreparationError
import com.ghostalex07.kirkify.domain.photo.PhotoPreparationOutcome
import com.ghostalex07.kirkify.domain.photo.PhotoPreparer
import com.ghostalex07.kirkify.domain.photo.PhotoSelectionError
import com.ghostalex07.kirkify.domain.photo.PreparedPhoto
import com.ghostalex07.kirkify.domain.processing.EffectAvailability
import com.ghostalex07.kirkify.domain.processing.EffectCatalogState
import com.ghostalex07.kirkify.domain.processing.EffectEmbeddingSet
import com.ghostalex07.kirkify.domain.processing.EffectOption
import com.ghostalex07.kirkify.domain.processing.EffectRepository
import com.ghostalex07.kirkify.domain.processing.FaceRejectReason
import com.ghostalex07.kirkify.domain.processing.FaceWarning
import com.ghostalex07.kirkify.domain.processing.LocalPhotoProcessor
import com.ghostalex07.kirkify.domain.processing.LocalProcessingError
import com.ghostalex07.kirkify.domain.processing.LocalProcessingResult
import com.ghostalex07.kirkify.domain.processing.PipelineStage
import com.ghostalex07.kirkify.domain.processing.ProcessedPhoto
import com.ghostalex07.kirkify.domain.processing.ResultExporter
import com.ghostalex07.kirkify.domain.processing.ResultStore
import com.ghostalex07.kirkify.domain.processing.SourceEmbedding
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CastingViewModelTest {

    private val mainDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun photo(name: String, width: Int = 640, height: Int = 480) = PreparedPhoto(
        draft = PhotoDraft(name, "image/jpeg", 1234L),
        localPath = "/cache/prepared/$name",
        widthPx = width,
        heightPx = height,
    )

    private class FakePreparer : PhotoPreparer {
        var behaviour: suspend (String) -> PhotoPreparationOutcome = {
            PhotoPreparationOutcome.Success(
                PreparedPhoto(PhotoDraft("photo.jpg", "image/jpeg", 1234), "/cache/p.jpg", 640, 480),
            )
        }
        val discarded = mutableListOf<PreparedPhoto>()
        var cleanupOrphansCalled = 0

        override suspend fun prepare(sourceUri: String): PhotoPreparationOutcome = behaviour(sourceUri)

        override fun discard(photo: PreparedPhoto) {
            discarded += photo
        }

        override fun cleanupOrphans() {
            cleanupOrphansCalled += 1
        }
    }

    private class FakeCameraStore : CameraCaptureStore {
        var nextTarget: CameraCaptureTarget? = CameraCaptureTarget(
            uri = "content://com.ghostalex07.kirkify.fileprovider/camera/1",
            path = "/cache/camera/1.jpg",
        )
        val deleted = mutableListOf<CameraCaptureTarget>()
        var cleanupAbandonedCalled = 0

        override fun newCaptureTarget(): CameraCaptureTarget? = nextTarget

        override fun delete(target: CameraCaptureTarget) {
            deleted += target
        }

        override fun cleanupAbandoned() {
            cleanupAbandonedCalled += 1
        }
    }

    private fun availableEffectState(): EffectCatalogState {
        val options = EffectCatalog.all.map { effect ->
            EffectOption(
                effect = effect,
                availability = EffectAvailability.AvailablePrivate,
                statusReason = null,
                isTestOnly = false,
                embeddingCount = 1,
                provenance = "test fixture only",
            )
        }
        return EffectCatalogState(options = options, testFixture = null, bundleVersion = "test")
    }

    private class FakeEffectRepository(
        var stateResult: LocalProcessingResult<EffectCatalogState> = LocalProcessingResult.Success(
            EffectCatalogState(
                options = EffectCatalog.all.map { effect ->
                    EffectOption(
                        effect = effect,
                        availability = EffectAvailability.AvailablePrivate,
                        isTestOnly = false,
                        embeddingCount = 1,
                    )
                },
            ),
        ),
    ) : EffectRepository {
        var embeddingsResult: LocalProcessingResult<EffectEmbeddingSet> = LocalProcessingResult.Success(
            EffectEmbeddingSet("kirk", false, listOf(SourceEmbedding(FloatArray(512)))),
        )
        override suspend fun state(): LocalProcessingResult<EffectCatalogState> = stateResult
        override suspend fun embeddingsFor(effectId: String): LocalProcessingResult<EffectEmbeddingSet> {
            val current = embeddingsResult
            return if (current is LocalProcessingResult.Success) {
                LocalProcessingResult.Success(current.value.copy(effectId = effectId))
            } else current
        }
    }

    private class FakeLocalPhotoProcessor(
        var behaviour: suspend (PreparedPhoto, String, (PipelineStage) -> Unit) -> LocalProcessingResult<ProcessedPhoto> =
            { _, effectId, onProgress ->
                onProgress(PipelineStage.Detecting)
                LocalProcessingResult.Success(
                    ProcessedPhoto(
                        resultId = com.ghostalex07.kirkify.domain.model.ResultId("res-1"),
                        localPath = "/tmp/res-1.jpg",
                        width = 640,
                        height = 480,
                        effectId = effectId,
                        facesDetected = 1,
                        facesSwapped = 1,
                        facesRejected = 0,
                        rejectionReasons = emptyList(),
                        warnings = emptyList(),
                        isTestOnly = effectId.startsWith("test_"),
                    ),
                )
            },
    ) : LocalPhotoProcessor {
        var calls = 0
        override suspend fun process(
            photo: PreparedPhoto,
            effectId: String,
            onProgress: (PipelineStage) -> Unit,
        ): LocalProcessingResult<ProcessedPhoto> {
            calls++
            return behaviour(photo, effectId, onProgress)
        }
    }

    private class FakeResultStore : ResultStore {
        val deleted = mutableListOf<com.ghostalex07.kirkify.domain.model.ResultId>()
        var cleanupOrphansCalled = 0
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
        ): LocalProcessingResult<ProcessedPhoto> = LocalProcessingResult.Success(
            ProcessedPhoto(
                com.ghostalex07.kirkify.domain.model.ResultId("res-saved"),
                "/tmp/saved.jpg", width, height, effectId,
                facesDetected, facesSwapped, facesRejected,
                rejectionReasons, warnings, isTestOnly,
            ),
        )
        override fun delete(resultId: com.ghostalex07.kirkify.domain.model.ResultId) { deleted += resultId }
        override fun cleanupOrphans() { cleanupOrphansCalled++ }
    }

    private class FakeResultExporter : ResultExporter {
        var result: LocalProcessingResult<String> = LocalProcessingResult.Success("Pictures/Kirkify/test.jpg")
        var calls = 0
        override suspend fun exportToGallery(photo: ProcessedPhoto): LocalProcessingResult<String> {
            calls++
            return result
        }
    }

    private fun createVm(
        preparer: PhotoPreparer,
        camera: CameraCaptureStore,
        effectRepository: EffectRepository = FakeEffectRepository(),
        processor: LocalPhotoProcessor = FakeLocalPhotoProcessor(),
        store: ResultStore = FakeResultStore(),
        exporter: ResultExporter = FakeResultExporter(),
    ) = CastingViewModel(preparer, camera, effectRepository, processor, store, exporter)

    private fun viewModel(): Pair<CastingViewModel, FakePreparer> {
        val preparer = FakePreparer()
        val vm = createVm(preparer, FakeCameraStore())
        return vm to preparer
    }

    @Test
    fun `initial state is idle and cleans orphan files on creation`() = runTest(mainDispatcher.scheduler) {
        val camera = FakeCameraStore()
        val preparer = FakePreparer()
        val vm = createVm(preparer, camera)
        val state = vm.uiState.value
        assertEquals("kirk", state.selectedEffect.id)
        assertSame(ProcessingState.Idle, state.processingState)
        assertSame(PhotoPickerState.Idle, state.pickerState)
        assertEquals(1, preparer.cleanupOrphansCalled)
        assertEquals(1, camera.cleanupAbandonedCalled)
    }

    @Test
    fun `every catalog effect can be selected when resources are available`() = runTest(mainDispatcher.scheduler) {
        val (vm, _) = viewModel()
        advanceUntilIdle()
        EffectCatalog.all.forEach { effect ->
            vm.onEffectSelected(effect)
            assertEquals(effect, vm.uiState.value.selectedEffect)
        }
        assertSame(ProcessingState.Idle, vm.uiState.value.processingState)
    }

    @Test
    fun `selection canonicalises the catalog entry and ignores unknown ids`() = runTest(mainDispatcher.scheduler) {
        val (vm, _) = viewModel()
        advanceUntilIdle()
        vm.onEffectSelected(
            Effect(id = "yamal", displayName = "Forged", monogram = "?", tagline = "x"),
        )
        assertEquals("Lamine Yamal", vm.uiState.value.selectedEffect.displayName)
        vm.onEffectSelected(Effect("not-official", "Unknown", "U", "nope"))
        assertEquals("yamal", vm.uiState.value.selectedEffect.id)
    }

    @Test
    fun `choose photo and gallery launch the photo picker and await it`() = runTest(mainDispatcher.scheduler) {
        val (vm, _) = viewModel()
        val effect = async { vm.effects.first() }
        vm.onChoosePhoto()
        advanceUntilIdle()
        assertEquals(CastingEffect.LaunchGallery, effect.await())
        assertEquals(PhotoPickerState.Awaiting(PhotoSource.Gallery), vm.uiState.value.pickerState)

        vm.onGallery()
        advanceUntilIdle()
        assertEquals(PhotoPickerState.Awaiting(PhotoSource.Gallery), vm.uiState.value.pickerState)
    }

    @Test
    fun `gallery launch failure is a typed selection error`() = runTest(mainDispatcher.scheduler) {
        val (vm, _) = viewModel()
        val effect = async { vm.effects.first() }
        vm.onGallery()
        advanceUntilIdle()
        effect.await()
        vm.onGalleryLaunchFailed()
        assertEquals(
            PhotoPickerState.Failed(PhotoSource.Gallery, PhotoSelectionError.PickerUnavailable),
            vm.uiState.value.pickerState,
        )
        assertSame(ProcessingState.Idle, vm.uiState.value.processingState)
    }

    @Test
    fun `gallery cancel leaves the initial state idle and marks cancellation`() = runTest(mainDispatcher.scheduler) {
        val (vm, _) = viewModel()
        vm.onGallery()
        vm.onGalleryResult(null)
        assertEquals(PhotoPickerState.Cancelled(PhotoSource.Gallery), vm.uiState.value.pickerState)
        assertSame(ProcessingState.Idle, vm.uiState.value.processingState)
    }

    @Test
    fun `gallery selection prepares shows preview and discards on replacement`() = runTest(mainDispatcher.scheduler) {
        val (vm, preparer) = viewModel()
        val first = photo("first.jpg")
        preparer.behaviour = { PhotoPreparationOutcome.Success(first) }

        vm.onGallery()
        vm.onGalleryResult("content://gallery/1")
        assertEquals(
            ProcessingState.PreparingImage("Gallery photo"),
            vm.uiState.value.processingState,
        )
        advanceUntilIdle()
        assertEquals(PhotoPickerState.Idle, vm.uiState.value.pickerState)
        assertEquals(ProcessingState.Preview(first), vm.uiState.value.processingState)

        val second = photo("second.jpg")
        preparer.behaviour = { PhotoPreparationOutcome.Success(second) }
        vm.onGallery()
        vm.onGalleryResult("content://gallery/2")
        assertEquals(listOf(first), preparer.discarded)
        advanceUntilIdle()
        assertEquals(ProcessingState.Preview(second), vm.uiState.value.processingState)
    }

    @Test
    fun `cancelling the picker keeps the existing preview`() = runTest(mainDispatcher.scheduler) {
        val (vm, preparer) = viewModel()
        val first = photo("first.jpg")
        preparer.behaviour = { PhotoPreparationOutcome.Success(first) }
        vm.onGalleryResult("content://gallery/1")
        advanceUntilIdle()

        vm.onGallery()
        assertEquals(PhotoPickerState.Awaiting(PhotoSource.Gallery), vm.uiState.value.pickerState)
        vm.onGalleryResult(null)
        assertEquals(PhotoPickerState.Cancelled(PhotoSource.Gallery), vm.uiState.value.pickerState)
        assertEquals(ProcessingState.Preview(first), vm.uiState.value.processingState)
        assertTrue(preparer.discarded.isEmpty())
    }

    @Test
    fun `preparation failure maps to typed error state`() = runTest(mainDispatcher.scheduler) {
        val (vm, preparer) = viewModel()
        preparer.behaviour = {
            PhotoPreparationOutcome.Failure(PhotoPreparationError.CannotFitSizeLimit)
        }
        vm.onGalleryResult("content://gallery/1")
        advanceUntilIdle()
        val state = vm.uiState.value.processingState
        assertTrue(state is ProcessingState.Error)
        state as ProcessingState.Error
        assertEquals(PhotoPreparationError.CannotFitSizeLimit, state.preparationError)
        assertFalse(state.retryable)
    }

    @Test
    fun `unexpected preparer exception maps to typed invalid image instead of crashing`() =
        runTest(mainDispatcher.scheduler) {
            val (vm, preparer) = viewModel()
            preparer.behaviour = { throw IllegalStateException("boom") }
            vm.onGalleryResult("content://gallery/1")
            advanceUntilIdle()
            val state = vm.uiState.value.processingState as ProcessingState.Error
            assertEquals(PhotoPreparationError.InvalidImage, state.preparationError)
        }

    @Test
    fun `older preparation completing after a newer selection cannot overwrite it`() =
        runTest(mainDispatcher.scheduler) {
            val (vm, preparer) = viewModel()
            val oldGate = CompletableDeferred<Unit>()
            val newGate = CompletableDeferred<Unit>()
            val oldPhoto = photo("old.jpg")
            val newPhoto = photo("new.jpg")
            preparer.behaviour = { uri ->
                if (uri.endsWith("/old")) {
                    try {
                        oldGate.await()
                    } catch (_: CancellationException) {
                        // Misbehaving preparer ignores cancel and still returns.
                    }
                    PhotoPreparationOutcome.Success(oldPhoto)
                } else {
                    newGate.await()
                    PhotoPreparationOutcome.Success(newPhoto)
                }
            }

            vm.onGalleryResult("content://gallery/old")
            advanceUntilIdle()
            vm.onGalleryResult("content://gallery/new")
            advanceUntilIdle()

            newGate.complete(Unit)
            advanceUntilIdle()
            assertEquals(ProcessingState.Preview(newPhoto), vm.uiState.value.processingState)

            oldGate.complete(Unit)
            advanceUntilIdle()
            assertEquals(ProcessingState.Preview(newPhoto), vm.uiState.value.processingState)
            assertEquals(listOf(oldPhoto), preparer.discarded)
        }

    @Test
    fun `starting a new selection cancels an active preparation`() = runTest(mainDispatcher.scheduler) {
        val (vm, preparer) = viewModel()
        val gate = CompletableDeferred<Unit>()
        var calls = 0
        preparer.behaviour = {
            calls += 1
            if (calls == 1) {
                gate.await()
                PhotoPreparationOutcome.Success(photo("first.jpg"))
            } else {
                PhotoPreparationOutcome.Success(photo("second.jpg"))
            }
        }
        vm.onGalleryResult("content://gallery/1")
        advanceUntilIdle()
        assertEquals(ProcessingState.PreparingImage("Gallery photo"), vm.uiState.value.processingState)

        vm.onGalleryResult("content://gallery/2")
        advanceUntilIdle()
        assertEquals(ProcessingState.Preview(photo("second.jpg")), vm.uiState.value.processingState)
        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(ProcessingState.Preview(photo("second.jpg")), vm.uiState.value.processingState)
    }

    @Test
    fun `camera launch creates target and result prepares then deletes capture`() =
        runTest(mainDispatcher.scheduler) {
            val camera = FakeCameraStore()
            val target = camera.nextTarget!!
            val preparer = FakePreparer()
            val preview = photo("camera.jpg")
            preparer.behaviour = { PhotoPreparationOutcome.Success(preview) }
            val vm = createVm(preparer, camera)

            val effect = async { vm.effects.first() }
            vm.onCamera()
            advanceUntilIdle()
            assertEquals(CastingEffect.LaunchCamera(target.uri), effect.await())
            assertEquals(PhotoPickerState.Awaiting(PhotoSource.Camera), vm.uiState.value.pickerState)

            vm.onCameraResult(true)
            assertEquals(ProcessingState.PreparingImage("Camera photo"), vm.uiState.value.processingState)
            advanceUntilIdle()
            assertEquals(ProcessingState.Preview(preview), vm.uiState.value.processingState)
            assertEquals(listOf(target), camera.deleted)
        }

    @Test
    fun `camera cancel deletes capture and keeps prior preview`() = runTest(mainDispatcher.scheduler) {
        val camera = FakeCameraStore()
        val preparer = FakePreparer()
        val preview = photo("gallery.jpg")
        preparer.behaviour = { PhotoPreparationOutcome.Success(preview) }
        val vm = createVm(preparer, camera)
        vm.onGalleryResult("content://gallery/1")
        advanceUntilIdle()

        vm.onCamera()
        val target = camera.nextTarget!!
        vm.onCameraResult(false)
        assertEquals(listOf(target), camera.deleted)
        assertEquals(PhotoPickerState.Cancelled(PhotoSource.Camera), vm.uiState.value.pickerState)
        assertEquals(ProcessingState.Preview(preview), vm.uiState.value.processingState)
        assertTrue(preparer.discarded.isEmpty())
    }

    @Test
    fun `camera launch failure deletes capture and reports typed error`() =
        runTest(mainDispatcher.scheduler) {
            val camera = FakeCameraStore()
            val preparer = FakePreparer()
            val vm = createVm(preparer, camera)
            vm.onCamera()
            val target = camera.nextTarget!!
            vm.onCameraLaunchFailed()
            assertEquals(listOf(target), camera.deleted)
            assertEquals(
                PhotoPickerState.Failed(PhotoSource.Camera, PhotoSelectionError.CameraUnavailable),
                vm.uiState.value.pickerState,
            )
        }

    @Test
    fun `camera storage failure reports typed selection error without launching`() =
        runTest(mainDispatcher.scheduler) {
            val camera = FakeCameraStore().apply { nextTarget = null }
            val preparer = FakePreparer()
            val vm = createVm(preparer, camera)
            vm.onCamera()
            advanceUntilIdle()
            assertEquals(
                PhotoPickerState.Failed(
                    PhotoSource.Camera,
                    PhotoSelectionError.CaptureStorageUnavailable,
                ),
                vm.uiState.value.pickerState,
            )
        }

    @Test
    fun `pending effect options are disabled and not selectable`() = runTest(mainDispatcher.scheduler) {
        val state = EffectCatalogState(
            options = EffectCatalog.all.map {
                EffectOption(it, EffectAvailability.PendingResources, "pending", false, 0)
            },
        )
        val preparer = FakePreparer()
        val vm = createVm(preparer, FakeCameraStore(), FakeEffectRepository(LocalProcessingResult.Success(state)))
        advanceUntilIdle()
        vm.onEffectSelected(Effect("kirk", "Kirk", "K", "x"))
        assertEquals("kirk", vm.uiState.value.selectedEffect.id)
        assertFalse(vm.uiState.value.canProcessSelected)
    }

    @Test
    fun `test-only fixture is auto-selected separately and processes through real progress`() =
        runTest(mainDispatcher.scheduler) {
            val fixture = EffectOption(
                effect = Effect("test_only_fixture", "Test fixture (validation only)", "T", "test"),
                availability = EffectAvailability.AvailableTestOnly,
                isTestOnly = true,
                embeddingCount = 1,
                provenance = "Authorized NASA public-domain test fixture",
            )
            val state = EffectCatalogState(
                options = EffectCatalog.all.map {
                    EffectOption(it, EffectAvailability.PendingResources, "pending", false, 0)
                },
                testFixture = fixture,
            )
            val processor = FakeLocalPhotoProcessor()
            val preparer = FakePreparer()
            val store = FakeResultStore()
            val vm = createVm(
                preparer, FakeCameraStore(),
                FakeEffectRepository(LocalProcessingResult.Success(state)),
                processor, store, FakeResultExporter(),
            )
            advanceUntilIdle()
            assertEquals("test_only_fixture", vm.uiState.value.selectedEffect.id)
            assertTrue(vm.uiState.value.canProcessSelected)
            vm.onGalleryResult("content://gallery/1")
            advanceUntilIdle()
            assertTrue(vm.uiState.value.processingState is ProcessingState.Preview)
            vm.onStartProcessing()
            advanceUntilIdle()
            val completed = vm.uiState.value.processingState
            assertTrue("Expected Completed but was $completed", completed is ProcessingState.Completed)
            assertEquals(1, processor.calls)
            assertEquals("test_only_fixture", (completed as ProcessingState.Completed).result.effectId)
            assertTrue((completed.result.isTestOnly))
        }

    @Test
    fun `starting processing from preview requires an available effect`() = runTest(mainDispatcher.scheduler) {
        val pending = EffectCatalogState(
            options = EffectCatalog.all.map {
                EffectOption(it, EffectAvailability.PendingResources, "pending", false, 0)
            },
        )
        val processor = FakeLocalPhotoProcessor()
        val preparer = FakePreparer()
        val vm = createVm(
            preparer, FakeCameraStore(),
            FakeEffectRepository(LocalProcessingResult.Success(pending)),
            processor,
        )
        advanceUntilIdle()
        vm.onGalleryResult("content://gallery/1")
        advanceUntilIdle()
        vm.onStartProcessing()
        advanceUntilIdle()
        assertEquals(0, processor.calls)
        val state = vm.uiState.value.processingState
        assertTrue(state is ProcessingState.LocalError)
        assertEquals(
            LocalProcessingError.EffectUnavailable,
            (state as ProcessingState.LocalError).error,
        )
    }

    @Test
    fun `local processing failure maps to typed LocalError and retry works`() = runTest(mainDispatcher.scheduler) {
        val processor = FakeLocalPhotoProcessor(behaviour = { _, _, _ ->
            LocalProcessingResult.Failure(LocalProcessingError.NoFacesDetected)
        })
        val vm = createVm(FakePreparer(), FakeCameraStore(), processor = processor)
        advanceUntilIdle()
        vm.onGalleryResult("content://gallery/1")
        advanceUntilIdle()
        vm.onStartProcessing()
        advanceUntilIdle()
        val error = vm.uiState.value.processingState as ProcessingState.LocalError
        assertEquals(LocalProcessingError.NoFacesDetected, error.error)

        processor.behaviour = { _, effectId, onProgress ->
            onProgress(PipelineStage.Saving)
            LocalProcessingResult.Success(
                ProcessedPhoto(
                    com.ghostalex07.kirkify.domain.model.ResultId("res-2"),
                    "/tmp/res-2.jpg", 640, 480, effectId, 1, 1, 0, emptyList(), emptyList(), false,
                ),
            )
        }
        vm.onStartProcessing()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.processingState is ProcessingState.Completed)
    }

    @Test
    fun `cancelling processing returns to preview and late result is deleted`() = runTest(mainDispatcher.scheduler) {
        val gate = CompletableDeferred<Unit>()
        val started = CompletableDeferred<Unit>()
        val lateResult = ProcessedPhoto(
            com.ghostalex07.kirkify.domain.model.ResultId("late"),
            "/tmp/late.jpg", 640, 480, "kirk", 1, 1, 0, emptyList(), emptyList(), false,
        )
        val processor = FakeLocalPhotoProcessor(behaviour = { _, _, _ ->
            started.complete(Unit)
            try {
                gate.await()
            } catch (_: CancellationException) {
                // Misbehaving processor ignores cancellation and returns a late result.
            }
            LocalProcessingResult.Success(lateResult)
        })
        val store = FakeResultStore()
        val vm = createVm(FakePreparer(), FakeCameraStore(), processor = processor, store = store)
        advanceUntilIdle()
        vm.onGalleryResult("content://gallery/1")
        advanceUntilIdle()
        vm.onStartProcessing()
        advanceUntilIdle()
        started.await()
        assertTrue(vm.uiState.value.processingState is ProcessingState.LocalProcessing)
        vm.onCancelProcessing()
        assertTrue(vm.uiState.value.processingState is ProcessingState.Preview)
        gate.complete(Unit)
        advanceUntilIdle()
        // The cancelled job must not overwrite Preview; its late result is deleted.
        assertTrue(vm.uiState.value.processingState is ProcessingState.Preview)
        assertTrue(store.deleted.any { it.value == "late" })
    }

    @Test
    fun `save result updates save state on success and typed failure`() = runTest(mainDispatcher.scheduler) {
        val processor = FakeLocalPhotoProcessor()
        val exporter = FakeResultExporter()
        val vm = createVm(FakePreparer(), FakeCameraStore(), processor = processor, exporter = exporter)
        advanceUntilIdle()
        vm.onGalleryResult("content://gallery/1")
        advanceUntilIdle()
        vm.onStartProcessing()
        advanceUntilIdle()
        vm.onSaveResult()
        advanceUntilIdle()
        val saved = vm.uiState.value.resultSaveState
        assertTrue(saved is ResultSaveState.Saved)
        assertEquals("Pictures/Kirkify/test.jpg", (saved as ResultSaveState.Saved).location)

        exporter.result = LocalProcessingResult.Failure(LocalProcessingError.StorageFailure("disk"))
        vm.onSaveResult()
        advanceUntilIdle()
        val failed = vm.uiState.value.resultSaveState
        assertTrue(failed is ResultSaveState.Failed)
        assertEquals(LocalProcessingError.StorageFailure("disk"), (failed as ResultSaveState.Failed).error)
    }

    @Test
    fun `changing effect after completion discards stale result and returns to preview`() =
        runTest(mainDispatcher.scheduler) {
            val store = FakeResultStore()
            val vm = createVm(FakePreparer(), FakeCameraStore(), store = store)
            advanceUntilIdle()
            vm.onGalleryResult("content://gallery/1")
            advanceUntilIdle()
            vm.onStartProcessing()
            advanceUntilIdle()
            assertTrue(vm.uiState.value.processingState is ProcessingState.Completed)

            val beast = EffectCatalog.require("beast")
            vm.onEffectSelected(beast)

            assertEquals(beast, vm.uiState.value.selectedEffect)
            assertTrue(vm.uiState.value.processingState is ProcessingState.Preview)
            assertTrue(store.deleted.any { it.value == "res-1" })
            assertSame(ResultSaveState.Idle, vm.uiState.value.resultSaveState)
        }

    @Test
    fun `changing effect after local error returns to preview with the new casting`() =
        runTest(mainDispatcher.scheduler) {
            val processor = FakeLocalPhotoProcessor(
                behaviour = { _, _, _ ->
                    LocalProcessingResult.Failure(LocalProcessingError.NoFacesDetected)
                },
            )
            val vm = createVm(FakePreparer(), FakeCameraStore(), processor = processor)
            advanceUntilIdle()
            vm.onGalleryResult("content://gallery/1")
            advanceUntilIdle()
            vm.onStartProcessing()
            advanceUntilIdle()
            assertTrue(vm.uiState.value.processingState is ProcessingState.LocalError)

            val rosalia = EffectCatalog.require("rosalia")
            vm.onEffectSelected(rosalia)

            assertEquals(rosalia, vm.uiState.value.selectedEffect)
            assertTrue(vm.uiState.value.processingState is ProcessingState.Preview)
            assertSame(ResultSaveState.Idle, vm.uiState.value.resultSaveState)
        }
}
