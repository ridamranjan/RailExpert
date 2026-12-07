package com.re.railexpert

import com.re.railexpert.screen.track.toTrackRun
import com.re.railexpert.screen.track.toV2TrackRun
import com.re.railexpert.screen.track.DevicePosition
import com.re.railexpert.screen.track.nearestScheduledStop
import com.re.railexpert.screen.track.selectDeviceFix
import android.location.Location
import com.re.railexpert.data.station.StationEntry
import com.re.railexpert.screen.track.SampleTrain
import com.re.railexpert.screen.track.TrackStop
import com.re.railexpert.screen.track.mapPoint
import com.re.railexpert.screen.track.routeMapConnections
import com.re.railexpert.screen.track.scheduledOriginDate
import com.re.railexpert.screen.track.withTimetableCoordinates
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

class LiveTrackDataTest {
    @Test
    fun mapUsesTimetableCoordinatesAndBreaksAtGapsAndImplausibleJumps() {
        val origin = TrackStop(StationEntry("HWH", "Howrah"), null, "17:35",
            latitude = 22.583, longitude = 88.342)
        val scheduled = TrackStop(StationEntry("KGP", "Kharagpur"), "19:15", "19:20",
            distance = 115, latitude = 22.338, longitude = 87.325)
        val missing = TrackStop(StationEntry("MID", "Passing station"), null, null, distance = 125, intermediate = true)
        val wrong = TrackStop(StationEntry("END", "End"), null, null, distance = 130, latitude = 13.07, longitude = 80.26)
        val live = SampleTrain("12663", "Howrah–Tiruchirappalli", listOf(
            origin, scheduled.copy(latitude = 0.0, longitude = 0.0), missing, wrong
        ))
        val route = live.withTimetableCoordinates(live.copy(route = listOf(origin, scheduled))).route
        assertEquals(scheduled.mapPoint(), route[1].mapPoint())
        assertEquals(listOf(true, false, false), routeMapConnections(route, route.map { it.mapPoint() }))
        val impossible = listOf(scheduled, wrong)
        assertEquals(listOf(false), routeMapConnections(impossible, impossible.map { it.mapPoint() }))
    }

    @Test
    fun usesNetworkFixWhenSatelliteFixIsStale() {
        val now = 120_000_000_000L
        val network = Location("network").apply {
            accuracy = 150f
            elapsedRealtimeNanos = now - 5_000_000_000L
        }
        val gps = Location("gps").apply {
            accuracy = 10f
            elapsedRealtimeNanos = now - 20_000_000_000L
        }
        assertEquals(network, selectDeviceFix(listOf(gps, network), now))
        gps.elapsedRealtimeNanos = now - 1_000_000_000L
        assertEquals(gps, selectDeviceFix(listOf(network, gps), now))
    }

    @Test
    fun v2UsesItsReportedRunDateAndPreservesPassingStations() {
        val report = JSONObject("""
            {
              "trainInfo": [{"number":"12951","name":"Sample Express"}],
              "startDate": "01-Dec-2026",
              "lastUpdatedAt": "01-Dec-2026 15:20",
              "status": "running",
              "isLive": true,
              "currentLocation": {"stnCode":"MID"},
              "route": [
                {"stnCode":"SRC","stnName":"Origin","isHalt":true,
                  "coordinates":{"latitude":20.01,"longitude":80.01}},
                {"stnCode":"MID","stnName":"Passing","isHalt":false,
                  "coordinates":{"latitude":20.0,"longitude":80.0}}
              ]
            }
        """.trimIndent())
        val date = LocalDate.of(2026, 12, 1)
        val run = checkNotNull(report.toV2TrackRun("12951", date))
        assertEquals("RailKit v2", run.live?.source)
        assertEquals("01-Dec-2026 15:20", run.live?.updated)
        assertEquals(1, run.live?.currentIndex)
        assertTrue(run.route[1].intermediate)
        assertEquals(null, run.nearestScheduledStop(DevicePosition(20.0, 80.0), 250f))
        assertEquals(null, report.toV2TrackRun("12951", date.plusDays(1)))
    }

    @Test
    fun usesLatestScheduledOriginDepartureInIndia() {
        val monday = ZonedDateTime.parse("2026-12-07T09:00:00Z")
        val departure = LocalTime.of(23, 55)
        assertEquals(LocalDate.of(2026, 12, 6), scheduledOriginDate("0010011", departure, monday))
        assertEquals(LocalDate.of(2026, 11, 30), scheduledOriginDate("1000000", departure, monday))
        assertEquals(LocalDate.of(2026, 12, 7), scheduledOriginDate("1000000", LocalTime.NOON, monday))
        assertEquals(null, scheduledOriginDate("", departure, monday))
    }

    @Test
    fun preservesIntermediateStationsAcrossMidnight() {
        val report = JSONObject("""
            {
              "trainName": "Sample Express",
              "currentStationCode": "MID",
              "progress": { "currentStationIndex": 1, "journeyStatus": "running" },
              "timeline": [
                {
                  "type": "stoppage", "stationCode": "SRC",
                  "departure": { "scheduled": "23:45 31-Dec", "actual": "23:48 31-Dec" }
                },
                {
                  "type": "intermediate", "stationCode": "MID",
                  "arrival": { "scheduled": "00:02 01-Jan", "actual": "00:05 01-Jan" },
                  "coordinates": { "latitude": 20.1, "longitude": 80.1 }
                },
                { "type": "stoppage", "stationCode": "END", "arrival": { "scheduled": "00:20 01-Jan" } }
              ]
            }
        """.trimIndent())

        val train = report.toTrackRun("12951", LocalDate.of(2026, 12, 31))

        assertEquals(listOf("SRC", "MID", "END"), train.route.map { it.station.code })
        assertEquals(listOf(1, 2, 2), train.route.map { it.day })
        assertTrue(train.route[1].intermediate)
        assertEquals("00:05", train.route[1].observedArrival)
        assertEquals(20.1, train.route[1].latitude)
        assertEquals(1, train.live?.currentIndex)
    }
}
