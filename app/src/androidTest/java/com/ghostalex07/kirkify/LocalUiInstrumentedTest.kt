package com.ghostalex07.kirkify

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ghostalex07.kirkify.domain.model.EffectCatalog
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Real private-bundle UI state check; skipped in weight-free CI builds. */
@RunWith(AndroidJUnit4::class)
class LocalUiInstrumentedTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun privateBuildShowsDisabledOfficialEffectsAndTestFixtureSeparately() {
        assumeTrue("Private bundle not bundled in this build", BuildConfig.PRIVATE_BUNDLE_BUNDLED)
        compose.waitUntil(timeoutMillis = 30_000) {
            compose.onAllNodesWithText("Test fixture (validation only)")
                .fetchSemanticsNodes().isNotEmpty()
        }
        EffectCatalog.all.forEach { effect ->
            compose.onNodeWithTag("effect_${effect.id}")
                .performScrollTo()
                .assertIsNotEnabled()
        }
        compose.onNodeWithText("TEST-ONLY FIXTURE · NOT AN OFFICIAL EFFECT")
            .performScrollTo()
            .assertExists()
        compose.onNodeWithTag("effect_test_only_fixture")
            .performScrollTo()
            .assertExists()
        compose.onNodeWithText("Official effects stay disabled", substring = true)
            .performScrollTo()
            .assertExists()
    }
}
