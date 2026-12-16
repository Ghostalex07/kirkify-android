package com.ghostalex07.kirkify.presentation.casting

import android.graphics.Bitmap
import android.widget.Toast
import androidx.core.net.toUri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ghostalex07.kirkify.data.photo.PhotoPreviewDecoder
import com.ghostalex07.kirkify.data.processing.AndroidResultSharer
import com.ghostalex07.kirkify.R
import com.ghostalex07.kirkify.core.designsystem.ArrowRightGlyph
import com.ghostalex07.kirkify.core.designsystem.CameraGlyph
import com.ghostalex07.kirkify.core.designsystem.KirkifyElevation
import com.ghostalex07.kirkify.core.designsystem.KirkifyLayout
import com.ghostalex07.kirkify.core.designsystem.KirkifyRadius
import com.ghostalex07.kirkify.core.designsystem.KirkifySpacing
import com.ghostalex07.kirkify.core.designsystem.cappedDisplayStyle
import com.ghostalex07.kirkify.core.designsystem.CheckGlyph
import com.ghostalex07.kirkify.core.designsystem.Coral
import com.ghostalex07.kirkify.core.designsystem.Cream
import com.ghostalex07.kirkify.core.designsystem.CreamDim
import com.ghostalex07.kirkify.core.designsystem.FaceMark
import com.ghostalex07.kirkify.core.designsystem.InfoGlyph
import com.ghostalex07.kirkify.core.designsystem.Ink
import com.ghostalex07.kirkify.core.designsystem.InkRaised
import com.ghostalex07.kirkify.core.designsystem.InkSoft
import com.ghostalex07.kirkify.core.designsystem.Lime
import com.ghostalex07.kirkify.core.designsystem.Line
import com.ghostalex07.kirkify.core.designsystem.PhotoGlyph
import com.ghostalex07.kirkify.core.designsystem.Sand
import com.ghostalex07.kirkify.core.designsystem.StudioBackground
import com.ghostalex07.kirkify.domain.model.Effect
import com.ghostalex07.kirkify.domain.model.EffectCatalog
import com.ghostalex07.kirkify.domain.model.ProcessingState
import com.ghostalex07.kirkify.domain.photo.CameraCaptureStore
import com.ghostalex07.kirkify.domain.photo.PhotoPreparationError
import com.ghostalex07.kirkify.domain.photo.PhotoPreparer
import com.ghostalex07.kirkify.domain.photo.PreparedPhoto
import com.ghostalex07.kirkify.domain.processing.EffectAvailability
import com.ghostalex07.kirkify.domain.processing.EffectOption
import com.ghostalex07.kirkify.domain.processing.EffectRepository
import com.ghostalex07.kirkify.domain.processing.FaceRejectReason
import com.ghostalex07.kirkify.domain.processing.FaceWarning
import com.ghostalex07.kirkify.domain.processing.LocalPhotoProcessor
import com.ghostalex07.kirkify.domain.processing.LocalProcessingError
import com.ghostalex07.kirkify.domain.processing.PipelineStage
import com.ghostalex07.kirkify.domain.processing.ProcessedPhoto
import com.ghostalex07.kirkify.domain.processing.ResultExporter
import com.ghostalex07.kirkify.domain.processing.ResultStore
import java.util.Locale
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.collectLatest

/** Seam for deterministic preview decoding in JVM UI tests; production uses Dispatchers.Default. */
internal val LocalPhotoPreviewDecodeDispatcher = staticCompositionLocalOf<CoroutineDispatcher> {
    Dispatchers.Default
}

