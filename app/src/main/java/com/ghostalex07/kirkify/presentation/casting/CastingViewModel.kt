package com.ghostalex07.kirkify.presentation.casting

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ghostalex07.kirkify.domain.model.Effect
import com.ghostalex07.kirkify.domain.model.EffectCatalog
import com.ghostalex07.kirkify.domain.model.ProcessingState
import com.ghostalex07.kirkify.domain.photo.CameraCaptureStore
import com.ghostalex07.kirkify.domain.photo.CameraCaptureTarget
import com.ghostalex07.kirkify.domain.photo.PhotoPreparationError
import com.ghostalex07.kirkify.domain.photo.PhotoPreparationOutcome
import com.ghostalex07.kirkify.domain.photo.PhotoPreparer
import com.ghostalex07.kirkify.domain.photo.PhotoSelectionError
import com.ghostalex07.kirkify.domain.photo.PreparedPhoto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class PhotoSource {
    Gallery,
    Camera,
}

/** UI-only interaction state around the system picker or camera intent. */
sealed interface PhotoPickerState {
    data object Idle : PhotoPickerState
    data class Awaiting(val source: PhotoSource) : PhotoPickerState
    data class Cancelled(val source: PhotoSource) : PhotoPickerState
    data class Failed(
        val source: PhotoSource,
        val error: PhotoSelectionError,
    ) : PhotoPickerState
}

sealed interface CastingEffect {
    data object LaunchGallery : CastingEffect
    data class LaunchCamera(val uri: String) : CastingEffect
}

data class CastingUiState(
    val selectedEffect: Effect = EffectCatalog.default,
    /** Phase 3 reaches Idle, PreparingImage, Preview and preparation Error only. */
    val processingState: ProcessingState = ProcessingState.Idle,
    val pickerState: PhotoPickerState = PhotoPickerState.Idle,
)

