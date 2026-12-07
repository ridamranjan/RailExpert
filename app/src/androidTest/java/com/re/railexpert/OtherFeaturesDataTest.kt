package com.re.railexpert

import com.re.railexpert.screen.others.cancelledtrains.DisruptionType
import com.re.railexpert.screen.others.cancelledtrains.disruptions
import com.re.railexpert.screen.others.stationamenities.facilityGroups
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OtherFeaturesDataTest {
    @Test
    fun amenitiesDistinguishUnavailableFromUnreported() {
        val amenities = JSONObject("""
            {"platforms":"1-2, 3", "retiringRoomCount":0, "wheelchairAvailable":true, "parkingAvailable":null}
        """.trimIndent()).facilityGroups().flatMap { it.facilities }.associateBy { it.label }
        assertEquals("1-2, 3", amenities.getValue("Platforms").value)
        assertFalse(amenities.getValue("Retiring rooms").available)
        assertTrue(amenities.getValue("Wheelchairs").available)
        assertFalse(amenities.containsKey("Parking"))
    }

    @Test
    fun noticesKeepAffectedSegmentAndDifferentRunsOfSameTrain() {
        val notices = JSONObject("""
            {
              "partiallyCancelledTrains":[
                {"trainNo":"07372","trainName":"Sample Express","journeyDate":"07-12-2026",
                  "cancelledSegment":{"from":{"code":"KWP","name":"Khatipura"},"to":{"code":"JP","name":"Jaipur"}},
                  "reason":"Track work"},
                {"trainNo":"07372","trainName":"Sample Express","journeyDate":"08-12-2026"}
              ],
              "rescheduledTrains":[{"trainNo":"01054","revisedDeparture":"07-Dec-2026 13:30"}]
            }
        """.trimIndent()).disruptions()
        assertEquals(3, notices.map { it.key }.distinct().size)
        assertEquals(DisruptionType.PARTIAL, notices[0].type)
        assertTrue(notices[0].matches("Jaipur"))
        assertEquals("Track work", notices[0].details.toMap()["Reason"])
        assertEquals("07-Dec-2026 13:30", notices[2].details.toMap()["Revised departure"])
    }
}
