package com.ghostalex07.kirkify

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Device smoke test. Not run by CI (no emulator in the workflow); it can be
 * executed locally with `./gradlew :app:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class AppSmokeTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun homeRendersAndNavigationRoundTripWorks() {
        compose.onNodeWithTag("home_headline").assertExists()
        compose.onNodeWithTag("about_button").performClick()
        compose.onNodeWithTag("about_headline").assertExists()
        compose.onNodeWithTag("back_button").performClick()
        compose.onNodeWithTag("home_headline").assertExists()
    }

    @Test
    fun choosePhotoDoesNotFakeProcessing() {
        val expected = compose.activity.getString(R.string.msg_photo_later)
        compose.onNodeWithTag("choose_photo_button").performScrollTo().performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText(expected).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(expected).assertExists()
    }
}
