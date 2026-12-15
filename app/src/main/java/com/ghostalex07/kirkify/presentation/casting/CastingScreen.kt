package com.ghostalex07.kirkify.presentation.casting

import android.graphics.Bitmap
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
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ghostalex07.kirkify.data.photo.PhotoPreviewDecoder
import com.ghostalex07.kirkify.R
import com.ghostalex07.kirkify.core.designsystem.ArrowRightGlyph
import com.ghostalex07.kirkify.core.designsystem.CameraGlyph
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
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.collectLatest

@Composable
fun CastingRoute(
    photoPreparer: PhotoPreparer,
    cameraCaptureStore: CameraCaptureStore,
    onOpenAbout: () -> Unit,
    viewModel: CastingViewModel = viewModel(
        factory = CastingViewModel.factory(photoPreparer, cameraCaptureStore),
    ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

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
) {
    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { padding ->
        StudioBackground {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(
                            WindowInsetsSides.Horizontal,
                        ),
                    )
                    .padding(horizontal = 20.dp),
            ) {
                Spacer(Modifier.height(14.dp))
                BrandHeader(onOpenAbout = onOpenAbout)
                Spacer(Modifier.height(38.dp))
                Hero()
                Spacer(Modifier.height(36.dp))
                EffectPicker(
                    selected = state.selectedEffect,
                    onEffectSelected = onEffectSelected,
                )
                Spacer(Modifier.height(18.dp))
                SelectedEffectCard(effect = state.selectedEffect)
                Spacer(Modifier.height(34.dp))
                PhotoWorkspace(state = state, onChooseAnother = onChoosePhoto)
                Spacer(Modifier.height(18.dp))
                PhotoCallToAction(
                    state = state,
                    onChoosePhoto = onChoosePhoto,
                    onGallery = onGallery,
                    onCamera = onCamera,
                )
                Spacer(Modifier.height(16.dp))
                RemoteProcessingNotice()
                Spacer(Modifier.height(28.dp))
                Text(
                    text = androidx.compose.ui.res.stringResource(R.string.footer_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = Sand,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(34.dp))
            }
        }
    }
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
private fun Hero() {
    Column {
        Text(
            text = androidx.compose.ui.res.stringResource(R.string.home_eyebrow),
            style = MaterialTheme.typography.labelMedium,
            color = Lime,
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = androidx.compose.ui.res.stringResource(R.string.home_headline),
            style = MaterialTheme.typography.displayLarge,
            color = Cream,
            modifier = Modifier.testTag("home_headline"),
        )
        Spacer(Modifier.height(18.dp))
        Text(
            text = androidx.compose.ui.res.stringResource(R.string.home_subhead),
            style = MaterialTheme.typography.bodyLarge,
            color = CreamDim,
            modifier = Modifier.fillMaxWidth(0.94f),
        )
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetaPill("13 CASTINGS", Lime)
            MetaPill("01 PHOTO", CreamDim)
            MetaPill("REMOTE", Coral)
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
    selected: Effect,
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
        Spacer(Modifier.height(16.dp))
        BoxWithConstraints {
            val columns = when {
                maxWidth >= 840.dp -> 5
                maxWidth >= 560.dp -> 4
                else -> 3
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                EffectCatalog.all.chunked(columns).forEachIndexed { rowIndex, row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        row.forEachIndexed { colIndex, effect ->
                            val index = rowIndex * columns + colIndex
                            EffectTile(
                                effect = effect,
                                index = index,
                                selected = effect.id == selected.id,
                                onClick = { onEffectSelected(effect) },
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
    }
}

@Composable
private fun EffectTile(
    effect: Effect,
    index: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressedScale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = tween(durationMillis = 90),
        label = "effectTilePress",
    )
    val background by animateColorAsState(
        targetValue = if (selected) Lime else InkRaised,
        animationSpec = tween(durationMillis = 180),
        label = "effectTileBackground",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) Ink else Cream,
        animationSpec = tween(durationMillis = 180),
        label = "effectTileContent",
    )
    val accent = when (index % 3) {
        0 -> Coral
        1 -> CreamDim
        else -> Sand
    }
    val shape = RoundedCornerShape(20.dp)
    val stateLabel = androidx.compose.ui.res.stringResource(
        if (selected) R.string.effect_selected_state else R.string.effect_not_selected_state,
    )
    val tileDescription = androidx.compose.ui.res.stringResource(
        R.string.effect_tile_description,
        effect.displayName,
        index + 1,
        EffectCatalog.all.size,
    )

    Column(
        modifier = modifier
            .heightIn(min = 142.dp)
            .graphicsLayer {
                scaleX = pressedScale
                scaleY = pressedScale
            }
            .then(
                if (selected) {
                    Modifier.shadow(
                        elevation = 14.dp,
                        shape = shape,
                        ambientColor = Lime.copy(alpha = 0.5f),
                        spotColor = Lime.copy(alpha = 0.5f),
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
            .padding(11.dp),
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
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .background(Ink, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    CheckGlyph(color = Lime, modifier = Modifier.size(10.dp))
                }
            } else {
                Box(Modifier.size(5.dp).background(accent, CircleShape))
            }
        }
        FaceMark(
            seed = index,
            color = if (selected) Ink.copy(alpha = 0.86f) else accent,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
        )
        Column {
            Text(
                text = effect.displayName,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 13.sp,
                    lineHeight = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = contentColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = effect.id.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 8.5.sp,
                    letterSpacing = 0.9.sp,
                ),
                color = if (selected) Ink.copy(alpha = 0.58f) else Sand,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SelectedEffectCard(effect: Effect) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = InkRaised,
        border = BorderStroke(1.dp, Lime.copy(alpha = 0.55f)),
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
                    .background(Lime.copy(alpha = 0.10f), RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center,
            ) {
                FaceMark(
                    seed = EffectCatalog.all.indexOfFirst { it.id == effect.id }.coerceAtLeast(0),
                    color = Lime,
                    modifier = Modifier.size(38.dp),
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = androidx.compose.ui.res.stringResource(R.string.selected_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = Lime,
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
                        color = Cream,
                        modifier = Modifier.testTag("selected_effect_name"),
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "${androidx.compose.ui.res.stringResource(R.string.effect_id_label)} · ${effect.id}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Sand,
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${EffectCatalog.all.indexOfFirst { it.id == effect.id } + 1}".padStart(2, '0'),
                    style = MaterialTheme.typography.headlineLarge,
                    color = Lime.copy(alpha = 0.9f),
                )
                Text(
                    text = "/ 13",
                    style = MaterialTheme.typography.labelSmall,
                    color = Sand,
                )
            }
        }
    }
}

@Composable
private fun PhotoWorkspace(
    state: CastingUiState,
    onChooseAnother: () -> Unit,
) {
    val hasPickerContent = state.pickerState !is PhotoPickerState.Idle
    val hasProcessingContent = when (state.processingState) {
        is ProcessingState.PreparingImage,
        is ProcessingState.Preview,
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
                onChooseAnother = onChooseAnother,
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
    onChooseAnother: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = InkRaised,
        border = BorderStroke(1.dp, Lime.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth().testTag("photo_preview_card"),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                text = androidx.compose.ui.res.stringResource(R.string.photo_preview_title).uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = Lime,
            )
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
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Cream.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, Cream.copy(alpha = 0.16f)),
                modifier = Modifier.fillMaxWidth().testTag("process_placeholder"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = androidx.compose.ui.res.stringResource(
                            R.string.photo_process_placeholder,
                            effect.displayName,
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        color = Cream.copy(alpha = 0.55f),
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = androidx.compose.ui.res.stringResource(R.string.photo_process_phase4),
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                        color = Coral,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = androidx.compose.ui.res.stringResource(R.string.photo_process_caption),
                style = MaterialTheme.typography.bodySmall,
                color = CreamDim,
            )
            Spacer(Modifier.height(10.dp))
            TextButton(
                onClick = onChooseAnother,
                modifier = Modifier.testTag("choose_another_button"),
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
private fun PhotoPreviewImage(photo: PreparedPhoto) {
    var bitmap by remember(photo.localPath) { mutableStateOf<Bitmap?>(null) }
    var failed by remember(photo.localPath) { mutableStateOf(false) }

    LaunchedEffect(photo.localPath) {
        val decoded = withContext(Dispatchers.Default) {
            PhotoPreviewDecoder.decode(photo.localPath)
        }
        if (!isActive) {
            decoded?.recycle()
            return@LaunchedEffect
        }
        bitmap = decoded
        failed = decoded == null
    }

    DisposableEffect(photo.localPath) {
        onDispose {
            bitmap?.recycle()
            bitmap = null
        }
    }

    val ratio = if (photo.heightPx > 0) {
        photo.widthPx.toFloat() / photo.heightPx.toFloat()
    } else {
        1f
    }
    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth().testTag("photo_preview"),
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
                    contentDescription = androidx.compose.ui.res.stringResource(
                        R.string.photo_preview_content_description,
                    ),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .width(displayWidth)
                        .height(displayHeight)
                        .clip(RoundedCornerShape(18.dp))
                        .testTag("photo_preview_image"),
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
    val busy = state.pickerState is PhotoPickerState.Awaiting
    val hasPreview = state.processingState is ProcessingState.Preview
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
            Spacer(Modifier.height(8.dp))
            Text(
                text = androidx.compose.ui.res.stringResource(R.string.choose_photo),
                style = MaterialTheme.typography.headlineMedium,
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
                shape = RoundedCornerShape(18.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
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
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SourceCard(
                    label = androidx.compose.ui.res.stringResource(R.string.gallery),
                    hint = androidx.compose.ui.res.stringResource(R.string.gallery_picker_hint),
                    contentDescription = androidx.compose.ui.res.stringResource(
                        R.string.content_description_gallery,
                    ),
                    onClick = onGallery,
                    enabled = !busy,
                    icon = { PhotoGlyph(color = Ink) },
                    modifier = Modifier.weight(1f).testTag("gallery_action"),
                )
                SourceCard(
                    label = androidx.compose.ui.res.stringResource(R.string.camera),
                    hint = androidx.compose.ui.res.stringResource(R.string.camera_intent_hint),
                    contentDescription = androidx.compose.ui.res.stringResource(
                        R.string.content_description_camera,
                    ),
                    onClick = onCamera,
                    enabled = !busy,
                    icon = { CameraGlyph(color = Ink) },
                    modifier = Modifier.weight(1f).testTag("camera_action"),
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = androidx.compose.ui.res.stringResource(R.string.source_available_later),
                style = MaterialTheme.typography.labelSmall,
                color = Ink.copy(alpha = 0.52f),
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
        shape = RoundedCornerShape(16.dp),
        color = Ink.copy(alpha = if (enabled) 0.055f else 0.03f),
        contentColor = Ink,
        border = BorderStroke(1.dp, Ink.copy(alpha = 0.16f)),
        modifier = modifier
            .height(64.dp)
            .semantics { this.contentDescription = contentDescription },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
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
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 8.sp,
                        letterSpacing = 1.0.sp,
                    ),
                    color = Ink.copy(alpha = 0.5f),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun RemoteProcessingNotice() {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = InkRaised,
        border = BorderStroke(1.dp, Line),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("remote_notice"),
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
                    .background(Coral),
            )
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(Coral.copy(alpha = 0.12f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    InfoGlyph(color = Coral, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = androidx.compose.ui.res.stringResource(R.string.remote_notice_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = Cream,
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = androidx.compose.ui.res.stringResource(R.string.remote_notice_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = CreamDim,
                    )
                }
            }
        }
    }
}
