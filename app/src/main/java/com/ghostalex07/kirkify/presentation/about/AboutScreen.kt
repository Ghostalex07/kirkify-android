package com.ghostalex07.kirkify.presentation.about

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ghostalex07.kirkify.BuildConfig
import com.ghostalex07.kirkify.R
import com.ghostalex07.kirkify.core.designsystem.BackGlyph
import com.ghostalex07.kirkify.core.designsystem.Coral
import com.ghostalex07.kirkify.core.designsystem.Cream
import com.ghostalex07.kirkify.core.designsystem.CreamDim
import com.ghostalex07.kirkify.core.designsystem.Ink
import com.ghostalex07.kirkify.core.designsystem.InkRaised
import com.ghostalex07.kirkify.core.designsystem.Lime
import com.ghostalex07.kirkify.core.designsystem.Line
import com.ghostalex07.kirkify.core.designsystem.Sand
import com.ghostalex07.kirkify.core.designsystem.StudioBackground
import com.ghostalex07.kirkify.core.server.ServerConfig
import com.ghostalex07.kirkify.core.server.ServerEndpoint

@Composable
fun AboutRoute(
    serverConfig: ServerConfig,
    onBack: () -> Unit,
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
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal),
                    )
                    .padding(horizontal = 20.dp),
            ) {
                Spacer(Modifier.height(14.dp))
                AboutTopBar(onBack = onBack)
                Spacer(Modifier.height(34.dp))
                AboutHero()
                Spacer(Modifier.height(32.dp))
                VersionBlock()
                SectionDivider()
                AboutSection(
                    title = androidx.compose.ui.res.stringResource(R.string.about_remote_title),
                    body = androidx.compose.ui.res.stringResource(R.string.about_remote_body),
                )
                SectionDivider()
                AboutSection(
                    title = androidx.compose.ui.res.stringResource(R.string.about_privacy_title),
                    body = androidx.compose.ui.res.stringResource(R.string.about_privacy_body),
                )
                Spacer(Modifier.height(12.dp))
                PendingNotice()
                SectionDivider()
                AboutSection(
                    title = androidx.compose.ui.res.stringResource(R.string.about_phase_title),
                    body = androidx.compose.ui.res.stringResource(R.string.about_phase_body),
                )
                SectionDivider()
                CreditsBlock()
                SectionDivider()
                BackendBlock(serverConfig = serverConfig)
                Spacer(Modifier.height(32.dp))
                Text(
                    text = androidx.compose.ui.res.stringResource(R.string.about_footer),
                    style = MaterialTheme.typography.bodySmall,
                    color = Sand,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(36.dp))
            }
        }
    }
}

@Composable
private fun AboutTopBar(onBack: () -> Unit) {
    val backDescription = androidx.compose.ui.res.stringResource(R.string.content_description_back)
    Row(
        modifier = Modifier.fillMaxWidth().testTag("about_top_bar"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            onClick = onBack,
            shape = CircleShape,
            color = InkRaised,
            contentColor = Cream,
            border = BorderStroke(1.dp, Line),
            modifier = Modifier
                .size(48.dp)
                .testTag("back_button")
                .semantics {
                    contentDescription = backDescription
                },
        ) {
            Box(contentAlignment = Alignment.Center) {
                BackGlyph(modifier = Modifier.size(22.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                text = androidx.compose.ui.res.stringResource(R.string.brand_wordmark),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                ),
                color = Cream,
            )
            Text(
                text = androidx.compose.ui.res.stringResource(R.string.about_title),
                style = MaterialTheme.typography.labelSmall,
                color = Sand,
            )
        }
    }
}

@Composable
private fun AboutHero() {
    Column {
        Text(
            text = androidx.compose.ui.res.stringResource(R.string.about_eyebrow),
            style = MaterialTheme.typography.labelMedium,
            color = Lime,
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = androidx.compose.ui.res.stringResource(R.string.about_headline),
            style = MaterialTheme.typography.displayMedium,
            color = Cream,
            modifier = Modifier.semantics { heading() }.testTag("about_headline"),
        )
        Spacer(Modifier.height(18.dp))
        Text(
            text = androidx.compose.ui.res.stringResource(R.string.about_intro),
            style = MaterialTheme.typography.bodyLarge,
            color = CreamDim,
        )
    }
}

@Composable
private fun VersionBlock() {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = InkRaised,
        border = BorderStroke(1.dp, Line),
        modifier = Modifier.fillMaxWidth().testTag("version_block"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = androidx.compose.ui.res.stringResource(R.string.about_version_title).uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = Sand,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = androidx.compose.ui.res.stringResource(
                    R.string.about_version_value,
                    BuildConfig.VERSION_NAME,
                    BuildConfig.VERSION_CODE,
                ),
                style = MaterialTheme.typography.titleSmall,
                color = Cream,
            )
        }
    }
}

