package com.re.railexpert

import com.re.railexpert.data.station.StationEntry
import com.re.railexpert.data.train.TrainEntry
import com.re.railexpert.screen.others.farepricecalculator.FareRoute
import com.re.railexpert.screen.others.farepricecalculator.FareStop
import com.re.railexpert.screen.others.farepricecalculator.fareBreakdown
import com.re.railexpert.screen.others.farepricecalculator.sampleFareRoutes
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class FareDataTest {
    @Test
    fun routeAcceptsStationsInTravelOrder() {
        val route = sampleFareRoutes.first { it.train.number == "12002" }
        assertNotNull(route.segment("NDLS", "AGC"))
        assertNull(route.segment("AGC", "NDLS"))
        assertEquals(listOf("CC", "EC"), route.classes)
    }

    @Test
    fun resolvesNextRunningDateFor22811AndAccountsForBoardingDay() {
        val origin = FareStop(StationEntry("BBS", "Bhubaneswar"), 0, 1)
        val secondDay = FareStop(StationEntry("CNB", "Kanpur"), 1_300, 2)
        val route = FareRoute(TrainEntry("22811", "Tejas Rajdhani"), listOf(origin, secondDay),
            listOf("1A", "2A", "3A"), "0010001")
        val monday = LocalDate.of(2026, 12, 7)
        assertFalse(route.runsOn(monday, origin))
        assertEquals(LocalDate.of(2026, 12, 9), route.nextBoardingDate(monday, origin))
        assertEquals(monday, route.nextBoardingDate(monday, secondDay))
    }

    @Test
    fun usesRailKitTotalAndKeepsThePriceComponents() {
        val quote = JSONObject("""{"distance":195,"baseFare":335,"reservation":40,"gst":28,"totalFare":605}""")
            .fareBreakdown()
        assertEquals("605", quote.total)
        assertEquals("28", quote.lines.toMap()["GST"])
        assertEquals(195, quote.distance)
    }
}
