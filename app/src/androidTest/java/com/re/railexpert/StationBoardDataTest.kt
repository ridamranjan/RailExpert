package com.re.railexpert

import com.re.railexpert.screen.others.upcomingtrains.boardTrains
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class StationBoardDataTest {
    @Test
    fun readsStationMovementsSeparatelyAcrossMidnight() {
        val rows = JSONArray("""
            [
              {"trainNo":"12138","trainName":"Sample Mail","sourceName":"Origin","destName":"Destination",
                "platform":"3",
                "arrival":{"scheduled":"23:55","actual":"00:10","delay":"15 Mins.","delayed":true},
                "departure":{"scheduled":"00:15","actual":"00:15","delay":"On Time","delayed":false}},
              {"trainNo":"64432","trainName":"Sample Local","arrival":{"actual":"SRC","scheduled":""},
                "departure":{"scheduled":"23:50","actual":"23:50","delayed":false}},
              {"trainNo":"10001","arrival":{"scheduled":"06:00","actual":"16:00","delay":"+600 min"},
                "departure":{"scheduled":"06:10","actual":"12:10","delay":"06:00 hr"}}
            ]
        """.trimIndent()).boardTrains()
        assertEquals(15, rows[0].delay)
        assertEquals("00:10", rows[0].arrival?.expected)
        assertTrue(checkNotNull(rows[0].arrival).showsExpected)
        assertFalse(checkNotNull(rows[0].departure).showsExpected)
        assertTrue(rows[1].onTime)
        assertEquals("On Time", rows[0].departure?.delayLabel)
        assertNull(rows[1].arrival)
        assertEquals("10 hrs late", rows[2].arrival?.delayLabel)
        assertEquals("6 hrs late", rows[2].departure?.delayLabel)
        val anchor = LocalTime.of(23, 40)
        assertTrue(checkNotNull(rows[1].departure).sortTime(anchor) < checkNotNull(rows[0].departure).sortTime(anchor))
    }
}
