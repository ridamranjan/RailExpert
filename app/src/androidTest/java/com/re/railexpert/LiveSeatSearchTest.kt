package com.re.railexpert

import com.re.railexpert.screen.searchtrain.MockSeatStatus
import com.re.railexpert.screen.searchtrain.SeatSchedule
import com.re.railexpert.screen.searchtrain.seatQuotes
import com.re.railexpert.screen.searchtrain.bookableClasses
import com.re.railexpert.screen.searchtrain.SeatBooking
import com.re.railexpert.screen.searchtrain.SeatQuota
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LiveSeatSearchTest {
    @Test
    fun confirmTktLinkCarriesAllSelectedBookingFields() {
        val booking = SeatBooking("12002", "Sample Express", "NDLS", "AGC",
            LocalDate.of(2026, 12, 10), "CC", SeatQuota.TQ)
        assertEquals(
            "https://www.confirmtkt.com/rbooking/seat-availability/12002/NDLS/AGC/CC/TQ/10-12-2026",
            booking.confirmTktUrl.toString()
        )
    }

    @Test
    fun excludesClassesMissingFromEitherPublishedList() {
        assertEquals(listOf("CC"), bookableClasses(setOf("CC", "EC"), listOf("CC", "SL")))
        assertEquals(emptyList<String>(), bookableClasses(setOf("CC", "EC"), emptyList()))
        assertEquals(listOf("CC", "EC"), bookableClasses(setOf("CC", "EC"), null))
    }

    @Test
    fun verifiesRunningDayAgainstOriginForLaterBoardingStops() {
        val schedule = SeatSchedule(listOf("3A"), "1000000", boardingDay = 2)
        assertTrue(schedule.runsOn(LocalDate.of(2026, 12, 8)))
        assertFalse(schedule.runsOn(LocalDate.of(2026, 12, 7)))
    }

    @Test
    fun preservesDatedStatusesFareAndProviderPrediction() {
        val quotes = JSONObject("""
            {
              "fare": {"totalFare":565},
              "availability": [
                {"date":"9-12-2026","status":"WAITLIST","availabilityText":"WL 39","predictionPercentage":34},
                {"date":"10-12-2026","status":"AVAILABLE","availabilityText":"AVL 4"},
                {"date":"11-12-2026","status":"WAITLIST","availabilityText":"RAC 14"},
                {"date":"12-12-2026","status":"WAITLIST","availabilityText":"REGRET/WL 1"}
              ]
            }
        """.trimIndent()).seatQuotes()

        val waitlist = quotes.getValue(LocalDate.of(2026, 12, 9))
        assertEquals(MockSeatStatus.WAITLIST, waitlist.status)
        assertEquals("565", waitlist.fare)
        assertEquals(34, waitlist.chance)
        assertEquals(MockSeatStatus.FEW, quotes.getValue(LocalDate.of(2026, 12, 10)).status)
        assertEquals(MockSeatStatus.RAC, quotes.getValue(LocalDate.of(2026, 12, 11)).status)
        assertEquals(MockSeatStatus.UNAVAILABLE, quotes.getValue(LocalDate.of(2026, 12, 12)).status)
    }
}
