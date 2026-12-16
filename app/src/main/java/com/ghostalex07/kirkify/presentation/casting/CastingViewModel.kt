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
import com.ghostalex07.kirkify.domain.processing.EffectAvailability
import com.ghostalex07.kirkify.domain.processing.EffectOption
import com.ghostalex07.kirkify.domain.processing.EffectRepository
import com.ghostalex07.kirkify.domain.processing.LocalPhotoProcessor
import com.ghostalex07.kirkify.domain.processing.LocalProcessingError
import com.ghostalex07.kirkify.domain.processing.LocalProcessingResult
import com.ghostalex07.kirkify.domain.processing.PipelineStage
import com.ghostalex07.kirkify.domain.processing.ProcessedPhoto
import com.ghostalex07.kirkify.domain.processing.ResultExporter
import com.ghostalex07.kirkify.domain.processing.ResultStore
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

sealed interface ResultSaveState {
    data object Idle : ResultSaveState
    data object Saving : ResultSaveState
    data class Saved(val location: String) : ResultSaveState
    data class Failed(val error: LocalProcessingError) : ResultSaveState
}

private fun pendingOptions(reason: String): List<EffectOption> =
    EffectCatalog.all.map { effect ->
        EffectOption(
            effect = effect,
            availability = EffectAvailability.PendingResources,
            statusReason = reason,
            isTestOnly = false,
            embeddingCount = 0,
        )
    }

data class CastingUiState(
    val selectedEffect: Effect = EffectCatalog.default,
    val effectOptions: List<EffectOption> = pendingOptions(
        "Private effect resources are not installed in this build.",
    ),
    val testFixture: EffectOption? = null,
    val effectLoadError: LocalProcessingError? = null,
    val effectMessage: String? = null,
    /** Phase 3/5.3 states: Idle, PreparingImage, Preview, LocalProcessing, Completed, LocalError, Error. */
    val processingState: ProcessingState = ProcessingState.Idle,
    val pickerState: PhotoPickerState = PhotoPickerState.Idle,
    val resultSaveState: ResultSaveState = ResultSaveState.Idle,
) {
    val selectedOption: EffectOption?
        get() = effectOptions.firstOrNull { it.effect.id == selectedEffect.id }
            ?: testFixture?.takeIf { it.effect.id == selectedEffect.id }

    val canProcessSelected: Boolean
        get() = selectedOption?.isAvailable == true
}