@Composable
private fun SectionDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(vertical = 24.dp),
        thickness = 1.dp,
        color = Line,
    )
}

@Composable
private fun AboutSection(title: String, body: String) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = Cream,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = CreamDim,
        )
    }
}

@Composable
private fun PendingNotice() {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Coral.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, Coral.copy(alpha = 0.36f)),
        modifier = Modifier.fillMaxWidth().testTag("pending_privacy_notice"),
    ) {
        Text(
            text = androidx.compose.ui.res.stringResource(R.string.about_privacy_pending),
            style = MaterialTheme.typography.bodySmall,
            color = Cream,
            modifier = Modifier.padding(14.dp),
        )
    }
}

@Composable
private fun CreditsBlock() {
    val uriHandler = LocalUriHandler.current
    Column {
        Text(
            text = androidx.compose.ui.res.stringResource(R.string.about_credits_title),
            style = MaterialTheme.typography.headlineSmall,
            color = Cream,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = androidx.compose.ui.res.stringResource(R.string.about_credits_body),
            style = MaterialTheme.typography.bodyMedium,
            color = CreamDim,
        )
        Spacer(Modifier.height(18.dp))
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = InkRaised,
            border = BorderStroke(1.dp, Line),
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    uriHandler.openUri("https://github.com/Ghostalex07/kirkify-android")
                }
                .testTag("repository_link"),
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = androidx.compose.ui.res.stringResource(R.string.about_repo_title),
                        style = MaterialTheme.typography.labelSmall,
                        color = Sand,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = androidx.compose.ui.res.stringResource(R.string.about_repo_value),
                        style = MaterialTheme.typography.titleSmall,
                        color = Lime,
                    )
                }
                Text(
                    text = "↗",
                    style = MaterialTheme.typography.titleLarge,
                    color = CreamDim,
                )
            }
        }
    }
}

@Composable
private fun BackendBlock(serverConfig: ServerConfig) {
    val endpoint = serverConfig.endpoint
    val endpointText = when (endpoint) {
        is ServerEndpoint.Configured -> androidx.compose.ui.res.stringResource(
            R.string.about_backend_configured,
            endpoint.baseUrl,
        )
        is ServerEndpoint.Unconfigured -> androidx.compose.ui.res.stringResource(
            R.string.about_backend_unconfigured,
        )
        is ServerEndpoint.Invalid -> androidx.compose.ui.res.stringResource(
            R.string.about_backend_invalid,
            endpoint.reason,
        )
    }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = InkRaised,
        border = BorderStroke(1.dp, Line),
        modifier = Modifier.fillMaxWidth().testTag("backend_status"),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                text = androidx.compose.ui.res.stringResource(R.string.about_backend_title),
                style = MaterialTheme.typography.titleSmall,
                color = Cream,
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(6.dp)
                        .background(
                            if (serverConfig.isConfigured) Lime else Coral,
                            CircleShape,
                        ),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = endpointText,
                    style = MaterialTheme.typography.bodySmall,
                    color = CreamDim,
                )
            }
            if (endpoint is ServerEndpoint.Unconfigured) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = androidx.compose.ui.res.stringResource(
                        R.string.about_backend_unconfigured_detail,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = CreamDim,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = androidx.compose.ui.res.stringResource(
                    R.string.about_backend_environment,
                    serverConfig.environment.name.lowercase(),
                ),
                style = MaterialTheme.typography.labelSmall,
                color = Sand,
            )
        }
    }
}
