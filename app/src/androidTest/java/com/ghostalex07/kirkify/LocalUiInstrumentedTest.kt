package com.ghostalex07.kirkify

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ghostalex07.kirkify.domain.model.EffectCatalog
import com.ghostalex07.kirkify.domain.processing.EffectAvailability
import com.ghostalex07.kirkify.domain.processing.LocalProcessingResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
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
    fun privateBuildShowsCatalogAvailabilityHonestly() {
        assumeTrue("Private bundle not bundled in this build", BuildConfig.PRIVATE_BUNDLE_BUNDLED)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val container = (context.applicationContext as KirkifyApplication).container
        val state = runBlocking {
            val result = container.effectRepository.state()
            assertTrue(result is LocalProcessingResult.Success)
            (result as LocalProcessingResult.Success).value
        }
        val fixture = state.testFixture
        if (fixture != null && fixture.isAvailable) {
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
        } else {
            val kirkAvailable = state.find("kirk")?.availability == EffectAvailability.AvailablePrivate
            assumeTrue("No available effect in this private bundle", kirkAvailable)
            compose.waitUntil(timeoutMillis = 30_000) {
                compose.onAllNodesWithText("ON SET")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            EffectCatalog.all.forEach { effect ->
                val enabled = state.find(effect.id)?.isAvailable == true
                val node = compose.onNodeWithTag("effect_${effect.id}").performScrollTo()
                if (enabled) node.assertIsEnabled() else node.assertIsNotEnabled()
            }
            compose.onNodeWithText("TEST-ONLY FIXTURE · NOT AN OFFICIAL EFFECT")
                .assertDoesNotExist()
            compose.onNodeWithTag("effect_kirk").performScrollTo().assertIsEnabled()
        }
    }
}
