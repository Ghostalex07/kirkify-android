package com.ghostalex07.kirkify.presentation.casting

import androidx.lifecycle.ViewModel
import com.ghostalex07.kirkify.domain.model.Effect
import com.ghostalex07.kirkify.domain.model.EffectCatalog
import com.ghostalex07.kirkify.domain.model.ProcessingState
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update

data class CastingUiState(
    val selectedEffect: Effect = EffectCatalog.default,
    /**
     * Phase 1 only ever exposes [ProcessingState.Idle]. The full state model
     * exists so later phases can add real transitions without changing the
     * screen contract.
     */
    val processingState: ProcessingState = ProcessingState.Idle,
)

sealed interface CastingEvent {
    data object PhotoSelectionDeferred : CastingEvent
    data object GalleryDeferred : CastingEvent
    data object CameraDeferred : CastingEvent
}

class CastingViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(CastingUiState())
    val uiState = _uiState.asStateFlow()

    private val _events = Channel<CastingEvent>(capacity = Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    fun onEffectSelected(effect: Effect) {
        // Only catalog effects are valid selections. This also protects the
        // future upload path from arbitrary IDs.
        val canonical = EffectCatalog.find(effect.id) ?: return
        _uiState.update { it.copy(selectedEffect = canonical) }
    }

    fun onChoosePhoto() {
        _events.trySend(CastingEvent.PhotoSelectionDeferred)
    }

    fun onGallery() {
        _events.trySend(CastingEvent.GalleryDeferred)
    }

    fun onCamera() {
        _events.trySend(CastingEvent.CameraDeferred)
    }
}
