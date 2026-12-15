package com.ghostalex07.kirkify.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ghostalex07.kirkify.core.designsystem.KirkifyTheme
import com.ghostalex07.kirkify.domain.model.Effect
import com.ghostalex07.kirkify.domain.model.EffectCatalog
import com.ghostalex07.kirkify.presentation.casting.CastingScreen
import com.ghostalex07.kirkify.presentation.casting.CastingUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CastingScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private var selected: Effect = EffectCatalog.default
    private var chooseCalls = 0
    private var galleryCalls = 0
    private var cameraCalls = 0
    private var aboutCalls = 0

    private fun setContent() {
        compose.setContent {
            var current by remember { mutableStateOf(EffectCatalog.default) }
            selected = current
            KirkifyTheme {
                CastingScreen(
                    state = CastingUiState(selectedEffect = current),
                    snackbarHostState = remember { SnackbarHostState() },
                    onEffectSelected = { current = it },
                    onChoosePhoto = { chooseCalls++ },
                    onGallery = { galleryCalls++ },
                    onCamera = { cameraCalls++ },
                    onOpenAbout = { aboutCalls++ },
                )
            }
        }
    }

    @Test
    fun allThirteenEffectsAreRendered() {
        setContent()
        assertEquals(13, EffectCatalog.all.size)
        EffectCatalog.all.forEach { effect ->
            compose.onNodeWithTag("effect_${effect.id}").assertExists()
        }
        compose.onNodeWithTag("effect_kirk").assertTextContains("Kirk")
        compose.onNodeWithTag("effect_yamal").assertTextContains("Lamine Yamal")
        compose.onNodeWithTag("effect_rubius").assertTextContains("El Rubius")
    }

    @Test
    fun tappingAnEffectUpdatesSelection() {
        setContent()
        compose.onNodeWithTag("effect_rosalia").performScrollTo().performClick()
        compose.onNodeWithTag("effect_rosalia").assertIsSelected()
        compose.onNodeWithTag("effect_kirk").assertIsNotSelected()
        compose.onNodeWithTag("selected_effect_card").assertExists()
        compose.onNodeWithTag("selected_effect_name").assertTextEquals("Rosalía")
    }

    @Test
    fun everyEffectCanBeSelected() {
        setContent()
        EffectCatalog.all.forEach { effect ->
            compose.onNodeWithTag("effect_${effect.id}").performScrollTo().performClick()
            compose.onNodeWithTag("effect_${effect.id}").assertIsSelected()
        }
    }

    @Test
    fun photoActionsAreTruthfulStubs() {
        setContent()
        compose.onNodeWithTag("choose_photo_button").performScrollTo().performClick()
        compose.onNodeWithTag("gallery_action").performScrollTo().performClick()
        compose.onNodeWithTag("camera_action").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(1, chooseCalls)
            assertEquals(1, galleryCalls)
            assertEquals(1, cameraCalls)
        }
        compose.onNodeWithText("Nothing leaves your device", substring = true).assertExists()
    }

    @Test
    fun aboutActionIsWired() {
        setContent()
        compose.onNodeWithTag("about_button").performClick()
        compose.runOnIdle { assertEquals(1, aboutCalls) }
    }

    @Test
    fun interactiveTargetsMeetMinimumTouchSize() {
        setContent()
        compose.onNodeWithTag("about_button")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("choose_photo_button")
            .performScrollTo()
            .assertHeightIsAtLeast(48.dp)
        compose.onNodeWithContentDescription("Gallery, available later")
            .performScrollTo()
            .assertExists()
        compose.onNodeWithContentDescription("Camera, available later")
            .performScrollTo()
            .assertExists()
    }

    @Test
    fun remoteProcessingNoticeIsVisible() {
        setContent()
        compose.onNodeWithTag("remote_notice").performScrollTo().assertExists()
        compose.onNodeWithText("Processed on a remote server").assertExists()
    }
}
