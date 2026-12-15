package com.ghostalex07.kirkify.presentation.casting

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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
import kotlinx.coroutines.flow.collectLatest

@Composable
fun CastingRoute(
    onOpenAbout: () -> Unit,
    viewModel: CastingViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val photoMessage = androidx.compose.ui.res.stringResource(R.string.msg_photo_later)

    LaunchedEffect(viewModel, photoMessage) {
        viewModel.events.collectLatest { event ->
            val message = when (event) {
                CastingEvent.PhotoSelectionDeferred,
                CastingEvent.GalleryDeferred,
                CastingEvent.CameraDeferred,
                -> photoMessage
            }
            snackbarHostState.showSnackbar(message)
        }
    }

    CastingScreen(
        state = state,
        snackbarHostState = snackbarHostState,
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
    snackbarHostState: SnackbarHostState,
    onEffectSelected: (Effect) -> Unit,
    onChoosePhoto: () -> Unit,
    onGallery: () -> Unit,
    onCamera: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = InkSoft,
                    contentColor = Cream,
                    actionColor = Lime,
                    shape = RoundedCornerShape(16.dp),
                )
            }
        },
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
                PhotoCallToAction(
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
private fun PhotoCallToAction(
    onChoosePhoto: () -> Unit,
    onGallery: () -> Unit,
    onCamera: () -> Unit,
) {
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
                colors = ButtonDefaults.buttonColors(
                    containerColor = Ink,
                    contentColor = Cream,
                ),
                shape = RoundedCornerShape(18.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .testTag("choose_photo_button"),
            ) {
                Text(
                    text = androidx.compose.ui.res.stringResource(R.string.choose_photo),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.weight(1f))
                ArrowRightGlyph(color = Lime)
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SourceCard(
                    label = androidx.compose.ui.res.stringResource(R.string.gallery),
                    contentDescription = androidx.compose.ui.res.stringResource(
                        R.string.content_description_gallery,
                    ),
                    onClick = onGallery,
                    icon = { PhotoGlyph(color = Ink) },
                    modifier = Modifier.weight(1f).testTag("gallery_action"),
                )
                SourceCard(
                    label = androidx.compose.ui.res.stringResource(R.string.camera),
                    contentDescription = androidx.compose.ui.res.stringResource(
                        R.string.content_description_camera,
                    ),
                    onClick = onCamera,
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
    contentDescription: String,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = Ink.copy(alpha = 0.055f),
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
                    text = androidx.compose.ui.res.stringResource(R.string.soon),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 8.sp,
                        letterSpacing = 1.2.sp,
                    ),
                    color = Coral,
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