@Composable
fun CastingRoute(
    photoPreparer: PhotoPreparer,
    cameraCaptureStore: CameraCaptureStore,
    effectRepository: EffectRepository,
    localPhotoProcessor: LocalPhotoProcessor,
    resultStore: ResultStore,
    resultExporter: ResultExporter,
    onOpenAbout: () -> Unit,
    viewModel: CastingViewModel = viewModel(
        factory = CastingViewModel.factory(
            photoPreparer = photoPreparer,
            cameraCaptureStore = cameraCaptureStore,
            effectRepository = effectRepository,
            localPhotoProcessor = localPhotoProcessor,
            resultStore = resultStore,
            resultExporter = resultExporter,
        ),
    ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val shareUnavailableMessage = androidx.compose.ui.res.stringResource(R.string.share_result_unavailable)

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri -> viewModel.onGalleryResult(uri?.toString()) }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture(),
    ) { success -> viewModel.onCameraResult(success) }

    LaunchedEffect(viewModel) {
        viewModel.effects.collectLatest { effect ->
            when (effect) {
                CastingEffect.LaunchGallery -> try {
                    galleryLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                    )
                } catch (_: Exception) {
                    viewModel.onGalleryLaunchFailed()
                }
                is CastingEffect.LaunchCamera -> try {
                    cameraLauncher.launch(effect.uri.toUri())
                } catch (_: Exception) {
                    viewModel.onCameraLaunchFailed()
                }
            }
        }
    }

    CastingScreen(
        state = state,
        onEffectSelected = viewModel::onEffectSelected,
        onChoosePhoto = viewModel::onChoosePhoto,
        onGallery = viewModel::onGallery,
        onCamera = viewModel::onCamera,
        onStartProcessing = viewModel::onStartProcessing,
        onCancelProcessing = viewModel::onCancelProcessing,
        onSaveResult = viewModel::onSaveResult,
        onShareResult = {
            val completed = viewModel.uiState.value.processingState as? ProcessingState.Completed
            if (completed != null) {
                val shared = AndroidResultSharer.shareResult(context, completed.result)
                if (!shared) {
                    Toast.makeText(
                        context,
                        shareUnavailableMessage,
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        },
        onOpenAbout = onOpenAbout,
    )
}

@Composable
fun CastingScreen(
    state: CastingUiState,
    onEffectSelected: (Effect) -> Unit,
    onChoosePhoto: () -> Unit,
    onGallery: () -> Unit,
    onCamera: () -> Unit,
    onOpenAbout: () -> Unit,
    onStartProcessing: () -> Unit = {},
    onCancelProcessing: () -> Unit = {},
    onSaveResult: () -> Unit = {},
    onShareResult: () -> Unit = {},
) {
    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { padding ->
        StudioBackground {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.TopCenter,
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val narrow = maxWidth < 360.dp
                    val horizontalPadding = if (narrow) 16.dp else 20.dp
                    val twoPane = maxWidth >= KirkifyLayout.twoPaneBreakpoint
                    val contentWidth = if (twoPane) 1120.dp else KirkifyLayout.maxHomeContentWidth
                    val workspaceVisible = hasWorkspaceContent(state)
                    val focusWorkflow = hasActivePhotoWorkflow(state)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = contentWidth)
                            .padding(horizontal = horizontalPadding),
                    ) {
                        Spacer(Modifier.height(KirkifySpacing.sm))
                        BrandHeader(onOpenAbout = onOpenAbout)
                        Spacer(Modifier.height(if (twoPane) KirkifySpacing.xl else KirkifySpacing.lg))
                        if (twoPane) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(KirkifySpacing.xl),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    if (!focusWorkflow) {
                                        Hero(compact = true)
                                        Spacer(Modifier.height(KirkifySpacing.xl))
                                    }
                                    if (workspaceVisible) {
                                        PhotoWorkspace(
                                            state = state,
                                            onChooseAnother = onChoosePhoto,
                                            onStartProcessing = onStartProcessing,
                                            onCancelProcessing = onCancelProcessing,
                                            onSaveResult = onSaveResult,
                                            onShareResult = onShareResult,
                                        )
                                        Spacer(Modifier.height(KirkifySpacing.md))
                                    }
                                    PhotoCallToAction(
                                        state = state,
                                        onChoosePhoto = onChoosePhoto,
                                        onGallery = onGallery,
                                        onCamera = onCamera,
                                    )
                                    Spacer(Modifier.height(KirkifySpacing.xl))
                                }
                                Column(Modifier.weight(1f)) {
                                    SelectedEffectCard(
                                        effect = state.selectedEffect,
                                        option = state.selectedOption,
                                    )
                                    Spacer(Modifier.height(KirkifySpacing.md))
                                    EffectPicker(
                                        options = state.effectOptions,
                                        selected = state.selectedEffect,
                                        testFixture = state.testFixture,
                                        message = state.effectLoadError?.let { localErrorMessage(it) } ?: state.effectMessage,
                                        onEffectSelected = onEffectSelected,
                                    )
                                    Spacer(Modifier.height(KirkifySpacing.lg))
                                    LocalProcessingNotice()
                                    Spacer(Modifier.height(KirkifySpacing.lg))
                                    FooterNote()
                                    Spacer(Modifier.height(KirkifySpacing.xxl))
                                }
                            }
                        } else {
                            if (!focusWorkflow) {
                                Hero(compact = narrow)
                                Spacer(Modifier.height(KirkifySpacing.xl))
                            }
                            if (workspaceVisible) {
                                PhotoWorkspace(
                                    state = state,
                                    onChooseAnother = onChoosePhoto,
                                    onStartProcessing = onStartProcessing,
                                    onCancelProcessing = onCancelProcessing,
                                    onSaveResult = onSaveResult,
                                    onShareResult = onShareResult,
                                )
                                Spacer(Modifier.height(KirkifySpacing.md))
                            }
                            PhotoCallToAction(
                                state = state,
                                onChoosePhoto = onChoosePhoto,
                                onGallery = onGallery,
                                onCamera = onCamera,
                            )
                            Spacer(Modifier.height(KirkifySpacing.xl))
                            SelectedEffectCard(
                                effect = state.selectedEffect,
                                option = state.selectedOption,
                            )
                            Spacer(Modifier.height(KirkifySpacing.md))
                            EffectPicker(
                                options = state.effectOptions,
                                selected = state.selectedEffect,
                                testFixture = state.testFixture,
                                message = state.effectLoadError?.let { localErrorMessage(it) } ?: state.effectMessage,
                                onEffectSelected = onEffectSelected,
                            )
                            Spacer(Modifier.height(KirkifySpacing.lg))
                            LocalProcessingNotice()
                            Spacer(Modifier.height(KirkifySpacing.lg))
                            FooterNote()
                            Spacer(Modifier.height(KirkifySpacing.xxl))
                        }
                    }
                }
            }
        }
    }
}

private fun hasActivePhotoWorkflow(state: CastingUiState): Boolean =
    when (state.processingState) {
        is ProcessingState.PreparingImage,
        is ProcessingState.Preview,
        is ProcessingState.LocalProcessing,
        is ProcessingState.Completed,
        is ProcessingState.LocalError,
        is ProcessingState.Error,
        -> true
        else -> false
    }

private fun hasWorkspaceContent(state: CastingUiState): Boolean =
    state.pickerState !is PhotoPickerState.Idle || hasActivePhotoWorkflow(state)

@Composable
private fun FooterNote() {
    Text(
        text = androidx.compose.ui.res.stringResource(R.string.footer_note),
        style = MaterialTheme.typography.bodySmall,
        color = Sand,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun BrandHeader(onOpenAbout: () -> Unit) {
    val aboutDescription = androidx.compose.ui.res.stringResource(R.string.open_about)
    Row(
        modifier = Modifier.fillMaxWidth().testTag("brand_header"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = androidx.compose.ui.res.stringResource(R.string.brand_wordmark),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.6).sp,
                    ),
                    color = Cream,
                )
                Spacer(Modifier.width(6.dp))
                Box(
                    Modifier
                        .size(7.dp)
                        .background(Lime, CircleShape),
                )
            }
            Text(
                text = androidx.compose.ui.res.stringResource(R.string.brand_subtitle),
                style = MaterialTheme.typography.labelSmall,
                color = Sand,
            )
        }
        Spacer(Modifier.weight(1f))
        Surface(
            onClick = onOpenAbout,
            shape = CircleShape,
            color = InkRaised,
            contentColor = Cream,
            border = BorderStroke(1.dp, Line),
            modifier = Modifier
                .size(48.dp)
                .testTag("about_button")
                .semantics {
                    contentDescription = aboutDescription
                },
        ) {
            Box(contentAlignment = Alignment.Center) {
                InfoGlyph(modifier = Modifier.size(22.dp))
            }
        }
    }
}

