package com.example

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToLog
import androidx.test.core.app.ApplicationProvider
import com.example.ui.VoiceStoryApp
import com.example.ui.VoiceStoryViewModel
import com.example.ui.theme.MyApplicationTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VoiceStoryAppTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun testVoiceStoryAppStateAndRender() {
        val application = ApplicationProvider.getApplicationContext<Application>()
        try {
            val viewModel = VoiceStoryViewModel(application)

            composeTestRule.setContent {
                MyApplicationTheme {
                    VoiceStoryApp(viewModel = viewModel)
                }
            }

            // Dump tree to see exactly what is rendered
            try {
                composeTestRule.onRoot(useUnmergedTree = true).printToLog("VoiceStoryAppTest")
            } catch (treeError: Throwable) {
                println("Failed to print tree: ${treeError.message}")
            }

            // Check if important UI nodes are loaded
            composeTestRule.onNodeWithTag("topic_input_field").assertIsDisplayed()
        } catch (e: Throwable) {
            e.printStackTrace()
            throw e
        }
    }
}
