package com.ghostalex07.kirkify.ui

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ghostalex07.kirkify.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NavigationTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun homeToAboutAndBackButtonReturnsHome() {
        compose.onNodeWithTag("home_headline").assertExists()
        compose.onNodeWithTag("about_button").performClick()
        compose.onNodeWithTag("about_headline").assertExists()

        compose.onNodeWithTag("back_button").performClick()
        compose.onNodeWithTag("home_headline").assertExists()
    }

    @Test
    fun systemBackReturnsHomeFromAbout() {
        compose.onNodeWithTag("about_button").performClick()
        compose.onNodeWithTag("about_headline").assertExists()

        compose.runOnUiThread {
            compose.activity.onBackPressedDispatcher.onBackPressed()
        }
        compose.waitForIdle()
        compose.onNodeWithTag("home_headline").assertExists()
    }

    @Test
    fun activityRecreationKeepsHomeScreenAndStateCoherent() {
        compose.onNodeWithTag("home_headline").assertExists()
        compose.activityRule.scenario.recreate()
        compose.waitForIdle()
        compose.onNodeWithTag("home_headline").assertExists()
        compose.onNodeWithTag("about_button").assertExists()
    }

    @Test
    fun choosePhotoNeverShowsFakeProcessingOrPreview() {
        compose.onNodeWithTag("choose_photo_button").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("home_headline").assertExists()
        compose.onNodeWithTag("photo_preparing").assertDoesNotExist()
        compose.onNodeWithTag("photo_preview_card").assertDoesNotExist()
        compose.onNodeWithTag("process_placeholder").assertDoesNotExist()
    }
}
