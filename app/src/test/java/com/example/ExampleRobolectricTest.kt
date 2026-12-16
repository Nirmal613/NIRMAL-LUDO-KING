package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.core.app.ApplicationProvider
import com.example.ludo.audio.AudioSettingsRepository
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `app name matches Nirmal Ludo King`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Nirmal Ludo King", appName)
    }

    @Test
    fun `home screen supports 2 to 6 player selection and launches 6 player game`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithText("NIRMAL LUDO KING").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_play_button").assertIsDisplayed()

        // Scroll LazyColumn to the player selection card
        composeRule.onNodeWithTag("home_lazy_column").performScrollToIndex(3)
        composeRule.waitForIdle()

        // Select 5 players -> verifies radial star board label
        composeRule.onNodeWithTag("player_count_5").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("board_layout_badge").assertTextEquals("5-Arm Star Board")

        // Select 6 players -> verifies radial star board label & launches match
        composeRule.onNodeWithTag("player_count_6").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("board_layout_badge").assertTextEquals("6-Arm Star Board")

        composeRule.onNodeWithTag("start_custom_match_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Verify game board & dice & all 6 player HUDs render
        composeRule.onNodeWithTag("ludo_board_canvas").assertIsDisplayed()
        composeRule.onNodeWithTag("roll_dice_button").assertIsDisplayed()
        composeRule.onNodeWithTag("player_hud_0").assertIsDisplayed()
        composeRule.onNodeWithTag("player_hud_5").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `quick play opens modal and offers computer opponents when online unavailable`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quick_play_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("quick_play_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_play_count_5").performScrollTo().performClick()
        composeRule.onNodeWithTag("quick_play_duration_FIVE_MIN").performScrollTo().performClick()
        composeRule.onNodeWithTag("quick_play_find_match_button").performClick()
        composeRule.waitForIdle()

        // Advance Robolectric main looper past 1400ms search delay
        ShadowLooper.idleMainLooper(1600L, TimeUnit.MILLISECONDS)
        composeRule.waitForIdle()

        composeRule.waitUntil(timeoutMillis = 3000L) {
            composeRule.onAllNodesWithTag("quick_play_start_ai_button").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("quick_play_start_ai_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("ludo_board_canvas").assertIsDisplayed()
        composeRule.onNodeWithTag("match_timer_pill").assertIsDisplayed()
    }

    @Test
    fun `audio settings dialog toggles mute and persists across sessions`() = runBlocking {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("audio_settings_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("audio_settings_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("mute_all_button").performClick()
        composeRule.waitForIdle()

        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = AudioSettingsRepository(context)
        var savedMute = false
        repeat(20) {
            if (repo.settingsFlow.first().isMutedAll) {
                savedMute = true
                return@repeat
            }
            delay(100L)
        }
        assertTrue(savedMute)
    }
}
