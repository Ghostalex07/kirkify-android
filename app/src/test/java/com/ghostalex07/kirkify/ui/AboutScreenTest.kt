package com.ghostalex07.kirkify.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ghostalex07.kirkify.core.designsystem.KirkifyTheme
import com.ghostalex07.kirkify.core.server.ServerConfig
import com.ghostalex07.kirkify.presentation.about.AboutRoute
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AboutScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private var backCalls = 0

    private fun setContent() {
        compose.setContent {
            KirkifyTheme {
                AboutRoute(
                    serverConfig = ServerConfig.fromBuildConfig(
                        rawEnvironment = "production",
                        rawBaseUrl = "",
                    ),
                    onBack = { backCalls++ },
                )
            }
        }
    }

    @Test
    fun aboutShowsIdentityAndVersion() {
        setContent()
        compose.onNodeWithTag("about_headline").assertExists()
        compose.onNodeWithText("Local studio", substring = true).assertExists()
        compose.onNodeWithText("0.1.0 (1)").assertExists()
    }

    @Test
    fun aboutExplainsRemoteProcessingAndPrivacy() {
        setContent()
        compose.onNodeWithText("How local processing works").performScrollTo().assertExists()
        compose.onNodeWithText("Privacy, for now").performScrollTo().assertExists()
        compose.onNodeWithText("Selected photos are decoded and prepared", substring = true).assertExists()
        compose.onNodeWithText("INTERNET", substring = true).assertExists()
    }

    @Test
    fun aboutListsVerifiedCredits() {
        setContent()
        compose.onNodeWithText("Credits & licenses").performScrollTo().assertExists()
        compose.onNodeWithText("Bricolage Grotesque", substring = true).assertExists()
        compose.onNodeWithText("Apache License 2.0", substring = true).assertExists()
        compose.onNodeWithText("No third-party portraits", substring = true).assertExists()
        compose.onNodeWithText("ONNX Runtime Android 1.28.0", substring = true).assertExists()
    }

    @Test
    fun backendStatusIsHonestWhenUnconfigured() {
        setContent()
        compose.onNodeWithTag("backend_status").performScrollTo().assertExists()
        compose.onNodeWithText(
            "Not configured in this build. No production URL is bundled.",
        ).assertExists()
        compose.onNodeWithText(
            "Photo processing stays unavailable until an independent backend is configured at build time.",
        ).assertExists()
        compose.onNodeWithText("Build environment: production").assertExists()
    }

    @Test
    fun backButtonIsWired() {
        setContent()
        compose.onNodeWithTag("back_button").performClick()
        compose.runOnIdle { assertEquals(1, backCalls) }
    }
}