class CastingViewModel(
    private val photoPreparer: PhotoPreparer,
    private val cameraCaptureStore: CameraCaptureStore,
    private val effectRepository: EffectRepository,
    private val localPhotoProcessor: LocalPhotoProcessor,
    private val resultStore: ResultStore,
    private val resultExporter: ResultExporter,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CastingUiState())
    val uiState = _uiState.asStateFlow()

    private val _effects = Channel<CastingEffect>(capacity = Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private var prepareJob: Job? = null
    private var processJob: Job? = null
    private var saveJob: Job? = null
    private var generation = 0L
    private var processGeneration = 0L
    private var currentPhoto: PreparedPhoto? = null
    private var currentResult: ProcessedPhoto? = null
    private var pendingCamera: CameraCaptureTarget? = null

    init {
        photoPreparer.cleanupOrphans()
        cameraCaptureStore.cleanupAbandoned()
        resultStore.cleanupOrphans()
        viewModelScope.launch { loadEffectOptions() }
    }

    private suspend fun loadEffectOptions() {
        when (val result = effectRepository.state()) {
            is LocalProcessingResult.Success -> {
                val state = result.value
                _uiState.update { current ->
                    val currentOption = state.find(current.selectedEffect.id)
                    val replacement = if (currentOption?.isAvailable == true) {
                        currentOption.effect
                    } else {
                        state.firstAvailable()?.effect ?: currentOption?.effect ?: current.selectedEffect
                    }
                    current.copy(
                        effectOptions = state.options,
                        testFixture = state.testFixture,
                        selectedEffect = replacement,
                        effectLoadError = null,
                        effectMessage = state.message,
                    )
                }
            }
            is LocalProcessingResult.Failure -> {
                _uiState.update { current ->
                    current.copy(
                        effectOptions = pendingOptions("Effect resources could not be verified."),
                        testFixture = null,
                        effectLoadError = result.error,
                        effectMessage = null,
                    )
                }
            }
        }
    }

    fun onEffectSelected(effect: Effect) {
        val current = _uiState.value
        if (current.processingState is ProcessingState.LocalProcessing) return
        val option = current.let { state ->
            state.effectOptions.firstOrNull { it.effect.id == effect.id }
                ?: state.testFixture?.takeIf { it.effect.id == effect.id }
        } ?: return
        if (!option.isAvailable) return
        if (option.effect.id == current.selectedEffect.id) return
        val selected = current.copy(selectedEffect = option.effect)
        val next = when (current.processingState) {
            is ProcessingState.Completed,
            is ProcessingState.LocalError,
            -> {
                saveJob?.cancel()
                saveJob = null
                currentResult?.let { resultStore.delete(it.resultId) }
                currentResult = null
                selected.copy(
                    processingState = currentPhoto?.let { ProcessingState.Preview(it) }
                        ?: ProcessingState.Idle,
                    resultSaveState = ResultSaveState.Idle,
                )
            }
            else -> selected
        }
        _uiState.update { next }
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
        cancelProcessingAndDiscardResult()
        discardCurrentPhoto()

        _uiState.update {
            it.copy(
                pickerState = PhotoPickerState.Idle,
                resultSaveState = ResultSaveState.Idle,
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

    fun onStartProcessing() {
        val photo = currentPhoto ?: return
        val option = _uiState.value.selectedOption ?: return
        if (_uiState.value.processingState is ProcessingState.LocalProcessing) return
        if (!option.isAvailable) {
            _uiState.update {
                it.copy(processingState = ProcessingState.LocalError(LocalProcessingError.EffectUnavailable))
            }
            return
        }
        processGeneration += 1
        val myGeneration = processGeneration
        processJob?.cancel()
        currentResult?.let { resultStore.delete(it.resultId) }
        currentResult = null
        _uiState.update {
            it.copy(
                processingState = ProcessingState.LocalProcessing(PipelineStage.LoadingAssets),
                resultSaveState = ResultSaveState.Idle,
            )
        }
        processJob = viewModelScope.launch {
            try {
                val outcome = localPhotoProcessor.process(photo, option.effect.id) { stage ->
                    if (myGeneration == processGeneration) {
                        _uiState.update { current ->
                            if (current.processingState is ProcessingState.LocalProcessing) {
                                current.copy(processingState = ProcessingState.LocalProcessing(stage))
                            } else current
                        }
                    }
                }
                if (myGeneration != processGeneration) {
                    if (outcome is LocalProcessingResult.Success) resultStore.delete(outcome.value.resultId)
                    return@launch
                }
                when (outcome) {
                    is LocalProcessingResult.Success -> {
                        currentResult = outcome.value
                        _uiState.update {
                            it.copy(
                                processingState = ProcessingState.Completed(outcome.value),
                                resultSaveState = ResultSaveState.Idle,
                            )
                        }
                    }
                    is LocalProcessingResult.Failure -> {
                        _uiState.update {
                            it.copy(processingState = ProcessingState.LocalError(outcome.error))
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                if (myGeneration == processGeneration) {
                    _uiState.update {
                        it.copy(
                            processingState = ProcessingState.LocalError(
                                LocalProcessingError.ProcessingFailed(error.javaClass.simpleName),
                            ),
                        )
                    }
                }
            } finally {
                if (myGeneration == processGeneration) processJob = null
            }
        }
    }

    fun onCancelProcessing() {
        val photo = currentPhoto ?: return
        if (_uiState.value.processingState !is ProcessingState.LocalProcessing) return
        processGeneration += 1
        processJob?.cancel()
        processJob = null
        _uiState.update {
            it.copy(
                processingState = ProcessingState.Preview(photo),
                resultSaveState = ResultSaveState.Idle,
            )
        }
    }

    fun onSaveResult() {
        val result = currentResult ?: return
        if (_uiState.value.resultSaveState is ResultSaveState.Saving) return
        _uiState.update { it.copy(resultSaveState = ResultSaveState.Saving) }
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            when (val exported = resultExporter.exportToGallery(result)) {
                is LocalProcessingResult.Success -> _uiState.update {
                    it.copy(resultSaveState = ResultSaveState.Saved(exported.value))
                }
                is LocalProcessingResult.Failure -> _uiState.update {
                    it.copy(resultSaveState = ResultSaveState.Failed(exported.error))
                }
            }
        }
    }

    private fun cancelProcessingAndDiscardResult() {
        processGeneration += 1
        processJob?.cancel()
        processJob = null
        currentResult?.let { resultStore.delete(it.resultId) }
        currentResult = null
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
        processGeneration += 1
        prepareJob?.cancel()
        prepareJob = null
        processJob?.cancel()
        processJob = null
        saveJob?.cancel()
        saveJob = null
        discardCurrentPhoto()
        currentResult?.let { resultStore.delete(it.resultId) }
        currentResult = null
        pendingCamera?.let(cameraCaptureStore::delete)
        pendingCamera = null
    }

    companion object {
        fun factory(
            photoPreparer: PhotoPreparer,
            cameraCaptureStore: CameraCaptureStore,
            effectRepository: EffectRepository,
            localPhotoProcessor: LocalPhotoProcessor,
            resultStore: ResultStore,
            resultExporter: ResultExporter,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                CastingViewModel(
                    photoPreparer = photoPreparer,
                    cameraCaptureStore = cameraCaptureStore,
                    effectRepository = effectRepository,
                    localPhotoProcessor = localPhotoProcessor,
                    resultStore = resultStore,
                    resultExporter = resultExporter,
                )
            }
        }
    }
}
