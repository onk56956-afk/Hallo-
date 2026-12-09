package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import com.example.firebase.forceFirebaseDisabledForTest
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp-420dpi")
class MainActivityOfflineFallbackTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    @After
    fun tearDown() {
        forceFirebaseDisabledForTest = false
    }

    @Test
    fun mainActivity_launchesOfflineStudioWithoutCrash_whenFirebaseNotInitialized() {
        forceFirebaseDisabledForTest = true

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("open_local_studio_button")
                .performScrollTo()
                .assertIsDisplayed()
                .performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("instagram_status_banner").assertIsDisplayed()
            composeRule.onNodeWithTag("btn_ai_chat").assertIsDisplayed().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("chat_prompt_input").performTextInput("Hello")
            composeRule.onNodeWithTag("chat_send_btn").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("chat_error_banner").assertIsDisplayed()
            composeRule.onNode(
                hasAnyAncestor(hasTestTag("chat_error_banner")) and hasText("google-services.json", substring = true)
            ).assertIsDisplayed()
            composeRule.onNodeWithTag("chat_back_btn").performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("btn_video_maker").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("video_maker_generate_btn").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("video_maker_error_banner").performScrollTo().assertIsDisplayed()
            composeRule.onNode(
                hasAnyAncestor(hasTestTag("video_maker_error_banner")) and hasText("google-services.json", substring = true)
            ).assertIsDisplayed()
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            composeRule.waitForIdle()

            composeRule.mainClock.autoAdvance = false
            composeRule.onNodeWithTag("btn_typography_reel").performScrollTo().assertIsDisplayed().performClick()
            repeat(5) { composeRule.mainClock.advanceTimeByFrame() }
            composeRule.onNodeWithTag("typo_quote_input").performScrollTo().assertIsDisplayed()
        }
    }
}
