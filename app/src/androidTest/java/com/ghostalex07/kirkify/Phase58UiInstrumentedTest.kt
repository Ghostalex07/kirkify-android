package com.ghostalex07.kirkify

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ghostalex07.kirkify.core.designsystem.KirkifyTheme
import com.ghostalex07.kirkify.domain.model.EffectCatalog
import com.ghostalex07.kirkify.domain.model.ProcessingState
import com.ghostalex07.kirkify.domain.model.ResultId
import com.ghostalex07.kirkify.domain.processing.EffectAvailability
import com.ghostalex07.kirkify.domain.processing.EffectOption
import com.ghostalex07.kirkify.domain.processing.ProcessedPhoto
import com.ghostalex07.kirkify.presentation.casting.CastingScreen
import com.ghostalex07.kirkify.presentation.casting.CastingUiState
import java.io.File
import java.io.FileOutputStream
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Phase58UiInstrumentedTest {

    @get:Rule
    val compose = createComposeRule()

    private fun availableOptions(): List<EffectOption> = EffectCatalog.all.map { effect ->
        EffectOption(
            effect = effect,
            availability = EffectAvailability.AvailablePrivate,
            isTestOnly = false,
            embeddingCount = 3,
            provenance = "private validation",
        )
    }

    private fun resultFile(): File {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File(context.cacheDir, "phase58-result.jpg")
        val bitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.rgb(40, 80, 120))
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 80, it) }
        bitmap.recycle()
        return file
    }

    @Test
    fun completedResultExposesShareSaveAndAllEffectsAtLargeFontScale() {
        val file = resultFile()
        val result = ProcessedPhoto(
            resultId = ResultId("phase58-result"),
            localPath = file.absolutePath,
            width = 96,
            height = 96,
            effectId = "kirk",
            facesDetected = 1,
            facesSwapped = 1,
            facesRejected = 0,
            rejectionReasons = emptyList(),
            warnings = emptyList(),
            isTestOnly = false,
        )
        var selected = EffectCatalog.default
        var shares = 0
        var saves = 0
        compose.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, 1.5f)) {
                KirkifyTheme {
                    CastingScreen(
                        state = CastingUiState(
                            effectOptions = availableOptions(),
                            selectedEffect = selected,
                            processingState = ProcessingState.Completed(result),
                        ),
                        onEffectSelected = { selected = it },
                        onChoosePhoto = {},
                        onGallery = {},
                        onCamera = {},
                        onOpenAbout = {},
                        onSaveResult = { saves++ },
                        onShareResult = { shares++ },
                    )
                }
            }
        }
        compose.onNodeWithTag("local_result_card").performScrollTo().assertExists()
        compose.onNodeWithTag("share_result_button").performScrollTo().performClick()
        compose.onNodeWithTag("save_result_button").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(1, shares)
            assertEquals(1, saves)
        }
        EffectCatalog.all.forEach { effect ->
            compose.onNodeWithTag("effect_${effect.id}").performScrollTo().assertExists()
        }
        compose.onNodeWithTag("effect_beast").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals("beast", selected.id)
        compose.onNodeWithTag("choose_photo_button").performScrollTo().assertIsEnabled()
        compose.onNodeWithText("Share result").assertExists()
    }
}