@Composable
private fun Hero(compact: Boolean) {
    Column {
        Text(
            text = androidx.compose.ui.res.stringResource(R.string.home_eyebrow),
            style = MaterialTheme.typography.labelMedium,
            color = Lime,
        )
        Spacer(Modifier.height(KirkifySpacing.sm))
        Text(
            text = androidx.compose.ui.res.stringResource(R.string.home_headline),
            style = cappedDisplayStyle(
                base = MaterialTheme.typography.displayMedium,
                maxRenderedSp = if (compact) 42f else 50f,
            ),
            color = Cream,
            modifier = Modifier
                .semantics { heading() }
                .testTag("home_headline"),
        )
        Spacer(Modifier.height(KirkifySpacing.sm))
        Text(
            text = androidx.compose.ui.res.stringResource(R.string.home_subhead),
            style = MaterialTheme.typography.bodyLarge,
            color = CreamDim,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(KirkifySpacing.md))
        if (LocalDensity.current.fontScale >= 1.3f) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MetaPill("13 CASTINGS", Lime)
                    MetaPill("01 PHOTO", CreamDim)
                }
                MetaPill("LOCAL", Lime)
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MetaPill("13 CASTINGS", Lime)
                MetaPill("01 PHOTO", CreamDim)
                MetaPill("LOCAL", Lime)
            }
        }
    }
}

@Composable
private fun MetaPill(label: String, accent: Color) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .border(1.dp, Line, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(5.dp).background(accent, CircleShape))
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = CreamDim,
        )
    }
}

