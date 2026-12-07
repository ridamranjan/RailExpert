package com.re.railexpert

import androidx.test.platform.app.InstrumentationRegistry
import com.re.railexpert.screen.common.ClockFormat
import com.re.railexpert.screen.pnr.pnrScheduleLabel
import com.re.railexpert.screen.settings.GitHubPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsSupportTest {
    @Test
    fun formatsPnrClocksEmbeddedInDepartureAndArrivalDates() {
        assertEquals("Dec 23, 2026 20:35:00",
            pnrScheduleLabel("Dec 23, 2026 8:35:00 PM", "", ClockFormat.HOUR_24))
        assertEquals("Dec 25, 2026 02:33:00",
            pnrScheduleLabel("Dec 25, 2026 2:33:00 AM", "", ClockFormat.HOUR_24))
        assertEquals("Dec 23, 2026 8:35:00 PM",
            pnrScheduleLabel("Dec 23, 2026 20:35:00", "", ClockFormat.HOUR_12))
        assertEquals("23 Dec · 20:35", pnrScheduleLabel("2026-12-23", "8:35 PM", ClockFormat.HOUR_24))
    }

    @Test
    fun formatsClocksInProviderTextWithoutChangingDelayDurations() {
        val source = "Revised departure 07-Dec-2026 16:30:01. Delayed 03:30 hrs. late."
        val converted = ClockFormat.HOUR_12.formatText(source)
        assertEquals("Revised departure 07-Dec-2026 4:30:01 PM. Delayed 03:30 hrs. late.", converted)
        assertEquals(source, ClockFormat.HOUR_24.formatText(converted))
        assertEquals("12:05 AM", ClockFormat.HOUR_12.formatText("00:05"))
        assertEquals("12:05 PM", ClockFormat.HOUR_12.formatText("12:05"))
    }

    @Test
    fun omitsRailwayZoneLabelsInBothFormats() {
        val source = "Updated 07-Dec-2026 16:30:01 IST. Departure 17:20 (IST). Late by 01:05 hrs."
        assertEquals("Updated 07-Dec-2026 4:30:01 PM. Departure 5:20 PM. Late by 01:05 hrs.",
            ClockFormat.HOUR_12.formatText(source))
        assertEquals("Updated 07-Dec-2026 16:30:01. Departure 17:20. Late by 01:05 hrs.",
            ClockFormat.HOUR_24.formatText(source))
    }

    @Test
    fun bundlesLicensesAndDerivesLinksFromTheRepository() {
        val assets = InstrumentationRegistry.getInstrumentation().targetContext.assets
        fun read(path: String) = assets.open(path).bufferedReader().use { it.readText() }
        assertTrue(read("licenses/RailExpert-MIT.txt").contains("RailExpert contributors"))
        val apache = read("licenses/Apache-2.0.txt")
        assertTrue(apache.contains("END OF TERMS AND CONDITIONS"))
        assertFalse(apache.contains("APACHE HTTP SERVER SUBCOMPONENTS"))
        assertTrue(read("railway/NOTICE.txt").contains("CC BY 2.5 India"))
        val base = GitHubPage.REPOSITORY.url
        assertEquals(base?.plus("/issues/new"), GitHubPage.ISSUES.url)
        assertEquals(base?.plus("/blob/HEAD/LICENSE"), GitHubPage.LICENSE.url)
    }
}
