package com.ghostalex07.kirkify.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ghostalex07.kirkify.core.designsystem.KirkifyTheme
import com.ghostalex07.kirkify.domain.model.Effect
import com.ghostalex07.kirkify.domain.model.EffectCatalog
import com.ghostalex07.kirkify.domain.model.PhotoDraft
import com.ghostalex07.kirkify.domain.model.ProcessingState
import com.ghostalex07.kirkify.domain.model.ResultId
import com.ghostalex07.kirkify.domain.processing.EffectAvailability
import com.ghostalex07.kirkify.domain.processing.EffectOption
import com.ghostalex07.kirkify.domain.processing.LocalProcessingError
import com.ghostalex07.kirkify.domain.processing.PipelineStage
import com.ghostalex07.kirkify.domain.processing.ProcessedPhoto
import com.ghostalex07.kirkify.domain.photo.PhotoPreparationError
import com.ghostalex07.kirkify.domain.photo.PhotoSelectionError
import com.ghostalex07.kirkify.domain.photo.PreparedPhoto
import com.ghostalex07.kirkify.presentation.casting.CastingScreen
import com.ghostalex07.kirkify.presentation.casting.LocalPhotoPreviewDecodeDispatcher
import com.ghostalex07.kirkify.presentation.casting.CastingUiState
import com.ghostalex07.kirkify.presentation.casting.PhotoPickerState
import com.ghostalex07.kirkify.presentation.casting.PhotoSource
import com.ghostalex07.kirkify.presentation.casting.ResultSaveState
import java.io.File
import kotlinx.coroutines.Dispatchers
import java.io.FileOutputStream
import org.junit.Assert.assertEquals
import org.junit.Before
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
    private var startCalls = 0
    private var cancelCalls = 0
    private var saveCalls = 0
    private var shareCalls = 0
    private lateinit var previewFile: File

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        previewFile = File(context.cacheDir, "screen_test_preview.jpg")
        val bitmap = Bitmap.createBitmap(1600, 1200, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.rgb(30, 90, 60))
        FileOutputStream(previewFile).use { output ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 80, output)
        }
        bitmap.recycle()
    }

    private fun preparedPhoto() = PreparedPhoto(
        draft = PhotoDraft("photo.jpg", "image/jpeg", previewFile.length()),
        localPath = previewFile.absolutePath,
        widthPx = 1600,
        heightPx = 1200,
    )

    private fun availableOptions(): List<EffectOption> = EffectCatalog.all.map { effect ->
        EffectOption(
            effect = effect,
            availability = EffectAvailability.AvailablePrivate,
            isTestOnly = false,
            embeddingCount = 1,
            provenance = "test fixture only",
        )
    }

    private fun availableState(processing: ProcessingState = ProcessingState.Idle) = CastingUiState(
        effectOptions = availableOptions(),
        processingState = processing,
    )

    private fun setContent(
        initial: CastingUiState = availableState(),
        fontScale: Float = 1f,
    ) {
        compose.setContent {
            var current by remember { mutableStateOf(initial) }
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale),
                LocalPhotoPreviewDecodeDispatcher provides Dispatchers.Unconfined,
            ) {
                KirkifyTheme {
                    CastingScreen(
                        state = current,
                        onEffectSelected = { current = current.copy(selectedEffect = it) },
                        onChoosePhoto = { chooseCalls++ },
                        onGallery = { galleryCalls++ },
                        onCamera = { cameraCalls++ },
                        onOpenAbout = { aboutCalls++ },
                        onStartProcessing = { startCalls++ },
                        onCancelProcessing = { cancelCalls++ },
                        onSaveResult = { saveCalls++ },
                        onShareResult = { shareCalls++ },
                    )
                }
            }
        }
    }

    private fun awaitContentDescription(description: String) {
        val deadline = System.currentTimeMillis() + 10_000
        while (System.currentTimeMillis() < deadline) {
            compose.runOnIdle { }
            if (compose.onAllNodesWithContentDescription(description)
                    .fetchSemanticsNodes().isNotEmpty()
            ) {
                return
            }
            Thread.sleep(25)
        }
        compose.onNodeWithContentDescription(description).assertExists()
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
    fun galleryCameraAndChooseActionsAreWired() {
        setContent()
        compose.onNodeWithTag("choose_photo_button").performScrollTo().performClick()
        compose.onNodeWithTag("gallery_action").performScrollTo().performClick()
        compose.onNodeWithTag("camera_action").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(1, chooseCalls)
            assertEquals(1, galleryCalls)
            assertEquals(1, cameraCalls)
        }
        compose.onNodeWithText("nothing is uploaded", substring = true).assertExists()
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
        compose.onNodeWithContentDescription("Choose from gallery")
            .performScrollTo()
            .assertExists()
        compose.onNodeWithContentDescription("Take a photo")
            .performScrollTo()
            .assertExists()
    }

    @Test
    fun localProcessingNoticeIsVisible() {
        setContent()
        compose.onNodeWithTag("local_notice").performScrollTo().assertExists()
        compose.onNodeWithText("Processed on this device").assertExists()
    }

    @Test
    fun preparingStateShowsProgressWithoutBlockingScreen() {
        setContent(
            CastingUiState(
                processingState = ProcessingState.PreparingImage("Gallery photo"),
            ),
        )
        compose.onNodeWithTag("photo_preparing").performScrollTo().assertExists()
        compose.onNodeWithText("Preparing your photo").assertExists()
        compose.onNodeWithText("Gallery photo").assertExists()
        compose.onNodeWithTag("effect_picker").assertExists()
    }

    @Test
    fun previewStateShowsRealImageAndLocalProcessAction() {
        val photo = preparedPhoto()
        setContent(availableState(ProcessingState.Preview(photo)))

        awaitContentDescription("Selected photo preview")
        compose.onNodeWithTag("photo_preview_card").performScrollTo().assertExists()
        compose.onNodeWithContentDescription("Selected photo preview").assertExists()
        compose.onNodeWithTag("photo_preview_meta").assertTextContains("1600 × 1200", substring = true)
        compose.onNodeWithTag("photo_preview_meta").assertTextContains("JPEG", substring = true)
        compose.onNodeWithTag("process_button").assertExists()
        compose.onNodeWithText("Process with Kirk").assertExists()
        compose.onNodeWithTag("process_button").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, startCalls) }
        compose.onNodeWithTag("choose_another_button").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, chooseCalls) }
    }

    @Test
    fun pendingEffectsAreDisabledAndNotSelectable() {
        setContent(CastingUiState())
        EffectCatalog.all.forEach { effect ->
            compose.onNodeWithTag("effect_${effect.id}").performScrollTo().assertIsNotEnabled()
        }
        compose.onNodeWithTag("selected_effect_status").assertTextEquals("PENDING RESOURCES")
    }

    @Test
    fun disabledEffectShowsDisabledProcessActionAndTestFixtureIsClearlyMarked() {
        val photo = preparedPhoto()
        val fixture = EffectOption(
            effect = Effect("test_only_fixture", "Test fixture (validation only)", "T", "test"),
            availability = EffectAvailability.AvailableTestOnly,
            isTestOnly = true,
            embeddingCount = 1,
            provenance = "Authorized NASA public-domain test fixture",
        )
        setContent(
            CastingUiState(
                effectOptions = EffectCatalog.all.map {
                    EffectOption(it, EffectAvailability.PendingResources)
                },
                testFixture = fixture,
                selectedEffect = EffectCatalog.default,
                processingState = ProcessingState.Preview(photo),
            ),
        )
        compose.onNodeWithText("TEST-ONLY FIXTURE · NOT AN OFFICIAL EFFECT").performScrollTo().assertExists()
        compose.onNodeWithTag("effect_test_only_fixture").performScrollTo().assertExists()
        compose.onNodeWithTag("process_disabled").assertExists()
    }

    @Test
    fun localProcessingShowsRealStageAndCancelAction() {
        setContent(
            CastingUiState(
                effectOptions = availableOptions(),
                processingState = ProcessingState.LocalProcessing(PipelineStage.SwappingFace(2, 5)),
            ),
        )
        compose.onNodeWithTag("local_processing_card").performScrollTo().assertExists()
        compose.onNodeWithTag("local_stage_text").assertTextEquals("Processing face 2 of 5…")
        compose.onNodeWithTag("cancel_processing_button").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, cancelCalls) }
    }

    @Test
    fun completedResultShowsRealPreviewAndSaveAction() {
        val result = ProcessedPhoto(
            resultId = ResultId("res-1"),
            localPath = previewFile.absolutePath,
            width = 1600,
            height = 1200,
            effectId = "kirk",
            facesDetected = 2,
            facesSwapped = 1,
            facesRejected = 1,
            rejectionReasons = emptyList(),
            warnings = emptyList(),
            isTestOnly = false,
        )
        setContent(
            CastingUiState(
                effectOptions = availableOptions(),
                processingState = ProcessingState.Completed(result),
                resultSaveState = ResultSaveState.Saved("Pictures/Kirkify/test.jpg"),
            ),
        )
        awaitContentDescription("Processed result preview")
        compose.onNodeWithTag("local_result_card").performScrollTo().assertExists()
        compose.onNodeWithContentDescription("Processed result preview").assertExists()
        compose.onNodeWithTag("result_counts").assertTextContains("2 detected", substring = true)
        compose.onNodeWithTag("result_save_status").assertTextEquals("Pictures/Kirkify/test.jpg")
        compose.onNodeWithTag("share_result_button").performScrollTo().performClick()
        compose.onNodeWithTag("choose_another_button").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(1, shareCalls)
            assertEquals(1, chooseCalls)
        }
    }

    @Test
    fun localTypedErrorIsDisplayed() {
        setContent(
            CastingUiState(
                effectOptions = availableOptions(),
                processingState = ProcessingState.LocalError(LocalProcessingError.NoFacesDetected),
            ),
        )
        compose.onNodeWithTag("local_error").performScrollTo().assertExists()
        compose.onNodeWithText("No faces were detected in that photo.").assertExists()
    }

    @Test
    fun awaitingPickerDisablesLaunchActions() {
        setContent(
            CastingUiState(
                pickerState = PhotoPickerState.Awaiting(PhotoSource.Gallery),
            ),
        )
        compose.onNodeWithTag("picker_awaiting").performScrollTo().assertExists()
        compose.onNodeWithTag("choose_photo_button").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("gallery_action").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun cancelledPickerIsShownWithoutClearingState() {
        setContent(
            CastingUiState(
                pickerState = PhotoPickerState.Cancelled(PhotoSource.Camera),
                processingState = ProcessingState.Preview(preparedPhoto()),
            ),
        )
        compose.onNodeWithTag("picker_cancelled").performScrollTo().assertExists()
        compose.onNodeWithText("Selection cancelled", substring = true).assertExists()
        compose.onNodeWithTag("photo_preview_card").assertExists()
    }

    @Test
    fun selectionFailureShowsTypedError() {
        setContent(
            CastingUiState(
                pickerState = PhotoPickerState.Failed(
                    PhotoSource.Camera,
                    PhotoSelectionError.CameraUnavailable,
                ),
            ),
        )
        compose.onNodeWithTag("selection_error").performScrollTo().assertExists()
        compose.onNodeWithText("No camera app could be opened.").assertExists()
    }

    @Test
    fun preparationErrorsMapToHumanMessages() {
        val messages = mapOf(
            PhotoPreparationError.EmptyImage to "That file is empty.",
            PhotoPreparationError.UnsupportedFormat to "Unsupported file",
            PhotoPreparationError.InvalidImage to "looks damaged",
            PhotoPreparationError.ImageDimensionsTooLarge to "dimensions are too large",
            PhotoPreparationError.HeicConversionFailed to "HEIC/HEIF",
            PhotoPreparationError.CannotFitSizeLimit to "under 10 MB",
            PhotoPreparationError.StorageError to "private app storage",
            PhotoPreparationError.SourceUnavailable to "couldn't be opened",
        )
        val state = mutableStateOf(
            CastingUiState(
                processingState = ProcessingState.Error(
                    message = "",
                    retryable = false,
                    preparationError = PhotoPreparationError.EmptyImage,
                ),
            ),
        )
        compose.setContent {
            KirkifyTheme {
                CastingScreen(
                    state = state.value,
                    onEffectSelected = {},
                    onChoosePhoto = {},
                    onGallery = {},
                    onCamera = {},
                    onOpenAbout = {},
                )
            }
        }
        messages.forEach { (error, expected) ->
            compose.runOnIdle {
                state.value = CastingUiState(
                    processingState = ProcessingState.Error(
                        message = "",
                        retryable = false,
                        preparationError = error,
                    ),
                )
            }
            compose.onNodeWithTag("preparation_error").performScrollTo().assertExists()
            compose.onNodeWithText(expected, substring = true).assertExists()
        }
    }

    @Test
    fun charlieKirkBetaStateEnablesOnlyKirkAndHidesTestFixture() {
        val photo = preparedPhoto()
        val options = EffectCatalog.all.map { effect ->
            if (effect.id == "kirk") {
                EffectOption(
                    effect = effect,
                    availability = EffectAvailability.AvailablePrivate,
                    isTestOnly = false,
                    embeddingCount = 3,
                    provenance = "Private Charlie Kirk beta resource",
                )
            } else {
                EffectOption(effect = effect, availability = EffectAvailability.PendingResources)
            }
        }
        setContent(
            CastingUiState(
                effectOptions = options,
                selectedEffect = EffectCatalog.require("kirk"),
                processingState = ProcessingState.Preview(photo),
            ),
        )
        compose.onNodeWithTag("effect_kirk").performScrollTo().assertIsEnabled()
        EffectCatalog.all.filter { it.id != "kirk" }.forEach { effect ->
            compose.onNodeWithTag("effect_${effect.id}").performScrollTo().assertIsNotEnabled()
        }
        compose.onNodeWithText("TEST-ONLY FIXTURE · NOT AN OFFICIAL EFFECT")
            .assertDoesNotExist()
        compose.onNodeWithTag("process_button").performScrollTo().assertExists()
        compose.onNodeWithText("Process with Kirk").assertExists()
    }

    @Test
    fun phase54BetaStateEnablesKirkAndBeastOnlyAndSelectsBeast() {
        val photo = preparedPhoto()
        val options = EffectCatalog.all.map { effect ->
            if (effect.id == "kirk" || effect.id == "beast") {
                EffectOption(
                    effect = effect,
                    availability = EffectAvailability.AvailablePrivate,
                    isTestOnly = false,
                    embeddingCount = 3,
                    provenance = "Private beta resource",
                )
            } else {
                EffectOption(effect = effect, availability = EffectAvailability.PendingResources)
            }
        }
        setContent(
            CastingUiState(
                effectOptions = options,
                selectedEffect = EffectCatalog.require("kirk"),
                processingState = ProcessingState.Preview(photo),
            ),
        )
        compose.onNodeWithTag("effect_kirk").performScrollTo().assertIsEnabled()
        compose.onNodeWithTag("effect_beast").performScrollTo().assertIsEnabled()
        EffectCatalog.all.filter { it.id != "kirk" && it.id != "beast" }.forEach { effect ->
            compose.onNodeWithTag("effect_${effect.id}").performScrollTo().assertIsNotEnabled()
        }
        compose.onNodeWithText("TEST-ONLY FIXTURE · NOT AN OFFICIAL EFFECT")
            .assertDoesNotExist()
        compose.onNodeWithText("Process with Kirk").assertExists()
        compose.onNodeWithTag("effect_beast").performScrollTo().performClick()
        compose.onNodeWithText("Process with Beast").assertExists()
    }

    @Test
    fun phase55AllEffectsEnabledStateShowsAllSelectableAndSelectsLateEffect() {
        val photo = preparedPhoto()
        val options = EffectCatalog.all.map { effect ->
            EffectOption(
                effect = effect,
                availability = EffectAvailability.AvailablePrivate,
                isTestOnly = false,
                embeddingCount = 3,
                provenance = "Private Phase 5.5 resource",
            )
        }
        setContent(
            CastingUiState(
                effectOptions = options,
                selectedEffect = EffectCatalog.require("kirk"),
                processingState = ProcessingState.Preview(photo),
            ),
        )
        EffectCatalog.all.forEach { effect ->
            compose.onNodeWithTag("effect_${effect.id}").performScrollTo().assertIsEnabled()
        }
        compose.onNodeWithTag("effect_listo").performScrollTo().performClick()
        compose.onNodeWithText("Process with Listo").assertExists()
        compose.onNodeWithText("TEST-ONLY FIXTURE · NOT AN OFFICIAL EFFECT").assertDoesNotExist()
    }

    @Test
    fun largeFontScaleKeepsAllEffectsAndPrimaryActionsReachable() {
        setContent(fontScale = 1.5f)
        EffectCatalog.all.forEach { effect ->
            compose.onNodeWithTag("effect_${effect.id}").performScrollTo().assertExists()
        }
        compose.onNodeWithTag("choose_photo_button")
            .performScrollTo()
            .assertIsEnabled()
            .assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("gallery_action").performScrollTo().assertExists()
        compose.onNodeWithTag("camera_action").performScrollTo().assertExists()
    }
}