@Composable
private fun EffectPicker(
    options: List<EffectOption>,
    selected: Effect,
    testFixture: EffectOption?,
    message: String?,
    onEffectSelected: (Effect) -> Unit,
) {
    Column(Modifier.testTag("effect_picker")) {
        Text(
            text = androidx.compose.ui.res.stringResource(R.string.effect_section),
            style = MaterialTheme.typography.titleLarge,
            color = Cream,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = androidx.compose.ui.res.stringResource(R.string.effect_section_hint),
            style = MaterialTheme.typography.bodySmall,
            color = Sand,
        )
        if (message != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = CreamDim,
                modifier = Modifier.testTag("effect_message"),
            )
        }
        Spacer(Modifier.height(16.dp))
        BoxWithConstraints {
            val fontScale = LocalDensity.current.fontScale
            val columns = when {
                maxWidth >= 840.dp -> 5
                maxWidth >= 560.dp -> 4
                maxWidth < 300.dp || fontScale >= 1.25f -> 2
                else -> 3
            }
            Column(verticalArrangement = Arrangement.spacedBy(KirkifySpacing.sm)) {
                options.chunked(columns).forEachIndexed { rowIndex, row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(KirkifySpacing.sm),
                    ) {
                        row.forEachIndexed { colIndex, option ->
                            val index = rowIndex * columns + colIndex
                            EffectTile(
                                option = option,
                                index = index,
                                selected = option.isAvailable && option.effect.id == selected.id,
                                onClick = { onEffectSelected(option.effect) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat(columns - row.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        if (testFixture != null) {
            Spacer(Modifier.height(14.dp))
            TestFixtureCard(
                option = testFixture,
                selected = testFixture.isAvailable && testFixture.effect.id == selected.id,
                onClick = { onEffectSelected(testFixture.effect) },
            )
        }
    }
}

@Composable
private fun EffectTile(
    option: EffectOption,
    index: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val effect = option.effect
    val available = option.isAvailable
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressedScale by animateFloatAsState(
        targetValue = if (pressed && available) 0.96f else 1f,
        animationSpec = tween(durationMillis = 90),
        label = "effectTilePress",
    )
    val background by animateColorAsState(
        targetValue = if (selected) Lime else InkRaised,
        animationSpec = tween(durationMillis = 180),
        label = "effectTileBackground",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) Ink else if (available) Cream else CreamDim,
        animationSpec = tween(durationMillis = 180),
        label = "effectTileContent",
    )
    val accent = when (index % 3) {
        0 -> Coral
        1 -> CreamDim
        else -> Sand
    }
    val shape = RoundedCornerShape(KirkifyRadius.medium)
    val stateLabel = if (!available) {
        androidx.compose.ui.res.stringResource(R.string.local_pending_badge)
    } else {
        androidx.compose.ui.res.stringResource(
            if (selected) R.string.effect_selected_state else R.string.effect_not_selected_state,
        )
    }
    val tileDescription = androidx.compose.ui.res.stringResource(
        R.string.effect_tile_description,
        effect.displayName,
        index + 1,
        EffectCatalog.all.size,
    )

    Column(
        modifier = modifier
            .heightIn(min = 128.dp)
            .graphicsLayer {
                scaleX = pressedScale
                scaleY = pressedScale
                alpha = if (available) 1f else 0.82f
            }
            .then(
                if (selected) {
                    Modifier.shadow(
                        elevation = KirkifyElevation.selected,
                        shape = shape,
                        ambientColor = Lime.copy(alpha = 0.4f),
                        spotColor = Lime.copy(alpha = 0.4f),
                    )
                } else {
                    Modifier
                },
            )
            .clip(shape)
            .background(background)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) Lime else Line,
                shape = shape,
            )
            .selectable(
                selected = selected,
                enabled = available,
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(
                    color = if (selected) Ink else Cream,
                ),
                role = Role.RadioButton,
                onClick = onClick,
            )
            .semantics {
                contentDescription = tileDescription
                stateDescription = stateLabel
            }
            .testTag("effect_${effect.id}")
            .padding(10.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = (index + 1).toString().padStart(2, '0'),
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) Ink.copy(alpha = 0.62f) else Sand,
            )
            Spacer(Modifier.weight(1f))
            when {
                selected -> Box(
                    modifier = Modifier
                        .size(18.dp)
                        .background(Ink, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    CheckGlyph(color = Lime, modifier = Modifier.size(10.dp))
                }
                !available -> Text(
                    text = androidx.compose.ui.res.stringResource(R.string.local_pending_badge_short),
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.5.sp),
                    color = Sand,
                    maxLines = 1,
                )
                else -> Box(Modifier.size(5.dp).background(accent, CircleShape))
            }
        }
        FaceMark(
            seed = index,
            color = if (selected) Ink.copy(alpha = 0.86f) else accent,
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
        )
        Column {
            Text(
                text = effect.displayName,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 13.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = contentColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = effect.id.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                color = if (selected) Ink.copy(alpha = 0.68f) else Sand,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TestFixtureCard(
    option: EffectOption,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val available = option.isAvailable
    val shape = RoundedCornerShape(20.dp)
    Surface(
        onClick = onClick,
        enabled = available,
        shape = shape,
        color = if (selected) Lime else InkRaised,
        contentColor = if (selected) Ink else Cream,
        border = BorderStroke(
            if (selected) 2.dp else 1.dp,
            if (selected) Lime else Coral.copy(alpha = 0.7f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("effect_${option.effect.id}")
            .semantics { stateDescription = if (available) "Selected" else "Disabled" },
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                text = "TEST-ONLY FIXTURE · NOT AN OFFICIAL EFFECT",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.0.sp),
                color = if (selected) Ink.copy(alpha = 0.7f) else Coral,
                modifier = Modifier.testTag("test_fixture_badge"),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = option.effect.displayName,
                style = MaterialTheme.typography.titleMedium,
                color = if (selected) Ink else Cream,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = option.provenance ?: option.statusReason ?: "Validation fixture only",
                style = MaterialTheme.typography.bodySmall,
                color = if (selected) Ink.copy(alpha = 0.72f) else CreamDim,
            )
        }
    }
}

@Composable
private fun SelectedEffectCard(effect: Effect, option: EffectOption?) {
    val available = option?.isAvailable == true
    val testOnly = option?.isTestOnly == true
    val label = when {
        testOnly -> "TEST-ONLY FIXTURE"
        available -> androidx.compose.ui.res.stringResource(R.string.selected_label)
        else -> androidx.compose.ui.res.stringResource(R.string.local_pending_badge)
    }
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = InkRaised,
        border = BorderStroke(1.dp, if (available) Lime.copy(alpha = 0.55f) else Line),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("selected_effect_card"),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(
                        (if (available) Lime else Sand).copy(alpha = 0.10f),
                        RoundedCornerShape(18.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                FaceMark(
                    seed = if (testOnly) 0 else EffectCatalog.all.indexOfFirst { it.id == effect.id }.coerceAtLeast(0),
                    color = if (available) Lime else Sand,
                    modifier = Modifier.size(38.dp),
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (testOnly) Coral else if (available) Lime else Sand,
                    modifier = Modifier.testTag("selected_effect_status"),
                )
                Spacer(Modifier.height(3.dp))
                Crossfade(
                    targetState = effect,
                    animationSpec = tween(180),
                    label = "selectedEffectName",
                ) { current ->
                    Text(
                        text = current.displayName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = if (available) Cream else Cream.copy(alpha = 0.65f),
                        modifier = Modifier.testTag("selected_effect_name"),
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "${androidx.compose.ui.res.stringResource(R.string.effect_id_label)} · ${effect.id}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Sand,
                )
                if (!available || testOnly) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = option?.statusReason ?: if (testOnly) {
                            "Validation fixture only"
                        } else {
                            androidx.compose.ui.res.stringResource(R.string.local_official_disabled)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = CreamDim,
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            if (!testOnly) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${EffectCatalog.all.indexOfFirst { it.id == effect.id } + 1}".padStart(2, '0'),
                        style = MaterialTheme.typography.headlineLarge,
                        color = (if (available) Lime else Sand).copy(alpha = 0.9f),
                    )
                    Text(
                        text = "/ 13",
                        style = MaterialTheme.typography.labelSmall,
                        color = Sand,
                    )
                }
            } else {
                Text(
                    text = "TEST",
                    style = MaterialTheme.typography.labelMedium,
                    color = Coral,
                )
            }
        }
    }
}

@Composable
private fun PhotoWorkspace(
    state: CastingUiState,
    onChooseAnother: () -> Unit,
    onStartProcessing: () -> Unit,
    onCancelProcessing: () -> Unit,
    onSaveResult: () -> Unit,
    onShareResult: () -> Unit,
) {
    val hasPickerContent = state.pickerState !is PhotoPickerState.Idle
    val hasProcessingContent = when (state.processingState) {
        is ProcessingState.PreparingImage,
        is ProcessingState.Preview,
        is ProcessingState.LocalProcessing,
        is ProcessingState.Completed,
        is ProcessingState.LocalError,
        is ProcessingState.Error,
        -> true
        else -> false
    }
    if (!hasPickerContent && !hasProcessingContent) return

    Column(
        modifier = Modifier.fillMaxWidth().testTag("photo_workspace"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        when (val picker = state.pickerState) {
            PhotoPickerState.Idle -> Unit
            is PhotoPickerState.Awaiting -> StatusStrip(
                text = androidx.compose.ui.res.stringResource(
                    when (picker.source) {
                        PhotoSource.Gallery -> R.string.photo_picker_awaiting_gallery
                        PhotoSource.Camera -> R.string.photo_picker_awaiting_camera
                    },
                ),
                tag = "picker_awaiting",
            )
            is PhotoPickerState.Cancelled -> StatusStrip(
                text = androidx.compose.ui.res.stringResource(R.string.photo_picker_cancelled),
                tag = "picker_cancelled",
            )
            is PhotoPickerState.Failed -> ErrorPanel(
                title = androidx.compose.ui.res.stringResource(R.string.photo_selection_error_title),
                message = selectionErrorMessage(picker.error),
                tag = "selection_error",
                retryable = picker.source != PhotoSource.Gallery,
            )
        }

        when (val processing = state.processingState) {
            is ProcessingState.PreparingImage -> PreparingCard(processing)
            is ProcessingState.Preview -> PreviewCard(
                photo = processing.photo,
                effect = state.selectedEffect,
                option = state.selectedOption,
                onStartProcessing = onStartProcessing,
                onChooseAnother = onChooseAnother,
            )
            is ProcessingState.LocalProcessing -> LocalProcessingCard(
                stage = processing.stage,
                onCancelProcessing = onCancelProcessing,
            )
            is ProcessingState.Completed -> ResultCard(
                result = processing.result,
                saveState = state.resultSaveState,
                onSaveResult = onSaveResult,
                onShareResult = onShareResult,
                onChooseAnother = onChooseAnother,
            )
            is ProcessingState.LocalError -> LocalErrorCard(
                error = processing.error,
                onRetry = onStartProcessing,
            )
            is ProcessingState.Error -> ErrorPanel(
                title = androidx.compose.ui.res.stringResource(R.string.photo_error_title),
                message = processing.preparationError?.let { preparationErrorMessage(it) }
                    ?: processing.message,
                tag = "preparation_error",
                retryable = processing.retryable,
            )
            else -> Unit
        }
    }
}

@Composable
private fun StatusStrip(text: String, tag: String) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = InkRaised,
        border = BorderStroke(1.dp, Line),
        modifier = Modifier.fillMaxWidth().testTag(tag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(6.dp).background(Coral, CircleShape))
            Spacer(Modifier.width(10.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = CreamDim,
            )
        }
    }
}

@Composable
private fun PreparingCard(state: ProcessingState.PreparingImage) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = InkRaised,
        border = BorderStroke(1.dp, Line),
        modifier = Modifier.fillMaxWidth().testTag("photo_preparing"),
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = Lime,
                trackColor = Cream.copy(alpha = 0.12f),
                strokeWidth = 2.5.dp,
            )
            Spacer(Modifier.width(14.dp))
            Column {
                Text(
                    text = androidx.compose.ui.res.stringResource(R.string.photo_preparing_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = Cream,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = androidx.compose.ui.res.stringResource(R.string.photo_preparing_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = CreamDim,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = state.sourceName,
                    style = MaterialTheme.typography.labelSmall,
                    color = Sand,
                )
            }
        }
    }
}

