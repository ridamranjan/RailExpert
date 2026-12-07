package com.re.railexpert

import com.re.railexpert.screen.others.traindelays.delayReport
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TrainDelayDataTest {
    @Test
    fun preservesReportedAveragesAndDistinguishesZeroFromMissing() {
        val report = JSONObject("""
            {"trainNo":"22811","trainName":"TEJAS RAJ EXP",
             "period":{"fromDate":"07-09-2026","toDate":"07-12-2026"},
             "summary":{"totalRuns":26,"averageDelayMinutes":10.6,"averageDestinationArrivalDelayMinutes":8.5},
             "stations":[
               {"stationCode":"BBS","stationName":"BHUBANESWAR",
                "arrival":{"averageDelayMinutes":null},"departure":{"averageDelayMinutes":0}},
               {"stationCode":"CTC","arrival":{"averageDelayMinutes":14.8},"departure":{"averageDelayMinutes":16.2}},
               {"stationCode":"NDLS","arrival":{"averageDelayMinutes":null}}
             ]}
        """.trimIndent()).delayReport("22811")

        assertEquals(26, report.totalRuns)
        assertEquals(10.6, report.averageMinutes)
        assertEquals(8.5, report.destinationArrivalMinutes)
        assertEquals(2, report.stations.size)
        assertNull(report.stations.first().arrivalMinutes)
        assertEquals(0.0, report.stations.first().departureMinutes)
        assertEquals(14.8, report.stations[1].arrivalMinutes)
        assertEquals(16.2, report.stations[1].departureMinutes)
    }
}