class CastingViewModel(
    private val photoPreparer: PhotoPreparer,
    private val cameraCaptureStore: CameraCaptureStore,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CastingUiState())
    val uiState = _uiState.asStateFlow()

    private val _effects = Channel<CastingEffect>(capacity = Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private var prepareJob: Job? = null
    private var generation = 0L
    private var currentPhoto: PreparedPhoto? = null
    private var pendingCamera: CameraCaptureTarget? = null

    init {
        // A new ViewModel instance means a fresh UI (including after process
        // death): earlier prepared files and old camera captures are orphans.
        photoPreparer.cleanupOrphans()
        cameraCaptureStore.cleanupAbandoned()
    }

    fun onEffectSelected(effect: Effect) {
        val canonical = EffectCatalog.find(effect.id) ?: return
        _uiState.update { it.copy(selectedEffect = canonical) }
    }

    fun onChoosePhoto() = openGallery()

    fun onGallery() = openGallery()

    private fun openGallery() {
        if (_uiState.value.pickerState is PhotoPickerState.Awaiting) return
        cancelActivePreparationIfPreparing()
        _uiState.update { it.copy(pickerState = PhotoPickerState.Awaiting(PhotoSource.Gallery)) }
        _effects.trySend(CastingEffect.LaunchGallery)
    }

    fun onGalleryLaunchFailed() {
        val picker = _uiState.value.pickerState
        if (picker !is PhotoPickerState.Awaiting || picker.source != PhotoSource.Gallery) return
        _uiState.update {
            it.copy(
                pickerState = PhotoPickerState.Failed(
                    PhotoSource.Gallery,
                    PhotoSelectionError.PickerUnavailable,
                ),
            )
        }
    }

    fun onGalleryResult(uri: String?) {
        if (uri == null) {
            _uiState.update { it.copy(pickerState = PhotoPickerState.Cancelled(PhotoSource.Gallery)) }
            return
        }
        startPreparation(uri, PhotoSource.Gallery, cameraTarget = null)
    }

    fun onCamera() {
        if (_uiState.value.pickerState is PhotoPickerState.Awaiting) return
        if (pendingCamera != null) return
        cancelActivePreparationIfPreparing()

        val target = cameraCaptureStore.newCaptureTarget()
        if (target == null) {
            _uiState.update {
                it.copy(
                    pickerState = PhotoPickerState.Failed(
                        PhotoSource.Camera,
                        PhotoSelectionError.CaptureStorageUnavailable,
                    ),
                )
            }
            return
        }
        pendingCamera = target
        _uiState.update { it.copy(pickerState = PhotoPickerState.Awaiting(PhotoSource.Camera)) }
        _effects.trySend(CastingEffect.LaunchCamera(target.uri))
    }

    fun onCameraLaunchFailed() {
        val target = pendingCamera
        pendingCamera = null
        if (target != null) cameraCaptureStore.delete(target)
        _uiState.update {
            it.copy(
                pickerState = PhotoPickerState.Failed(
                    PhotoSource.Camera,
                    PhotoSelectionError.CameraUnavailable,
                ),
            )
        }
    }

    fun onCameraResult(success: Boolean) {
        val target = pendingCamera
        pendingCamera = null
        if (target == null) {
            // Result delivered after process death/recreation without a live
            // capture target: never pretend a file exists; orphan cleanup
            // removes the abandoned file later.
            _uiState.update { it.copy(pickerState = PhotoPickerState.Cancelled(PhotoSource.Camera)) }
            return
        }
        if (!success) {
            cameraCaptureStore.delete(target)
            _uiState.update { it.copy(pickerState = PhotoPickerState.Cancelled(PhotoSource.Camera)) }
            return
        }
        startPreparation(target.uri, PhotoSource.Camera, cameraTarget = target)
    }

    private fun cancelActivePreparationIfPreparing() {
        if (_uiState.value.processingState !is ProcessingState.PreparingImage) return
        generation += 1
        prepareJob?.cancel()
        prepareJob = null
        _uiState.update { it.copy(processingState = ProcessingState.Idle) }
    }

    private fun startPreparation(
        uri: String,
        source: PhotoSource,
        cameraTarget: CameraCaptureTarget?,
    ) {
        generation += 1
        val myGeneration = generation
        prepareJob?.cancel()
        discardCurrentPhoto()

        _uiState.update {
            it.copy(
                pickerState = PhotoPickerState.Idle,
                processingState = ProcessingState.PreparingImage(
                    when (source) {
                        PhotoSource.Gallery -> "Gallery photo"
                        PhotoSource.Camera -> "Camera photo"
                    },
                ),
            )
        }

        prepareJob = viewModelScope.launch {
            try {
                val outcome = try {
                    photoPreparer.prepare(uri)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    PhotoPreparationOutcome.Failure(PhotoPreparationError.InvalidImage)
                }

                if (myGeneration != generation) {
                    if (outcome is PhotoPreparationOutcome.Success) {
                        photoPreparer.discard(outcome.photo)
                    }
                    return@launch
                }

                when (outcome) {
                    is PhotoPreparationOutcome.Success -> {
                        currentPhoto = outcome.photo
                        _uiState.update {
                            it.copy(processingState = ProcessingState.Preview(outcome.photo))
                        }
                    }
                    is PhotoPreparationOutcome.Failure -> {
                        _uiState.update {
                            it.copy(
                                processingState = ProcessingState.Error(
                                    message = "",
                                    retryable = outcome.error.isRetryable(),
                                    preparationError = outcome.error,
                                ),
                            )
                        }
                    }
                }
            } finally {
                if (cameraTarget != null) cameraCaptureStore.delete(cameraTarget)
                if (myGeneration == generation) prepareJob = null
            }
        }
    }

    private fun discardCurrentPhoto() {
        currentPhoto?.let(photoPreparer::discard)
        currentPhoto = null
    }

    private fun PhotoPreparationError.isRetryable(): Boolean = when (this) {
        PhotoPreparationError.SourceUnavailable,
        PhotoPreparationError.StorageError,
        PhotoPreparationError.HeicConversionFailed,
        -> true
        else -> false
    }

    override fun onCleared() {
        generation += 1
        prepareJob?.cancel()
        prepareJob = null
        discardCurrentPhoto()
        pendingCamera?.let(cameraCaptureStore::delete)
        pendingCamera = null
    }

    companion object {
        fun factory(
            photoPreparer: PhotoPreparer,
            cameraCaptureStore: CameraCaptureStore,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                CastingViewModel(photoPreparer, cameraCaptureStore)
            }
        }
    }
}