@Composable
private fun PreviewCard(
    photo: PreparedPhoto,
    effect: Effect,
    option: EffectOption?,
    onStartProcessing: () -> Unit,
    onChooseAnother: () -> Unit,
) {
    val available = option?.isAvailable == true
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = InkRaised,
        border = BorderStroke(1.dp, Lime.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth().testTag("photo_preview_card"),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = androidx.compose.ui.res.stringResource(R.string.photo_preview_title).uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = Lime,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = androidx.compose.ui.res.stringResource(R.string.photo_preview_eyebrow),
                    style = MaterialTheme.typography.labelSmall,
                    color = Sand,
                )
            }
            Spacer(Modifier.height(12.dp))
            PhotoPreviewImage(photo)
            Spacer(Modifier.height(12.dp))
            Text(
                text = androidx.compose.ui.res.stringResource(
                    R.string.photo_preview_meta,
                    photo.widthPx,
                    photo.heightPx,
                    formatBytes(photo.draft.sizeBytes),
                ),
                style = MaterialTheme.typography.labelMedium,
                color = Cream,
                modifier = Modifier.testTag("photo_preview_meta"),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = androidx.compose.ui.res.stringResource(R.string.photo_preview_note),
                style = MaterialTheme.typography.bodySmall,
                color = Sand,
            )
            Spacer(Modifier.height(16.dp))
            if (option != null && option.isAvailable) {
                if (option.isTestOnly) {
                    Text(
                        text = "TEST-ONLY FIXTURE · NOT AN OFFICIAL EFFECT",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.0.sp),
                        color = Coral,
                        modifier = Modifier.testTag("test_fixture_badge"),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = option.provenance ?: option.statusReason ?: "Validation fixture only",
                        style = MaterialTheme.typography.bodySmall,
                        color = CreamDim,
                    )
                    Spacer(Modifier.height(10.dp))
                }
                Button(
                    onClick = onStartProcessing,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Lime,
                        contentColor = Ink,
                    ),
                    shape = RoundedCornerShape(18.dp),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .testTag("process_button"),
                ) {
                    Text(
                        text = if (option.isTestOnly) {
                            "Process test fixture (validation only)"
                        } else {
                            androidx.compose.ui.res.stringResource(
                                R.string.local_process_with,
                                effect.displayName,
                            )
                        },
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = androidx.compose.ui.res.stringResource(R.string.local_process_caption),
                    style = MaterialTheme.typography.bodySmall,
                    color = CreamDim,
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Cream.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, Cream.copy(alpha = 0.16f)),
                    modifier = Modifier.fillMaxWidth().testTag("process_disabled"),
                ) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Text(
                            text = androidx.compose.ui.res.stringResource(R.string.local_process_disabled_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = Cream.copy(alpha = 0.75f),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = option?.statusReason
                                ?: androidx.compose.ui.res.stringResource(R.string.local_process_disabled_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = CreamDim,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = androidx.compose.ui.res.stringResource(R.string.local_official_disabled),
                    style = MaterialTheme.typography.bodySmall,
                    color = CreamDim,
                )
            }
            Spacer(Modifier.height(10.dp))
            TextButton(
                onClick = onChooseAnother,
                modifier = Modifier
                    .sizeIn(minHeight = 48.dp)
                    .testTag("choose_another_button"),
            ) {
                Text(
                    text = androidx.compose.ui.res.stringResource(R.string.choose_another),
                    color = Lime,
                    style = MaterialTheme.typography.titleSmall,
                )
            }
        }
    }
}

@Composable
private fun LocalProcessingCard(
    stage: PipelineStage,
    onCancelProcessing: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = InkRaised,
        border = BorderStroke(1.dp, Lime.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth().testTag("local_processing_card"),
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = Lime,
                    trackColor = Cream.copy(alpha = 0.12f),
                    strokeWidth = 2.5.dp,
                )
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(
                        text = androidx.compose.ui.res.stringResource(R.string.local_stage_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = Cream,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = stageLabel(stage),
                        style = MaterialTheme.typography.bodySmall,
                        color = CreamDim,
                        modifier = Modifier.testTag("local_stage_text"),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            TextButton(
                onClick = onCancelProcessing,
                modifier = Modifier
                    .sizeIn(minHeight = 48.dp)
                    .testTag("cancel_processing_button"),
            ) {
                Text(
                    text = androidx.compose.ui.res.stringResource(R.string.local_cancel),
                    color = Coral,
                    style = MaterialTheme.typography.titleSmall,
                )
            }
        }
    }
}

