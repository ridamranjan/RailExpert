package com.re.railexpert

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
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
        compose.onNodeWithText("Track Train").assertDoesNotExist()
        compose.onNodeWithText("PNR number").performTextReplacement("12")
        compose.onNodeWithText("Check PNR status").performScrollTo().performClick()
        compose.onNodeWithText("Enter all 10 digits.").assertIsDisplayed()
        compose.onNodeWithText("PNR number").performTextReplacement(sample)
        compose.onNodeWithText("Check PNR status").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Departure: Bhubaneswar").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Destination: Mumbai CSMT").assertIsDisplayed()
        compose.onNodeWithText("Last successful PNR check · Initial check").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Current status: RAC 2").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Booking status: RAC 2").assertIsDisplayed()
        compose.onNodeWithContentDescription("Booking status: CNF · B2 · 34").assertDoesNotExist()
        compose.onNodeWithText("Track Train").assertDoesNotExist()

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
        compose.onNodeWithText("PNR number").performTextReplacement(sample)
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
        compose.onNodeWithText("PNR number").performTextReplacement(sample)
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
        compose.onNodeWithText("Track Train").assertDoesNotExist()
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
    fun customBinRetentionStartsAtThreeHoursAndPersists() {
        compose.runOnIdle {
            compose.activity.getSharedPreferences("railexpert", 0).edit()
                .putString("binRetention", "DAYS_30").remove("binRetentionParts").commit()
        }
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Settings").performClick()
        compose.onNodeWithText("Change retention").performScrollTo().performClick()
        compose.onNodeWithText("Custom").performScrollTo().performClick()
        listOf("Years", "Months", "Days", "Minutes", "Seconds").forEach { unit ->
            compose.onNodeWithText(unit).performScrollTo().assertTextContains("0")
        }
        compose.onNodeWithText("Hours").performScrollTo().assertTextContains("3")
        compose.onNodeWithText("Save").performClick()
        compose.onNodeWithText("Confirm change").performClick()
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Custom · 3h").performScrollTo().assertIsDisplayed()

        compose.onNodeWithText("Change retention").performScrollTo().performClick()
        compose.onNodeWithText("30 days (Default)").performScrollTo().performClick()
        compose.onNodeWithText("Save").performClick()
        compose.onNodeWithText("30 days (Default)").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun addPnrFillsTenDigitClipboardWithoutSubmitting() {
        val sample = "0123456789"
        val clipboard = compose.activity.getSystemService(android.content.ClipboardManager::class.java)
        val previous = compose.runOnIdle { clipboard.primaryClip }
        try {
            compose.runOnIdle { clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Test PNR", sample)) }
            compose.onNodeWithContentDescription("Add PNR").performClick()
            compose.waitUntil(timeoutMillis = 5_000) {
                compose.onAllNodes(hasText("10/10")).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("PNR number").assertTextContains(sample)
            compose.onNodeWithText("Track a new journey").assertIsDisplayed()
            compose.onNodeWithText("Check PNR status").assertIsDisplayed()
            compose.onNodeWithText("Last update").assertDoesNotExist()
        } finally {
            compose.runOnIdle {
                if (previous != null) clipboard.setPrimaryClip(previous) else clipboard.clearPrimaryClip()
            }
        }
    }

    @Test
    fun trackTrainSearchOpensTimelineMapAndMockTrackingModes() {
        compose.onNodeWithText("Track Train").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText("From station")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Train name or number").performTextReplacement("11020")
        compose.onNodeWithText("Search").performScrollTo().performClick()
        compose.onNodeWithText("Train 11020").assertIsDisplayed()
        compose.onNodeWithText("2 intermediate stations ▾").performClick()
        compose.onNodeWithText("Lingaraj Temple Road").assertIsDisplayed()

        compose.onNodeWithText("Map").performClick()
        compose.onNodeWithText("Route map").assertIsDisplayed()
        compose.onNodeWithText("State boundaries", substring = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("Zoom in").performClick()
        compose.onNodeWithText("Fit route").performClick()
        compose.onNodeWithText("Timeline").performClick()
        compose.onNodeWithContentDescription("Tracking mode: NTES. Switch to Cell Tower").performClick()
        compose.onNodeWithText("Switch").performClick()
        compose.onNodeWithContentDescription("Tracking mode: Cell Tower. Switch to GPS").performClick()
        compose.onNodeWithText("Switch").performClick()
        compose.onNodeWithContentDescription("Journey progress").performClick()
        compose.onNodeWithText("Learn this route").performScrollTo().performClick()
        compose.onNodeWithText("Learning preview · no device data collected").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Refresh live location").performClick()
        compose.onNodeWithText("GPS · Sample report refreshed").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Recent searches").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun trackTrainStationSearchSwapsAndOpensMatchingService() {
        compose.onNodeWithText("Track Train").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText("From station")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("From station").performTextReplacement("KUR")
        compose.onNodeWithText("To station").performTextReplacement("BBS")
        compose.onNodeWithContentDescription("Swap stations").performClick()
        compose.onNodeWithText("From station").assertTextContains("BBS")
        compose.onNodeWithText("Show Trains →").performClick()
        compose.onNodeWithText("BBS → KUR").assertIsDisplayed()
        val konark = compose.onNode(
            hasText("Konark Express") and hasText("Train 11020 · Express · 25m") and
                hasText("Departs") and hasText("15:20") and hasText("Bhubaneswar (BBS)") and
                hasText("Arrives") and hasText("15:45") and hasText("Khurda Road Jn (KUR)")
        )
        konark.assertIsDisplayed().performClick()
        compose.onNodeWithText("Train 11020").assertIsDisplayed()
        compose.onNodeWithText("Bhubaneswar").performClick()
        compose.onNodeWithText("Following intermediate stations").assertIsDisplayed()
        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.Dismiss))
            .performSemanticsAction(SemanticsActions.Dismiss)
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("BBS → KUR").assertIsDisplayed()
    }

    @Test
    fun trackTrainUsesFullOfflineDirectoryAndSeedsRecentSearches() {
        val preferences = compose.activity.getSharedPreferences("track_train", 0)
        val previousHistory = preferences.getString("recent", null)
        try {
            compose.runOnIdle { preferences.edit().remove("recent").commit() }
            compose.onNodeWithText("Track Train").performClick()
            compose.waitUntil(timeoutMillis = 5_000) {
                compose.onAllNodes(hasText("Bhubaneswar → Khurda Road Jn")).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("Bhubaneswar → Khurda Road Jn").performScrollTo().assertIsDisplayed()
            compose.onNodeWithContentDescription("Track Train settings").assertDoesNotExist()
            val from = compose.onNodeWithText("From station")
            from.performScrollTo().performClick()
            from.performTextReplacement("TVC")
            compose.onNodeWithText("Trivandrum Central (TVC)").performScrollTo().performClick()
            from.assertTextContains("Trivandrum Central (TVC)")

            val train = compose.onNodeWithText("Train name or number")
            train.performScrollTo().performClick()
            train.performTextReplacement("1230")
            val name = "Howrah-New Delhi Rajdhani Express"
            compose.onNodeWithText("12301 · $name").performScrollTo().performClick()
            compose.onNodeWithText("Search").performScrollTo().performClick()
            compose.onNodeWithText(name).assertIsDisplayed()
            compose.onNodeWithText("Offline directory entry").assertIsDisplayed()
        } finally {
            compose.runOnIdle { preferences.edit().putString("recent", previousHistory).commit() }
        }
    }

    @Test
    fun searchTrainByStationsShowsDatesClassFaresAndRefresh() {
        compose.onNodeWithText("Search Train").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText("From station")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("From station").performScrollTo().performTextReplacement("BBS")
        compose.onNodeWithText("To station").performScrollTo().performTextReplacement("CSMT")
        compose.onNodeWithText("Search by stations").performScrollTo().performClick()
        compose.onNodeWithText("BBS → CSMT").assertIsDisplayed()
        compose.onNodeWithText("Konark Express").assertIsDisplayed()
        compose.onNodeWithText("SL · GN").assertIsDisplayed()
        compose.onNodeWithText("₹615").assertIsDisplayed()
        val secondDate = compose.onAllNodes(hasContentDescription("Journey date", substring = true))[1]
        secondDate.performClick().assertIsSelected()
        compose.onNodeWithContentDescription("Refresh availability").performClick()
        org.junit.Assert.assertTrue(
            compose.onAllNodes(hasText("Sample checked", substring = true)).fetchSemanticsNodes().isNotEmpty()
        )
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("From station").performScrollTo().assertTextContains("Bhubaneswar (BBS)")
    }

    @Test
    fun searchTrainByNumberUsesRouteStopsAndSelectedQuota() {
        compose.onNodeWithText("Search Train").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText("Train name or number")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Quota").performScrollTo().performClick()
        compose.onNodeWithText("TQ · Tatkal").performClick()
        compose.onNodeWithText("Train name or number").performScrollTo().performTextReplacement("12002")
        compose.onNodeWithContentDescription("Boarding station").performScrollTo().performClick()
        compose.onNodeWithText("New Delhi (NDLS)").performClick()
        compose.onNodeWithContentDescription("Destination station").performScrollTo().performClick()
        compose.onNodeWithText("Agra Cantt (AGC)").performClick()
        compose.onNode(hasText("Search by train") and hasClickAction()).performScrollTo().performClick()
        compose.onNodeWithText("NDLS → AGC").assertIsDisplayed()
        compose.onNodeWithText("Shatabdi Express").assertIsDisplayed()
        compose.onNodeWithText("CC · TQ").assertIsDisplayed()
        compose.onNodeWithText("₹1030").assertIsDisplayed()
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
        compose.onNodeWithText("Search Train").assertDoesNotExist()
        compose.onNodeWithText("Dark").performClick()
        compose.onNodeWithText("System").performClick()
        compose.onNodeWithText("Home").performClick()
        compose.onNodeWithText("Track Train").assertIsDisplayed()
    }
}
