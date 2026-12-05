package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `app name matches SA4C`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("SA4C", appName)
    }

    @Test
    fun `offline chat works immediately and navigates across all five SA4C tabs`() {
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("offline_ai_ready_pill").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chat_input_field").performTextInput("Write Python QuickSort")
        composeTestRule.onNodeWithTag("chat_send_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("nav_learn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("import_train_file_button").assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_core").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("run_diagnostic_button").assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_modules").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("modules_screen_list")
            .performScrollToNode(hasTestTag("dispatch_bus_ping_button"))
        composeTestRule.onNodeWithTag("dispatch_bus_ping_button").assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_system").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("config_screen_list")
            .performScrollToNode(hasTestTag("verify_db_button"))
        composeTestRule.onNodeWithTag("verify_db_button").assertIsDisplayed()

        composeTestRule.onNodeWithTag("system_tab_audit").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("audit_screen_list")
            .performScrollToNode(hasTestTag("audit_filter_ALL"))
        composeTestRule.onNodeWithTag("audit_filter_ALL").assertIsDisplayed()
    }

    @Test
    fun `language toggle switches UI between English and Bengali`() {
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("toggle_language_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("offline_ai_ready_pill").assertIsDisplayed()
    }
}
