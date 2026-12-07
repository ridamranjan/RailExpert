package com.re.railexpert.screen.others.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.re.railexpert.LandingHeader
import androidx.compose.material3.LocalContentColor
import com.re.railexpert.screen.others.FeatureGlyph
import com.re.railexpert.screen.others.OtherFeatureIcon
import com.re.railexpert.screen.others.cancelledtrains.CancelledTrainListCard
import com.re.railexpert.screen.others.cancelledtrains.CancelledTrainListScreen
import com.re.railexpert.screen.others.farepricecalculator.FarePriceCalculatorCard
import com.re.railexpert.screen.others.farepricecalculator.FarePriceCalculatorScreen
import com.re.railexpert.screen.others.stationamenities.StationAmenitiesCard
import com.re.railexpert.screen.others.stationamenities.StationAmenitiesScreen
import com.re.railexpert.screen.others.traindelays.TrainDelaysCard
import com.re.railexpert.screen.others.traindelays.TrainDelaysScreen
import com.re.railexpert.screen.others.upcomingtrains.UpcomingTrainsCard
import com.re.railexpert.screen.others.upcomingtrains.UpcomingTrainsScreen

private enum class OtherRoute { UPCOMING, AMENITIES, CANCELLATIONS, FARE, DELAYS }

@Composable
internal fun OthersHomeScreen() {
    var route by rememberSaveable { mutableStateOf<OtherRoute?>(null) }
    val close: () -> Unit = { route = null }
    BackHandler(route != null, onBack = close)
    val selected = route
    if (selected != null) {
        key(selected) {
            when (selected) {
                OtherRoute.UPCOMING -> UpcomingTrainsScreen(close)
                OtherRoute.AMENITIES -> StationAmenitiesScreen(close)
                OtherRoute.CANCELLATIONS -> CancelledTrainListScreen(close)
                OtherRoute.FARE -> FarePriceCalculatorScreen(close)
                OtherRoute.DELAYS -> TrainDelaysScreen(close)
            }
        }
        return
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 156.dp),
            modifier = Modifier.widthIn(max = 680.dp).fillMaxSize().testTag("Other tools"),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "header", span = { GridItemSpan(maxLineSpan) }) {
                LandingHeader("Railway tools") { FeatureGlyph(OtherFeatureIcon.UPCOMING, LocalContentColor.current) }
            }
            item(key = "upcoming") { UpcomingTrainsCard { route = OtherRoute.UPCOMING } }
            item(key = "amenities") { StationAmenitiesCard { route = OtherRoute.AMENITIES } }
            item(key = "cancellations") { CancelledTrainListCard { route = OtherRoute.CANCELLATIONS } }
            item(key = "fare") { FarePriceCalculatorCard { route = OtherRoute.FARE } }
            item(key = "delays") { TrainDelaysCard { route = OtherRoute.DELAYS } }
        }
    }
}
