package io.github.moonlitpages.vergepocket.ui

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.moonlitpages.vergepocket.vpn.ExitGuardStatus
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RegionControlsUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun cityPickerOpensTheMenuAndReportsTheSelectedCity() {
        var selected = "洛杉矶"
        composeRule.setContent {
            VergePocketTheme {
                RegionCityPicker(
                    cityOptions = listOf("洛杉矶", "纽约"),
                    selectedCity = selected,
                    enabled = true,
                    onSelect = { selected = it },
                )
            }
        }

        composeRule.onNodeWithText("洛杉矶").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("纽约").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals("纽约", selected)
    }

    @Test
    fun exitGuardCardShowsHealthyExitAndTogglesTheSwitch() {
        var toggled: Boolean? = null
        composeRule.setContent {
            VergePocketTheme {
                ExitGuardCard(
                    enabled = true,
                    status = ExitGuardStatus(
                        active = true,
                        country = "US",
                        currentLeaf = "日本01",
                        currentDelayMs = 620,
                    ),
                    onToggle = { toggled = it },
                )
            }
        }

        composeRule.onNodeWithText("状态：守护中 · 当前出口 日本01 · 620 ms").assertIsDisplayed()
        composeRule.onNode(isToggleable()).performClick()
        composeRule.waitForIdle()
        assertEquals(false, toggled)
    }

    @Test
    fun exitGuardCardShowsRejectStateAndDisabledState() {
        val enabled = mutableStateOf(true)
        composeRule.setContent {
            VergePocketTheme {
                ExitGuardCard(
                    enabled = enabled.value,
                    status = ExitGuardStatus(active = true, rejectingTikTok = true),
                    onToggle = { enabled.value = it },
                )
            }
        }

        composeRule
            .onNodeWithText("状态：无健康同国出口，已暂停 TikTok（其他流量继续走 VPN）")
            .assertIsDisplayed()
        composeRule.onNode(isToggleable()).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("状态：已关闭").assertIsDisplayed()
    }
}
