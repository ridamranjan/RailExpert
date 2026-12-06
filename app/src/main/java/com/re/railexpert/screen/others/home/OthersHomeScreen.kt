package com.re.railexpert.screen.others.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.re.railexpert.screen.others.cancelledticket.CancelledTicketCard
import com.re.railexpert.screen.others.farepricecalculator.FarePriceCalculatorCard
import com.re.railexpert.screen.others.stationamenities.StationAmenitiesCard
import com.re.railexpert.screen.others.traindelays.TrainDelaysCard
import com.re.railexpert.screen.others.upcomingtrains.UpcomingTrainsCard

@Composable
internal fun OthersHomeScreen() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "upcoming") { UpcomingTrainsCard() }
            item(key = "amenities") { StationAmenitiesCard() }
            item(key = "cancellations") { CancelledTicketCard() }
            item(key = "fare") { FarePriceCalculatorCard() }
            item(key = "delays") { TrainDelaysCard() }
        }
    }
}
