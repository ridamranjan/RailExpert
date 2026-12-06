package com.re.railexpert.screen.others.stationamenities

import androidx.compose.runtime.Composable
import com.re.railexpert.screen.others.OtherFeatureCard
import com.re.railexpert.screen.others.OtherFeatureIcon

@Composable
internal fun StationAmenitiesCard(open: () -> Unit) {
    OtherFeatureCard("Search Station Amenities", OtherFeatureIcon.AMENITIES, open)
}