@Composable
private fun stageLabel(stage: PipelineStage): String = when (stage) {
    PipelineStage.LoadingAssets -> androidx.compose.ui.res.stringResource(R.string.local_stage_loading_assets)
    PipelineStage.Detecting -> androidx.compose.ui.res.stringResource(R.string.local_stage_detecting)
    is PipelineStage.SwappingFace -> androidx.compose.ui.res.stringResource(
        R.string.local_stage_swapping,
        stage.index,
        stage.total,
    )
    is PipelineStage.BlendingFace -> androidx.compose.ui.res.stringResource(
        R.string.local_stage_blending,
        stage.index,
        stage.total,
    )
    PipelineStage.Saving -> androidx.compose.ui.res.stringResource(R.string.local_stage_saving)
}

@Composable
private fun ResultCard(
    result: ProcessedPhoto,
    saveState: ResultSaveState,
    onSaveResult: () -> Unit,
    onShareResult: () -> Unit,
    onChooseAnother: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = InkRaised,
        border = BorderStroke(1.dp, Lime.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth().testTag("local_result_card"),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                text = androidx.compose.ui.res.stringResource(R.string.local_result_title),
                style = MaterialTheme.typography.labelMedium,
                color = Lime,
            )
            if (result.isTestOnly) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "TEST-ONLY FIXTURE · NOT AN OFFICIAL EFFECT",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.0.sp),
                    color = Coral,
                    modifier = Modifier.testTag("result_test_fixture_badge"),
                )
            }
            Spacer(Modifier.height(12.dp))
            LocalFilePreviewImage(
                path = result.localPath,
                widthPx = result.width,
                heightPx = result.height,
                contentDescription = androidx.compose.ui.res.stringResource(
                    R.string.local_result_preview_description,
                ),
                containerTag = "result_preview",
                imageTag = "result_preview_image",
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "${result.width} × ${result.height} · ${result.effectId}",
                style = MaterialTheme.typography.labelMedium,
                color = Cream,
                modifier = Modifier.testTag("result_meta"),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = androidx.compose.ui.res.stringResource(
                    R.string.local_result_counts,
                    result.facesDetected,
                    result.facesSwapped,
                    result.facesRejected,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = CreamDim,
                modifier = Modifier.testTag("result_counts"),
            )
            if (result.rejectionReasons.isNotEmpty()) {
                val labels = ArrayList<String>()
                for (reason in result.rejectionReasons.distinct()) {
                    labels.add(rejectionLabel(reason))
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = androidx.compose.ui.res.stringResource(R.string.local_result_rejected_reasons) +
                        ": " + labels.joinToString(),
                    style = MaterialTheme.typography.bodySmall,
                    color = CreamDim,
                )
            }
            if (result.warnings.isNotEmpty()) {
                val labels = ArrayList<String>()
                for (warning in result.warnings.distinct()) {
                    labels.add(warningLabel(warning))
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = labels.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = Sand,
                    modifier = Modifier.testTag("result_warnings"),
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = androidx.compose.ui.res.stringResource(R.string.local_result_review_note),
                style = MaterialTheme.typography.bodySmall,
                color = CreamDim,
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onSaveResult,
                enabled = saveState !is ResultSaveState.Saving && saveState !is ResultSaveState.Saved,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Lime,
                    contentColor = Ink,
                    disabledContainerColor = Lime.copy(alpha = 0.35f),
                    disabledContentColor = Ink.copy(alpha = 0.6f),
                ),
                shape = RoundedCornerShape(18.dp),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .testTag("save_result_button"),
            ) {
                Text(
                    text = when (saveState) {
                        is ResultSaveState.Saving -> androidx.compose.ui.res.stringResource(R.string.local_saving)
                        is ResultSaveState.Saved -> androidx.compose.ui.res.stringResource(R.string.local_saved)
                        else -> androidx.compose.ui.res.stringResource(R.string.local_save_result)
                    },
                    style = MaterialTheme.typography.titleSmall,
                )
            }
            when (saveState) {
                is ResultSaveState.Saved -> {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = saveState.location,
                        style = MaterialTheme.typography.bodySmall,
                        color = Lime,
                        modifier = Modifier.testTag("result_save_status"),
                    )
                }
                is ResultSaveState.Failed -> {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = localErrorMessage(saveState.error),
                        style = MaterialTheme.typography.bodySmall,
                        color = Coral,
                        modifier = Modifier.testTag("result_save_error"),
                    )
                }
                else -> Unit
            }
            Spacer(Modifier.height(10.dp))
            Surface(
                onClick = onShareResult,
                shape = RoundedCornerShape(KirkifyRadius.medium),
                color = InkSoft,
                contentColor = Cream,
                border = BorderStroke(1.dp, Line),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .testTag("share_result_button"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = androidx.compose.ui.res.stringResource(R.string.local_share_result),
                        style = MaterialTheme.typography.titleSmall,
                        color = Cream,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            TextButton(
                onClick = onChooseAnother,
                modifier = Modifier
                    .sizeIn(minHeight = 48.dp)
                    .testTag("choose_another_button"),
            ) {
                Text(
                    text = androidx.compose.ui.res.stringResource(R.string.choose_another),
                    color = Lime,
                    style = MaterialTheme.typography.titleSmall,
                )
            }
        }
    }
}

@Composable
private fun LocalErrorCard(
    error: LocalProcessingError,
    onRetry: () -> Unit,
) {
    Column {
        ErrorPanel(
            title = androidx.compose.ui.res.stringResource(R.string.local_error_title),
            message = localErrorMessage(error),
            tag = "local_error",
            retryable = false,
        )
        if (localErrorIsRetryable(error)) {
            Spacer(Modifier.height(6.dp))
            TextButton(
                onClick = onRetry,
                modifier = Modifier
                    .sizeIn(minHeight = 48.dp)
                    .testTag("retry_processing_button"),
            ) {
                Text(
                    text = androidx.compose.ui.res.stringResource(R.string.local_retry),
                    color = Lime,
                    style = MaterialTheme.typography.titleSmall,
                )
            }
        }
    }
}

@Composable
private fun PhotoPreviewImage(photo: PreparedPhoto) {
    LocalFilePreviewImage(
        path = photo.localPath,
        widthPx = photo.widthPx,
        heightPx = photo.heightPx,
        contentDescription = androidx.compose.ui.res.stringResource(
            R.string.photo_preview_content_description,
        ),
        containerTag = "photo_preview",
        imageTag = "photo_preview_image",
    )
}

