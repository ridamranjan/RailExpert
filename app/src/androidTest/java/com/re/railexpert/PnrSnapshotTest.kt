package com.re.railexpert

import com.re.railexpert.backend.api.PnrSnapshot
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PnrSnapshotTest {
    @Test
    fun readsNestedRailKitReservation() {
        val snapshot = PnrSnapshot(JSONObject("""
            {
              "pnr": "0123456789",
              "train": { "number": "12951", "name": "Sample Express" },
              "journey": {
                "dateOfJourney": "2026-12-07",
                "class": "3A",
                "source": { "code": "NDLS", "name": "New Delhi" },
                "destination": { "code": "MMCT" }
              },
              "chart": { "status": "Chart Prepared" },
              "booking": { "fare": 1580 },
              "passengers": [{
                "serialNumber": 1,
                "booking": { "details": "RAC 2" },
                "current": { "status": "CNF", "coach": "B2", "berthNo": 35 }
              }]
            }
        """.trimIndent()))

        assertTrue(snapshot.isValidFor("0123456789"))
        assertEquals("New Delhi", snapshot.source)
        assertEquals("NDLS", snapshot.sourceCode)
        assertEquals("MMCT", snapshot.destinationCode)
        assertEquals("MMCT", snapshot.destination)
        assertEquals("3A", snapshot.field("journeyClass"))
        assertEquals("1580", snapshot.field("bookingFare"))
        assertEquals("RAC 2", snapshot.passengers.single().booking)
        assertEquals("CNF · B2 · 35", snapshot.passengers.single().current)
    }
}
