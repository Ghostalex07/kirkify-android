package com.ghostalex07.kirkify.presentation.casting

import com.ghostalex07.kirkify.domain.model.Effect
import com.ghostalex07.kirkify.domain.model.EffectCatalog
import com.ghostalex07.kirkify.domain.model.ProcessingState
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class CastingViewModelTest {

    @Test
    fun `initial state is idle with kirk selected`() {
        val viewModel = CastingViewModel()
        val state = viewModel.uiState.value
        assertEquals("kirk", state.selectedEffect.id)
        assertSame(ProcessingState.Idle, state.processingState)
    }

    @Test
    fun `every catalog effect can be selected`() {
        val viewModel = CastingViewModel()
        EffectCatalog.all.forEach { effect ->
            viewModel.onEffectSelected(effect)
            assertEquals(effect, viewModel.uiState.value.selectedEffect)
        }
    }

    @Test
    fun `selection canonicalises the catalog entry`() {
        val viewModel = CastingViewModel()
        val forged = Effect(
            id = "yamal",
            displayName = "Not the real label",
            monogram = "?",
            tagline = "forged",
        )
        viewModel.onEffectSelected(forged)
        assertEquals("Lamine Yamal", viewModel.uiState.value.selectedEffect.displayName)
        assertSame(ProcessingState.Idle, viewModel.uiState.value.processingState)
    }

    @Test
    fun `unknown effects are ignored`() {
        val viewModel = CastingViewModel()
        viewModel.onEffectSelected(
            Effect("not-official", "Unknown", "U", "nope"),
        )
        assertEquals("kirk", viewModel.uiState.value.selectedEffect.id)
    }

    @Test
    fun `photo actions emit a truthful deferred event and never fake processing`() = runTest {
        val viewModel = CastingViewModel()

        val choose = async { viewModel.events.first() }
        viewModel.onChoosePhoto()
        assertEquals(CastingEvent.PhotoSelectionDeferred, choose.await())

        val gallery = async { viewModel.events.first() }
        viewModel.onGallery()
        assertEquals(CastingEvent.GalleryDeferred, gallery.await())

        val camera = async { viewModel.events.first() }
        viewModel.onCamera()
        assertEquals(CastingEvent.CameraDeferred, camera.await())

        assertSame(ProcessingState.Idle, viewModel.uiState.value.processingState)
    }

    @Test
    fun `selecting an effect does not alter the processing state`() {
        val viewModel = CastingViewModel()
        EffectCatalog.all.forEach { effect ->
            viewModel.onEffectSelected(effect)
            assertSame(ProcessingState.Idle, viewModel.uiState.value.processingState)
        }
    }
}