@Composable
private fun LocalFilePreviewImage(
    path: String,
    widthPx: Int,
    heightPx: Int,
    contentDescription: String,
    containerTag: String,
    imageTag: String,
) {
    var bitmap by remember(path) { mutableStateOf<Bitmap?>(null) }
    var failed by remember(path) { mutableStateOf(false) }

    val decodeDispatcher = LocalPhotoPreviewDecodeDispatcher.current
    LaunchedEffect(path) {
        val decoded = withContext(decodeDispatcher) {
            PhotoPreviewDecoder.decode(path)
        }
        if (!isActive) {
            decoded?.recycle()
            return@LaunchedEffect
        }
        bitmap = decoded
        failed = decoded == null
    }

    DisposableEffect(path) {
        onDispose {
            bitmap?.recycle()
            bitmap = null
        }
    }

    val ratio = if (heightPx > 0) {
        widthPx.toFloat() / heightPx.toFloat()
    } else {
        1f
    }
    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth().testTag(containerTag),
    ) {
        val maxHeight = 380.dp
        val displayWidth = minOf(maxWidth, maxHeight * ratio)
        val displayHeight = displayWidth / ratio
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            val current = bitmap
            if (current != null) {
                val imageBitmap = remember(current) { current.asImageBitmap() }
                Image(
                    bitmap = imageBitmap,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .width(displayWidth)
                        .height(displayHeight)
                        .clip(RoundedCornerShape(18.dp))
                        .testTag(imageTag),
                )
            } else {
                Box(
                    modifier = Modifier
                        .width(displayWidth)
                        .height(displayHeight)
                        .clip(RoundedCornerShape(18.dp))
                        .background(InkSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    if (failed) {
                        Text(
                            text = androidx.compose.ui.res.stringResource(
                                R.string.photo_preview_unavailable,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = CreamDim,
                        )
                    } else {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Lime,
                            strokeWidth = 2.dp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ErrorPanel(
    title: String,
    message: String,
    tag: String,
    retryable: Boolean,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Coral.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, Coral.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth().testTag(tag),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .background(Coral.copy(alpha = 0.16f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                InfoGlyph(color = Coral, modifier = Modifier.size(17.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = Cream,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = CreamDim,
                )
                if (retryable) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = androidx.compose.ui.res.stringResource(R.string.photo_error_try_another),
                        style = MaterialTheme.typography.labelSmall,
                        color = Lime,
                    )
                }
            }
        }
    }
}

@Composable
private fun selectionErrorMessage(error: com.ghostalex07.kirkify.domain.photo.PhotoSelectionError): String =
    androidx.compose.ui.res.stringResource(
        when (error) {
            com.ghostalex07.kirkify.domain.photo.PhotoSelectionError.PickerUnavailable ->
                R.string.photo_selection_picker_unavailable
            com.ghostalex07.kirkify.domain.photo.PhotoSelectionError.CameraUnavailable ->
                R.string.photo_selection_camera_unavailable
            com.ghostalex07.kirkify.domain.photo.PhotoSelectionError.CaptureStorageUnavailable ->
                R.string.photo_selection_storage_unavailable
        },
    )

@Composable
private fun preparationErrorMessage(error: PhotoPreparationError): String =
    androidx.compose.ui.res.stringResource(
        when (error) {
            PhotoPreparationError.SourceUnavailable -> R.string.photo_error_source_unavailable
            PhotoPreparationError.EmptyImage -> R.string.photo_error_empty
            PhotoPreparationError.UnsupportedFormat -> R.string.photo_error_unsupported
            PhotoPreparationError.InvalidImage -> R.string.photo_error_invalid
            PhotoPreparationError.ImageDimensionsTooLarge -> R.string.photo_error_dimensions
            PhotoPreparationError.HeicConversionFailed -> R.string.photo_error_heic
            PhotoPreparationError.CannotFitSizeLimit -> R.string.photo_error_size_limit
            PhotoPreparationError.StorageError -> R.string.photo_error_storage
        },
    )

@Composable
private fun localErrorMessage(error: LocalProcessingError): String =
    androidx.compose.ui.res.stringResource(
        when (error) {
            LocalProcessingError.ModelNotConfigured -> R.string.local_error_model_not_configured
            is LocalProcessingError.ModelMissing -> R.string.local_error_model_missing
            is LocalProcessingError.ModelUnreadable,
            is LocalProcessingError.ModelSizeMismatch,
            is LocalProcessingError.ModelIntegrityMismatch,
            -> R.string.local_error_model_integrity
            is LocalProcessingError.InsufficientStorage,
            is LocalProcessingError.StorageFailure,
            -> R.string.local_error_storage
            is LocalProcessingError.ResultMissing -> R.string.local_error_result_missing
            is LocalProcessingError.RuntimeInitializationFailed,
            is LocalProcessingError.ModelLoadFailed,
            -> R.string.local_error_runtime
            LocalProcessingError.SessionClosed -> R.string.local_error_session_closed
            is LocalProcessingError.InvalidManifest -> R.string.local_error_invalid_manifest
            is LocalProcessingError.InvalidInput -> R.string.local_error_invalid_input
            LocalProcessingError.EffectUnavailable -> R.string.local_error_effect_unavailable
            LocalProcessingError.NoFacesDetected -> R.string.local_error_no_faces
            is LocalProcessingError.NoUsableFace -> R.string.local_error_no_usable_face
            is LocalProcessingError.DetectorFailed -> R.string.local_error_detector
            is LocalProcessingError.AlignmentFailed -> R.string.local_error_alignment
            is LocalProcessingError.InferenceFailed -> R.string.local_error_inference
            LocalProcessingError.OutOfMemory -> R.string.local_error_oom
            is LocalProcessingError.ProcessingFailed -> R.string.local_error_processing_failed
        },
    )

private fun localErrorIsRetryable(error: LocalProcessingError): Boolean = when (error) {
    is LocalProcessingError.InsufficientStorage,
    is LocalProcessingError.StorageFailure,
    is LocalProcessingError.DetectorFailed,
    is LocalProcessingError.AlignmentFailed,
    is LocalProcessingError.InferenceFailed,
    is LocalProcessingError.ProcessingFailed,
    -> true
    else -> false
}

@Composable
private fun rejectionLabel(reason: FaceRejectReason): String =
    androidx.compose.ui.res.stringResource(
        when (reason) {
            FaceRejectReason.STRONG_PROFILE -> R.string.face_reject_strong_profile
            FaceRejectReason.FACE_TOO_SMALL -> R.string.face_reject_too_small
            FaceRejectReason.BORDER_CROP -> R.string.face_reject_border
            FaceRejectReason.DEGENERATE_ALIGNMENT -> R.string.face_reject_degenerate
            FaceRejectReason.ALIGNMENT_FAILED -> R.string.face_reject_alignment
            FaceRejectReason.INFERENCE_FAILED -> R.string.face_reject_inference
            FaceRejectReason.BLEND_FAILED -> R.string.face_reject_blend
        },
    )

@Composable
private fun warningLabel(warning: FaceWarning): String =
    androidx.compose.ui.res.stringResource(
        when (warning) {
            FaceWarning.MODERATE_YAW -> R.string.face_warning_moderate_yaw
            FaceWarning.SMALL_FACE_OR_LOW_RESOLUTION -> R.string.face_warning_small
            FaceWarning.BORDER_CROP -> R.string.face_warning_border
            FaceWarning.MANUAL_REVIEW_RECOMMENDED -> R.string.face_warning_manual_review
        },
    )

private fun formatBytes(bytes: Long): String {
    val mib = 1024.0 * 1024.0
    return if (bytes >= mib.toLong()) {
        String.format(Locale.US, "%.1f MB", bytes / mib)
    } else {
        String.format(Locale.US, "%.0f KB", maxOf(1.0, bytes / 1024.0))
    }
}

@Composable
private fun PhotoCallToAction(
    state: CastingUiState,
    onChoosePhoto: () -> Unit,
    onGallery: () -> Unit,
    onCamera: () -> Unit,
) {
    val busy = state.pickerState is PhotoPickerState.Awaiting ||
        state.processingState is ProcessingState.LocalProcessing
    val hasPreview = state.processingState is ProcessingState.Preview ||
        state.processingState is ProcessingState.Completed ||
        state.processingState is ProcessingState.LocalProcessing ||
        state.processingState is ProcessingState.LocalError
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = Cream,
        contentColor = Ink,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("photo_cta"),
    ) {
        Column(Modifier.padding(20.dp)) {
            Text(
                text = androidx.compose.ui.res.stringResource(R.string.cta_section).uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = Ink.copy(alpha = 0.60f),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = androidx.compose.ui.res.stringResource(R.string.choose_photo),
                style = MaterialTheme.typography.headlineSmall,
                color = Ink,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = androidx.compose.ui.res.stringResource(R.string.cta_note),
                style = MaterialTheme.typography.bodyMedium,
                color = Ink.copy(alpha = 0.68f),
            )
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = onChoosePhoto,
                enabled = !busy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Ink,
                    contentColor = Cream,
                    disabledContainerColor = Ink.copy(alpha = 0.35f),
                    disabledContentColor = Cream.copy(alpha = 0.6f),
                ),
                shape = RoundedCornerShape(KirkifyRadius.medium),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 58.dp)
                    .testTag("choose_photo_button"),
            ) {
                Text(
                    text = androidx.compose.ui.res.stringResource(
                        if (hasPreview) R.string.choose_another else R.string.choose_photo,
                    ),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.weight(1f))
                ArrowRightGlyph(color = Lime)
            }
            Spacer(Modifier.height(12.dp))
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val stackSources = maxWidth < 270.dp || LocalDensity.current.fontScale >= 1.3f
                val gallery: @Composable (Modifier) -> Unit = { modifier ->
                    SourceCard(
                        label = androidx.compose.ui.res.stringResource(R.string.gallery),
                        hint = androidx.compose.ui.res.stringResource(R.string.gallery_picker_hint),
                        contentDescription = androidx.compose.ui.res.stringResource(
                            R.string.content_description_gallery,
                        ),
                        onClick = onGallery,
                        enabled = !busy,
                        icon = { PhotoGlyph(color = Ink) },
                        modifier = modifier.testTag("gallery_action"),
                    )
                }
                val camera: @Composable (Modifier) -> Unit = { modifier ->
                    SourceCard(
                        label = androidx.compose.ui.res.stringResource(R.string.camera),
                        hint = androidx.compose.ui.res.stringResource(R.string.camera_intent_hint),
                        contentDescription = androidx.compose.ui.res.stringResource(
                            R.string.content_description_camera,
                        ),
                        onClick = onCamera,
                        enabled = !busy,
                        icon = { CameraGlyph(color = Ink) },
                        modifier = modifier.testTag("camera_action"),
                    )
                }
                if (stackSources) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        gallery(Modifier.fillMaxWidth())
                        camera(Modifier.fillMaxWidth())
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        gallery(Modifier.weight(1f))
                        camera(Modifier.weight(1f))
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = androidx.compose.ui.res.stringResource(R.string.source_available_later),
                style = MaterialTheme.typography.labelSmall,
                color = Ink.copy(alpha = 0.70f),
            )
        }
    }
}

@Composable
private fun SourceCard(
    label: String,
    hint: String,
    contentDescription: String,
    onClick: () -> Unit,
    enabled: Boolean,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(KirkifyRadius.small + 2.dp),
        color = Ink.copy(alpha = if (enabled) 0.055f else 0.03f),
        contentColor = Ink,
        border = BorderStroke(1.dp, Ink.copy(alpha = 0.16f)),
        modifier = modifier
            .heightIn(min = 64.dp)
            .semantics { this.contentDescription = contentDescription },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icon()
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    color = Ink,
                    maxLines = 1,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = hint,
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                    color = Ink.copy(alpha = 0.70f),
                    maxLines = 2,
                )
            }
        }
    }
}

@Composable
private fun LocalProcessingNotice() {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = InkRaised,
        border = BorderStroke(1.dp, Line),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("local_notice"),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            Box(
                Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(Lime),
            )
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(Lime.copy(alpha = 0.12f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    InfoGlyph(color = Lime, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = androidx.compose.ui.res.stringResource(R.string.local_notice_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = Cream,
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = androidx.compose.ui.res.stringResource(R.string.local_notice_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = CreamDim,
                    )
                }
            }
        }
    }
}
