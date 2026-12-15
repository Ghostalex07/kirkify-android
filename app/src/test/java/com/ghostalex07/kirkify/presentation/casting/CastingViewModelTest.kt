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

    private fun viewModel(): Pair<CastingViewModel, FakePreparer> {
        val preparer = FakePreparer()
        val vm = CastingViewModel(preparer, FakeCameraStore())
        return vm to preparer
    }

    @Test
    fun `initial state is idle and cleans orphan files on creation`() = runTest(mainDispatcher.scheduler) {
        val camera = FakeCameraStore()
        val preparer = FakePreparer()
        val vm = CastingViewModel(preparer, camera)
        val state = vm.uiState.value
        assertEquals("kirk", state.selectedEffect.id)
        assertSame(ProcessingState.Idle, state.processingState)
        assertSame(PhotoPickerState.Idle, state.pickerState)
        assertEquals(1, preparer.cleanupOrphansCalled)
        assertEquals(1, camera.cleanupAbandonedCalled)
    }

    @Test
    fun `every catalog effect can be selected`() {
        val (vm, _) = viewModel()
        EffectCatalog.all.forEach { effect ->
            vm.onEffectSelected(effect)
            assertEquals(effect, vm.uiState.value.selectedEffect)
        }
        assertSame(ProcessingState.Idle, vm.uiState.value.processingState)
    }

    @Test
    fun `selection canonicalises the catalog entry and ignores unknown ids`() {
        val (vm, _) = viewModel()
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
            val vm = CastingViewModel(preparer, camera)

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
        val vm = CastingViewModel(preparer, camera)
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
            val vm = CastingViewModel(preparer, camera)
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
            val vm = CastingViewModel(preparer, camera)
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
}
