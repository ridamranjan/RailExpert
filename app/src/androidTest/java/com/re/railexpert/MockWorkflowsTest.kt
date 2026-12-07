package com.re.railexpert

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.assertIsEnabled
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
    fun pnrShowsAndCopiesFullNumber() {
        val sample = "0" + kotlin.random.Random.nextInt(100_000_000, 1_000_000_000)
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
    }

    @Test
    fun pnrSupportsBinRecoveryAndDeletionFromSettings() {
        val sample = "0" + kotlin.random.Random.nextInt(100_000_000, 1_000_000_000)
        val card = hasTestTag("PNR card $sample")
        compose.onNodeWithContentDescription("Add PNR").performClick()
        compose.onNodeWithText("PNR number").performTextReplacement(sample)
        compose.onNodeWithText("Check PNR status").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Archive PNR").assertDoesNotExist()
        compose.onNodeWithContentDescription("Delete PNR").performClick()
        compose.onNodeWithText("Move to Bin").performClick()
        compose.onNodeWithText(sample).assertDoesNotExist()

        compose.onNodeWithContentDescription("Bin").assertDoesNotExist()
        compose.onNodeWithText("Settings").performClick()
        val goToBin = compose.onNodeWithText("Go to Bin").performScrollTo()
        val changeRetention = compose.onNodeWithText("Change retention")
        org.junit.Assert.assertEquals(goToBin.fetchSemanticsNode().boundsInRoot.top,
            changeRetention.fetchSemanticsNode().boundsInRoot.top, 1f)
        goToBin.performClick()
        compose.onNodeWithText("Track Train").assertDoesNotExist()
        compose.onNodeWithText("Bin retention").assertDoesNotExist()
        compose.onNodeWithContentDescription("Bin retention settings").assertDoesNotExist()
        compose.onNodeWithText(sample).performScrollTo().assertIsDisplayed()
        compose.onNode(hasContentDescription("Recover PNR") and hasAnyAncestor(card)).performScrollTo().performClick()
        compose.onNodeWithText(sample).assertDoesNotExist()
        compose.onNodeWithText("←  Back").performScrollTo().performClick()
        compose.onNodeWithText("Change retention").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Home").performClick()
        compose.onNodeWithText(sample).performScrollTo().assertIsDisplayed()

        compose.onNode(hasContentDescription("Delete PNR") and hasAnyAncestor(card)).performScrollTo().performClick()
        compose.onNodeWithText("Move to Bin").performClick()
        compose.onNodeWithContentDescription("Bin").assertDoesNotExist()
        compose.onNodeWithText("Settings").performClick()
        compose.onNodeWithText("Go to Bin").performScrollTo().performClick()
        compose.onNodeWithText(sample).performScrollTo().assertIsDisplayed()
        compose.onNode(hasContentDescription("Delete PNR") and hasAnyAncestor(card)).performScrollTo().performClick()
        compose.onNodeWithText("Delete permanently").performClick()
        compose.onNodeWithText(sample).assertDoesNotExist()
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("Go to Bin").performScrollTo().assertIsDisplayed()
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
        compose.onNodeWithText("Train name or number").performScrollTo().performTextReplacement("1102")
        compose.onNodeWithContentDescription("11020 · Konark Express").assertIsDisplayed()
            .performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithText("Train 11020").assertIsDisplayed()
        compose.onNodeWithText("2 intermediate stations ▾").performClick()
        compose.onNodeWithText("Lingaraj Temple Road").assertIsDisplayed()

        compose.onNodeWithText("Map").performClick()
        compose.onNodeWithText("Route map").assertIsDisplayed()
        compose.onNodeWithText("State boundaries", substring = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("Zoom in").performClick()
        compose.onNodeWithContentDescription("Train route map", substring = true).performTouchInput {
            swipe(center, center + androidx.compose.ui.geometry.Offset(60f, 40f))
        }
        compose.onNodeWithContentDescription("Zoom out").performClick()
        compose.onNodeWithText("Fit route").performClick()
        compose.onNodeWithText("Timeline").performClick()
        val refresh = compose.onNodeWithContentDescription("Refresh live location")
        refresh.performClick().assertIsEnabled()
        refresh.performClick().assertIsEnabled()
        compose.onNodeWithText("NTES · Sample report refreshed").assertIsDisplayed()
        compose.onNodeWithContentDescription("Tracking mode: NTES. Switch to Cell Tower").performClick()
        compose.onNodeWithText("Switch").performClick()
        compose.onNodeWithContentDescription("Tracking mode: Cell Tower. Switch to GPS").performClick()
        compose.onNodeWithText("Switch").performClick()
        compose.onNodeWithContentDescription("Journey progress").performClick()
        compose.onNodeWithText("Learn this route").assertDoesNotExist()
        refresh.performClick()
        compose.onNodeWithText("GPS · Device location").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Recent searches").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun trackTrainStationSearchSwapsAndOpensMatchingService() {
        compose.onNodeWithText("Track Train").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText("From station")).fetchSemanticsNodes().isNotEmpty()
        }
        enterRailSuggestion("From station", "KUR", "Khurda Road Jn (KUR)")
        enterRailSuggestion("To station", "BBS", "Bhubaneswar (BBS)")
        compose.onNodeWithContentDescription("Swap stations").performClick()
        compose.onNodeWithText("From station").assertTextContains("Bhubaneswar (BBS)")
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
            enterRailSuggestion("From station", "TVC", "Trivandrum Central (TVC)")
            val name = "Howrah-New Delhi Rajdhani Express"
            enterRailSuggestion("Train name or number", "1230", "12301 · $name")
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
        enterRailSuggestion("From station", "Bhuban", "Bhubaneswar (BBS)")
        enterRailSuggestion("To station", "CSMT", "Mumbai CSMT (CSMT)")
        compose.onNodeWithText("Search Trains").performScrollTo().performClick()
        compose.onNodeWithText("BBS → CSMT").assertIsDisplayed()
        compose.onNodeWithText("Konark Express").assertIsDisplayed()
        compose.onNodeWithText("SL").assertIsDisplayed()
        compose.onNodeWithText("GN").assertIsDisplayed()
        compose.onNodeWithText("₹615").assertIsDisplayed()
        val secondDate = compose.onAllNodes(hasContentDescription("Journey date", substring = true))[1]
        secondDate.performClick().assertIsSelected()
        val refresh = compose.onNodeWithContentDescription("Refresh availability")
        refresh.performClick().assertIsEnabled()
        refresh.performClick().assertIsEnabled()
        org.junit.Assert.assertTrue(
            compose.onAllNodes(hasText("Sample checked", substring = true)).fetchSemanticsNodes().isNotEmpty()
        )
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("From station").performScrollTo().assertTextContains("Bhubaneswar (BBS)")
    }

    @Test
    fun searchTrainSwapsStationsAndUsesSelectedQuota() {
        compose.onNodeWithText("Search Train").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText("From station")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Quota").performScrollTo().performClick()
        compose.onNodeWithText("TQ · Tatkal").performClick()
        compose.onNodeWithText("Search by station").assertDoesNotExist()
        compose.onNodeWithText("Search by train").assertDoesNotExist()
        enterRailSuggestion("From station", "AGC", "Agra Cantt (AGC)")
        enterRailSuggestion("To station", "NDLS", "New Delhi (NDLS)")
        compose.onNodeWithContentDescription("Swap stations").performScrollTo().performClick()
        compose.onNodeWithText("From station").assertTextContains("New Delhi (NDLS)")
        compose.onNodeWithText("To station").assertTextContains("Agra Cantt (AGC)")
        compose.onNodeWithText("Search Trains").performScrollTo().performClick()
        compose.onNodeWithText("NDLS → AGC").assertIsDisplayed()
        compose.onNodeWithText("Shatabdi Express").assertIsDisplayed()
        compose.onNodeWithText("CC").assertIsDisplayed()
        compose.onNodeWithText("TQ").assertIsDisplayed()
        compose.onNodeWithText("₹1030").assertIsDisplayed()
    }

    private fun enterRailSuggestion(field: String, query: String, choice: String) {
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText(field)).fetchSemanticsNodes().isNotEmpty()
        }
        val input = compose.onNodeWithText(field)
        input.performScrollTo().performClick()
        input.performTextReplacement(query)
        compose.onNodeWithContentDescription(choice).assertIsDisplayed().performClick()
        input.assertTextContains(choice)
    }

    @Test
    fun otherOpensStationToolsAndReturnsToGrid() {
        compose.onNodeWithText("Other").performClick()
        compose.onNodeWithText("PNR").assertDoesNotExist()
        val upcoming = compose.onNodeWithText("Search Upcoming Trains").assertIsDisplayed()
        val amenities = compose.onNodeWithText("Search Station Amenities").assertIsDisplayed()
        org.junit.Assert.assertTrue(upcoming.fetchSemanticsNode().boundsInRoot.left < amenities.fetchSemanticsNode().boundsInRoot.left)

        upcoming.performClick()
        enterRailSuggestion("Station name or code", "BBS", "Bhubaneswar (BBS)")
        compose.onNodeWithText("Search").performClick()
        compose.onNodeWithContentDescription("Train filters").performClick()
        compose.onNodeWithText("Arrivals").performClick().assertIsSelected()
        compose.onNodeWithText("Departures").performClick().assertIsSelected()
        compose.onNodeWithText("Arrivals").assertIsSelected()
        compose.onNodeWithText("Delayed trains only").assertIsDisplayed()
        compose.onNodeWithText("Done").performClick()
        compose.onNodeWithContentDescription("Sort").performClick()
        compose.onNodeWithText("Earliest arrival").assertIsSelected()
        compose.onNodeWithText("Longest delay").performClick()
        compose.onNodeWithContentDescription("Sort").performClick()
        compose.onNodeWithText("Longest delay").assertIsSelected()
        androidx.test.espresso.Espresso.pressBack()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Recent searches").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()

        amenities.performClick()
        enterRailSuggestion("Station name or code", "BBS", "Bhubaneswar (BBS)")
        compose.onNodeWithText("Search").performClick()
        compose.onNodeWithText("Waiting rooms").performClick()
        compose.onNodeWithText("Sample rooms near the main concourse.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Close amenity details").performClick()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithContentDescription("Back").performClick()
        upcoming.assertIsDisplayed()
    }

    @Test
    fun otherOpensDisruptionsFareAndDelayHistory() {
        compose.onNodeWithText("Other").performClick()

        compose.onNodeWithText("Cancelled Train List").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Filters").performClick()
        compose.onNodeWithText("Fully cancelled").performClick()
        compose.onNodeWithText("Diverted").performClick()
        androidx.test.espresso.Espresso.pressBack()
        compose.onNodeWithText("12841 · Coromandel Express").assertDoesNotExist()
        compose.onNodeWithContentDescription("Sort").performClick()
        compose.onNodeWithText("Latest reports").assertIsSelected()
        compose.onNodeWithText("Train number").performClick()
        compose.onNodeWithText("11020 · Konark Express").performScrollTo().performClick()
        compose.onNodeWithText("The sample departure from Bhubaneswar is cancelled for the entire route.")
            .performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()

        compose.onNodeWithText("Fare Price Calculator").performScrollTo().performClick()
        enterRailSuggestion("Train name or number", "11020", "11020 · Konark Express")
        compose.onNodeWithText("Journey date", substring = true).performScrollTo().performClick()
        androidx.test.espresso.Espresso.onView(
            androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom(android.widget.DatePicker::class.java)
        ).check { view, error ->
            if (error != null) throw error
            val minimum = java.time.Instant.ofEpochMilli((view as android.widget.DatePicker).minDate)
                .atZone(java.time.ZoneId.systemDefault()).toLocalDate()
            org.junit.Assert.assertEquals(java.time.LocalDate.now(java.time.ZoneId.of("Asia/Kolkata")), minimum)
        }
        androidx.test.espresso.Espresso.pressBack()
        compose.onNodeWithText("From station").assertTextContains("Bhubaneswar (BBS)")
        compose.onNodeWithText("To station").performScrollTo().performClick()
        compose.onNodeWithText("Khurda Road (KUR)").performScrollTo().performClick()
        compose.onNodeWithText("Class").performScrollTo().performClick()
        compose.onNodeWithText("2A").performClick()
        compose.onNodeWithText("Quota").performScrollTo().performClick()
        compose.onNodeWithText("Ladies (LD)").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Lower Berth / Senior Citizen (SS)").performScrollTo().performClick()
        compose.onNodeWithText("Calculate fare").performScrollTo().performClick()
        compose.onNodeWithText("Fare estimate").assertIsDisplayed()
        compose.onNodeWithText("Train number").assertDoesNotExist()
        compose.onNodeWithText("2A · Lower Berth / Senior Citizen", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Estimated total").performScrollTo().assertIsDisplayed()
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Calculate another fare").performScrollTo().performClick()
        compose.onNodeWithText("Train name or number").assertTextContains("11020 · Konark Express")
        compose.onNodeWithText("Calculate fare").performScrollTo().performClick()
        androidx.test.espresso.Espresso.pressBack()
        compose.onNodeWithText("Fare Price Calculator").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()

        compose.onNodeWithTag("Other tools").performScrollToNode(hasText("Train Delays"))
        compose.onNodeWithText("Train Delays").performClick()
        enterRailSuggestion("Train name or number", "11020", "11020 · Konark Express")
        compose.onNodeWithText("Show delay history").performScrollTo().performClick()
        compose.onNodeWithText("Delay history").assertIsDisplayed()
        compose.onNodeWithText("Average delay", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Destination average", substring = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Show delay history").assertExists()

        compose.onNodeWithText("Settings").performClick()
        compose.onNodeWithText("Search Train").assertDoesNotExist()
        compose.onNodeWithText("Home").performClick()
        compose.onNodeWithText("Track Train").assertIsDisplayed()
    }

    @Test
    fun backgroundMotionRequiresConfirmationAndPersists() {
        val preferences = compose.activity.getSharedPreferences("railexpert", 0)
        val motionKey = "theme_background_motion"
        val designKey = "theme_background_design"
        val previousMotion = preferences.getString(motionKey, null)
        val previousDesign = preferences.getString(designKey, null)
        val artworkKey = "theme_background_artwork"
        val previousArtwork = preferences.getString(artworkKey, null)
        val warning = compose.onNodeWithContentDescription("Moving backgrounds may use more battery")
        try {
            compose.runOnIdle { preferences.edit().remove(motionKey).putString(designKey, "WAVES").commit() }
            compose.activityRule.scenario.recreate()
            compose.onNodeWithText("Settings").performClick()
            compose.onNodeWithText("App Theme").performScrollTo().performClick()
            val motion = compose.onNodeWithText("Background Motion")
            motion.performScrollTo().assertTextContains("Static")
            warning.assertDoesNotExist()

            motion.performClick()
            compose.onNodeWithText("Moving").performClick()
            compose.onNodeWithText("Enable moving backgrounds?").assertIsDisplayed()
            compose.onNodeWithText("Cancel").performClick()
            motion.performScrollTo().assertTextContains("Static")
            warning.assertDoesNotExist()

            motion.performClick()
            compose.onNodeWithText("Moving").performClick()
            compose.onNodeWithText("Enable motion").performClick()
            motion.performScrollTo().assertTextContains("Moving")
            warning.assertDoesNotExist()
            compose.activityRule.scenario.recreate()
            motion.performScrollTo().assertTextContains("Moving")
            warning.assertDoesNotExist()

            motion.performClick()
            compose.onNodeWithText("Static").performClick()
            motion.performScrollTo().assertTextContains("Static")
            warning.assertDoesNotExist()
            val artwork = compose.onNodeWithText("Background Image")
            listOf("Coastal Sunrise", "Hill Country", "Night Express").forEach { scene ->
                artwork.performScrollTo().performClick()
                compose.onNodeWithText(scene).performClick()
                artwork.assertTextContains(scene)
            }
            compose.activityRule.scenario.recreate()
            artwork.performScrollTo().assertTextContains("Night Express")
            compose.onNodeWithText("Import background").performScrollTo().assertIsDisplayed()
        } finally {
            compose.runOnIdle {
                preferences.edit().putString(motionKey, previousMotion).putString(designKey, previousDesign).putString(artworkKey, previousArtwork).commit()
            }
        }
    }

    @Test
    fun settingsThemePersistsAndClockFormatsChange() {
        val preferences = compose.activity.getSharedPreferences("railexpert", 0)
        val previousClock = preferences.getString("clock_format", null)
        val themeKeys = listOf("appearance", "theme_palette", "theme_background", "theme_background_design",
            "theme_background_motion", "theme_background_artwork", "theme_background_import")
        val previousTheme = themeKeys.associateWith { preferences.getString(it, null) }
        try {
            compose.onNodeWithText("Settings").performClick()
            compose.onNodeWithText("12-hour").performScrollTo().performClick().assertIsSelected()
            org.junit.Assert.assertEquals("HOUR_12", preferences.getString("clock_format", null))

            compose.onNodeWithText("App Theme").performScrollTo().performClick()
            compose.onNodeWithText("Live Preview").assertIsDisplayed()
            fun choose(label: String, value: String) {
                compose.onNodeWithText(label).performScrollTo().performClick()
                compose.onNodeWithText(value).performScrollTo().performClick()
                compose.onNodeWithText(label).performScrollTo().assertTextContains(value)
            }
            listOf("Porcelain", "Sand", "Meadow", "Blossom", "Ink", "Espresso", "Deep Sea", "Plum Night")
                .forEach { choose("Appearance", it) }
            listOf("Marigold", "Sapphire", "Peony", "Copper", "Moss", "Aquamarine", "Cranberry",
                "Wisteria", "Persimmon", "Spruce", "Cerulean", "Stone")
                .forEach { choose("Color Palette", it) }
            listOf("Side Fade", "Diagonal Wash", "Halo", "Edge Glow", "Dusk Bands", "Soft Split")
                .forEach { choose("Background Style", it) }
            listOf("Herringbone", "Crosshatch", "Honeycomb", "Brickwork", "Pinstripe", "Timetable Marks",
                "Circuit Paths", "Constellation", "Fan Arcs", "Eddies", "Scallops", "Interchange",
                "Switchback", "Bridges", "Tunnels", "Staircase", "Ripple Rings", "Loops", "Braid", "Mosaic")
                .forEach { choose("Background Design", it) }

            compose.activityRule.scenario.recreate()
            compose.onNodeWithText("Background Design").performScrollTo().assertTextContains("Mosaic")
            compose.onNodeWithText("Appearance").performScrollTo().assertTextContains("Plum Night")
            compose.onNodeWithText("Color Palette").performScrollTo().assertTextContains("Stone")
            compose.onNodeWithText("Background Style").performScrollTo().assertTextContains("Soft Split")

            compose.onNodeWithText("Reset to Default").performScrollTo().performClick()
            listOf("Appearance · System", "Color palette · Ocean", "Background style · Simplified", "Background design · None").forEach {
                compose.onNodeWithText(it).assertIsDisplayed()
            }
            compose.onNodeWithText("Cancel").performClick()
            compose.onNodeWithText("Background Style").performScrollTo().assertTextContains("Soft Split")
            compose.onNodeWithText("Reset to Default").performScrollTo().performClick()
            compose.onNodeWithText("Reset theme").performClick()
            compose.onNodeWithText("Appearance").performScrollTo().assertTextContains("System")
            compose.onNodeWithText("Color Palette").performScrollTo().assertTextContains("Ocean")
            compose.onNodeWithText("Background Style").performScrollTo().assertTextContains("Simplified")
            compose.onNodeWithText("Background Design").performScrollTo().assertTextContains("None")

            androidx.test.espresso.Espresso.pressBack()
            compose.onNodeWithText("Help & Support").performScrollTo().performClick()
            listOf("Policies and Legal", "Report a Bug", "Source Code", "License").forEach { label ->
                compose.onNodeWithText(label).performScrollTo().assertIsDisplayed()
                compose.onNode(hasText(label) and hasClickAction()).assertExists()
            }
            androidx.test.espresso.Espresso.pressBack()
            compose.onNodeWithText("Change retention").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Go to Bin").performScrollTo().performClick()
            compose.onNodeWithText("Bin").assertIsDisplayed()
            androidx.test.espresso.Espresso.pressBack()
            compose.onNodeWithText("Go to Bin").performScrollTo().assertIsDisplayed()


            compose.onNodeWithText("Other").performClick()
            compose.onNodeWithText("Cancelled Train List").performScrollTo().performClick()
            org.junit.Assert.assertTrue(compose.onAllNodes(hasText("M", substring = true)).fetchSemanticsNodes()
                .flatMap { it.config.getOrElse(androidx.compose.ui.semantics.SemanticsProperties.Text) { emptyList() } }
                .any { it.text.matches(Regex("""\d{1,2}:\d{2}:\d{2} [AP]M""")) })
            compose.onAllNodes(hasText(" IST", substring = true)).assertCountEquals(0)
        } finally {
            compose.runOnIdle {
                val editor = preferences.edit().putString("clock_format", previousClock)
                previousTheme.forEach { (key, value) -> editor.putString(key, value) }
                editor.commit()
            }
        }
    }
}
