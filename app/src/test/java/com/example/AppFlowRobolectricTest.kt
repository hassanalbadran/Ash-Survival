package com.example

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.example.data.CameraPerspective
import com.example.data.GameWorld
import com.example.data.HairStyle
import com.example.data.LocalGamePrefs
import com.example.data.OutfitStyle
import com.example.data.QualityPreset
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.game.GameCatalog
import com.example.ui.AgeGateScreen
import com.example.ui.AuthScreen
import com.example.ui.CharacterScreen
import com.example.ui.GameScreen
import com.example.ui.HomeHubScreen
import com.example.ui.SettingsScreen
import com.example.ui.theme.AshSurvivalTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppFlowRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleProfile = UserProfile(
        userId = "u1",
        displayName = "Lyra",
        level = 3L,
        xp = 120L,
        totalKills = 14L,
        bestDaySurvived = 2L,
        selectedOutfit = OutfitStyle.VANGUARD.name,
        selectedHairStyle = HairStyle.HIGH_PONYTAIL.name,
        qualityPreset = QualityPreset.BALANCED.name
    )

    private val sampleWorld = GameWorld(
        id = "w1",
        name = "Dead City",
        seed = 42L,
        width = 128L,
        height = 72L,
        playerX = 64.0,
        playerY = 20.0,
        inventoryCsv = GameCatalog.starterInventoryCsv
    )

    @Test
    fun ageGateScreen_blocksUnder18AndAllowsConfirm18Plus() {
        var confirmed = false
        composeRule.setContent {
            AshSurvivalTheme {
                AgeGateScreen(onConfirmed18Plus = { confirmed = true })
            }
        }
        composeRule.onNodeWithTag("age_deny_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("age_recheck_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("age_confirm_18_button").assertIsDisplayed().performClick()
        assertTrue(confirmed)
    }

    @Test
    fun authScreen_showsBrandingMatureBadgeAndGoogleSignIn() {
        composeRule.setContent {
            AshSurvivalTheme {
                AuthScreen(onAuthSuccess = {})
            }
        }
        composeRule.onNodeWithText("ASH SURVIVAL", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("18+", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("google_sign_in_button").assertIsDisplayed()
    }

    @Test
    fun homeHubScreen_rendersWorldAndCreatesNewWorld() {
        var createdName = ""
        composeRule.setContent {
            AshSurvivalTheme {
                HomeHubScreen(
                    profileState = UiState.Success(sampleProfile),
                    worldsState = UiState.Success(listOf(sampleWorld)),
                    onPlayWorld = {},
                    onCreateWorld = { createdName = it },
                    onDeleteWorld = {},
                    onOpenHeroine = {},
                    onOpenSettings = {}
                )
            }
        }
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("world_card_w1"))
        composeRule.onNodeWithTag("world_card_w1").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("new_world_button"))
        composeRule.onNodeWithTag("new_world_button").performClick()
        composeRule.onNodeWithTag("world_name_input").performTextClearance()
        composeRule.onNodeWithTag("world_name_input").performTextInput("Ash Outpost")
        composeRule.onNodeWithTag("confirm_create_world_button").performClick()
        assertEquals("Ash Outpost", createdName)
    }

    @Test
    fun characterScreen_allowsCustomizingAndSavingHeroine() {
        var savedName = ""
        var savedOutfit = OutfitStyle.VANGUARD
        var savedHair = HairStyle.HIGH_PONYTAIL
        composeRule.setContent {
            AshSurvivalTheme {
                CharacterScreen(
                    profile = sampleProfile,
                    isSaving = false,
                    onSave = { name, outfit, hair, _, _ ->
                        savedName = name
                        savedOutfit = outfit
                        savedHair = hair
                    }
                )
            }
        }
        val verticalList = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)
        composeRule.onNodeWithTag("toggle_preview_angle").assertIsDisplayed().performClick()
        composeRule.onNode(verticalList).performScrollToNode(hasTestTag("heroine_name_input"))
        composeRule.onNodeWithTag("heroine_name_input").performTextClearance()
        composeRule.onNodeWithTag("heroine_name_input").performTextInput("Vex")
        composeRule.onNode(verticalList).performScrollToNode(hasTestTag("outfit_card_CRIMSON"))
        composeRule.onNodeWithTag("outfit_card_CRIMSON").performClick()
        composeRule.onNode(verticalList).performScrollToNode(hasTestTag("hairstyle_WAVY_BOB"))
        composeRule.onNodeWithTag("hairstyle_WAVY_BOB").performClick()
        composeRule.onNode(verticalList).performScrollToNode(hasTestTag("save_heroine_button"))
        composeRule.onNodeWithTag("save_heroine_button").performClick()
        assertEquals("Vex", savedName)
        assertEquals(OutfitStyle.CRIMSON, savedOutfit)
        assertEquals(HairStyle.WAVY_BOB, savedHair)
    }

    @Test
    fun settingsScreen_switchesQualityPerspectiveAndAgeReset() {
        var pickedQuality: QualityPreset? = null
        var pickedPerspective: CameraPerspective? = null
        var ageReset = false
        composeRule.setContent {
            AshSurvivalTheme {
                SettingsScreen(
                    profile = sampleProfile,
                    localPrefs = LocalGamePrefs(),
                    userEmail = "hero@example.com",
                    onSelectQuality = { pickedQuality = it },
                    onSelectPerspective = { pickedPerspective = it },
                    onToggleAutoAim = {},
                    onToggleVibration = {},
                    onResetAgeGate = { ageReset = true },
                    onSignOut = {}
                )
            }
        }
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("quality_preset_ULTRA"))
        composeRule.onNodeWithTag("quality_preset_ULTRA").performClick()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("perspective_TOP_DOWN"))
        composeRule.onNodeWithTag("perspective_TOP_DOWN").performClick()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("reset_age_gate_button"))
        composeRule.onNodeWithTag("reset_age_gate_button").performClick()
        assertEquals(QualityPreset.ULTRA, pickedQuality)
        assertEquals(CameraPerspective.TOP_DOWN, pickedPerspective)
        assertTrue(ageReset)
    }

    @Test
    fun gameScreen_dualStickControlsPerspectiveAndOverlaysWork() {
        var latestPerspective: CameraPerspective? = null
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            AshSurvivalTheme {
                GameScreen(
                    worldModel = sampleWorld,
                    profile = sampleProfile,
                    localPrefs = LocalGamePrefs(perspective = CameraPerspective.SIDE_2D),
                    onPerspectiveChanged = { latestPerspective = it },
                    onSaveWorld = { _, _, _, _ -> },
                    onExitToHub = {}
                )
            }
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeByFrame()

        // Dual-stick analog controls & hotbar visible
        composeRule.onNodeWithTag("movement_joystick").assertIsDisplayed()
        composeRule.onNodeWithTag("primary_action_button").assertIsDisplayed()
        composeRule.onNodeWithTag("jump_button").assertIsDisplayed()
        composeRule.onNodeWithTag("hotbar_slot_0").assertIsDisplayed().performClick()
        composeRule.mainClock.advanceTimeByFrame()

        // Switch perspective 2D -> TOP
        composeRule.onNodeWithTag("switch_perspective_button").performClick()
        composeRule.mainClock.advanceTimeByFrame()
        assertEquals(CameraPerspective.TOP_DOWN, latestPerspective)

        // Action mode toggle
        composeRule.onNodeWithTag("action_mode_button").performClick()
        composeRule.mainClock.advanceTimeByFrame()

        // Open Map, Craft, Bag, Pause overlays
        composeRule.onNodeWithTag("open_map_button").performClick()
        composeRule.mainClock.advanceTimeBy(120L)
        composeRule.onNodeWithText("Exploration Map").assertIsDisplayed()
        composeRule.onNodeWithText("Crates").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Close map").performClick()
        composeRule.mainClock.advanceTimeBy(120L)

        composeRule.onNodeWithTag("open_craft_button").performClick()
        composeRule.mainClock.advanceTimeBy(120L)
        composeRule.onNodeWithText("Crafting Bench").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Close").performClick()
        composeRule.mainClock.advanceTimeBy(120L)

        composeRule.onNodeWithTag("open_bag_button").performClick()
        composeRule.mainClock.advanceTimeBy(120L)
        composeRule.onNodeWithText("Backpack", substring = true, useUnmergedTree = true).assertExists()
        composeRule.onNodeWithContentDescription("Close").performClick()
        composeRule.mainClock.advanceTimeBy(120L)

        composeRule.onNodeWithTag("pause_game_button").performClick()
        composeRule.mainClock.advanceTimeBy(120L)
        composeRule.onNodeWithTag("resume_button").assertIsDisplayed().performClick()
        composeRule.mainClock.advanceTimeBy(120L)
    }
}
