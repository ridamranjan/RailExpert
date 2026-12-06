package com.re.railexpert

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import org.junit.Rule
import org.junit.Test

class MockWorkflowsTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun pnrAutoSavesOpensAndRefreshesTheSameSnapshot() {
        val sample = "0" + kotlin.random.Random.nextInt(100_000_000, 1_000_000_000)

        compose.onNodeWithText("Check PNR status").assertDoesNotExist()
        compose.onNodeWithContentDescription("Add PNR").performClick()
        compose.onNodeWithText("Track a new journey").assertIsDisplayed()
        compose.onNodeWithText("Train Track").assertDoesNotExist()
        compose.onNodeWithText("Check PNR status").performScrollTo().performClick()
        compose.onNodeWithText("Enter all 10 digits.").assertIsDisplayed()
        compose.onNodeWithText("PNR number").performTextInput(sample)
        compose.onNodeWithText("Check PNR status").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Departure: Bhubaneswar").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Destination: Mumbai CSMT").assertIsDisplayed()
        compose.onNodeWithText("Last successful PNR check · Initial check").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Current status: RAC 2").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Booking status: RAC 2").assertIsDisplayed()
        compose.onNodeWithContentDescription("Booking status: CNF · B2 · 34").assertDoesNotExist()
        compose.onNodeWithText("Train Track").assertDoesNotExist()

        compose.onNodeWithText("←  Saved PNRs").performScrollTo().performClick()
        val savedRow = compose.onNodeWithText(sample)
        savedRow.performScrollTo().performClick()
        compose.onNodeWithContentDescription("Departure: Bhubaneswar").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Destination: Mumbai CSMT").assertIsDisplayed()
        compose.onNodeWithText("Last successful PNR check · Initial check").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Refresh status").performScrollTo().performClick()
        compose.onNodeWithText("Last successful PNR check · Refreshed once").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Current status: CNF · B2 · 35").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Booking status: RAC 2").assertDoesNotExist()

        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Last successful PNR check · Refreshed once").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("←  Saved PNRs").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Add PNR").performClick()
        compose.onNodeWithText("PNR number").performTextInput(sample)
        compose.onNodeWithText("Check PNR status").performScrollTo().performClick()
        compose.onNodeWithText("Last successful PNR check · Refreshed once").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun pnrShowsFullNumberAndSupportsBinRecoveryAndDeletion() {
        val sample = "0" + kotlin.random.Random.nextInt(100_000_000, 1_000_000_000)
        val card = hasText(sample) and hasClickAction()
        compose.onNodeWithText("PNR Check").assertIsDisplayed()
        compose.onNodeWithText("Archive").assertDoesNotExist()
        compose.onNodeWithContentDescription("Add PNR").performClick()
        compose.onNodeWithText("PNR number").performTextInput(sample)
        compose.onNodeWithText("Check PNR status").performScrollTo().performClick()
        compose.onNodeWithText(sample).assertIsDisplayed()
        compose.onNodeWithContentDescription("Copy PNR").performClick()
        compose.runOnIdle {
            val clipboard = compose.activity.getSystemService(android.content.ClipboardManager::class.java)
            org.junit.Assert.assertEquals(sample, clipboard.primaryClip?.getItemAt(0)?.text?.toString())
        }
        compose.onNodeWithContentDescription("Archive PNR").assertDoesNotExist()
        compose.onNodeWithContentDescription("Delete PNR").performClick()
        compose.onNodeWithText("Move to Bin").performClick()
        compose.onNodeWithText(sample).assertDoesNotExist()

        compose.onNodeWithContentDescription("Bin").performClick()
        compose.onNodeWithText("Train Track").assertDoesNotExist()
        compose.onNodeWithContentDescription("Bin retention settings").performClick()
        compose.onNodeWithText("Change retention").assertIsDisplayed()
        compose.onNodeWithText("Never automatically delete").assertDoesNotExist()
        compose.onNodeWithText("Home").performClick()
        compose.onNodeWithText(sample).performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Recover PNR").performScrollTo().performClick()
        compose.onNodeWithText(sample).performScrollTo().assertIsDisplayed()

        compose.onNode(hasContentDescription("Delete PNR") and hasAnyAncestor(card)).performScrollTo().performClick()
        compose.onNodeWithText("Move to Bin").performClick()
        compose.onNodeWithContentDescription("Bin").performClick()
        compose.onNodeWithText(sample).performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Delete PNR").performScrollTo().performClick()
        compose.onNodeWithText("Delete permanently").performClick()
        compose.onNodeWithText(sample).assertDoesNotExist()
    }

    @Test
    fun retentionOptionsPersistAndShorteningRequiresConfirmation() {
        compose.onNodeWithText("Settings").performClick()
        compose.onNodeWithText("Change retention").performScrollTo().performClick()
        compose.onNodeWithText("Never automatically delete").performScrollTo().performClick()
        compose.onNodeWithText("Save").performClick()
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Never automatically delete").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Change retention").performScrollTo().performClick()
        compose.onNodeWithText("30 days (Default)").performScrollTo().performClick()
        compose.onNodeWithText("Save").performClick()
        compose.onNodeWithText("Shorten Bin retention?").assertIsDisplayed()
        compose.onNodeWithText("Confirm change").performClick()
        compose.onNodeWithText("30 days (Default)").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun trackingAndSeatWorkflowsShowMockResults() {
        compose.onNodeWithText("Train Track").performClick()
        compose.onNodeWithText("Jatni").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("12841").performScrollTo().performClick()
        compose.onNodeWithText("Santragachi").performScrollTo().assertIsDisplayed()

        compose.onNodeWithText("Seat Availability").performClick()
        compose.onNodeWithText("Check availability").performScrollTo().performClick()
        compose.onNodeWithText("Sample fare").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun otherToolsAndSettingsDoNotShowHomeTabs() {
        compose.onNodeWithText("Other").performClick()
        compose.onNodeWithText("PNR").assertDoesNotExist()
        compose.onNodeWithText("Station Master").performClick()
        compose.onNodeWithText("Amenities").performScrollTo().performClick()
        compose.onNodeWithText("Step-free access").performScrollTo().assertIsDisplayed()

        compose.onNodeWithText("←  Other").performScrollTo().performClick()
        compose.onNodeWithText("Train disruptions").performClick()
        compose.onNode(hasText("Diverted") and hasClickAction()).performScrollTo().performClick()
        compose.onNodeWithText("Selected intermediate stops are being bypassed.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Service cancelled for the full journey.").assertDoesNotExist()

        compose.onNodeWithText("Settings").performClick()
        compose.onNodeWithText("Seat Availability").assertDoesNotExist()
        compose.onNodeWithText("Dark").performClick()
        compose.onNodeWithText("System").performClick()
        compose.onNodeWithText("Home").performClick()
        compose.onNodeWithText("Train Track").assertIsDisplayed()
    }
}
