package com.re.railexpert.screen.others.upcomingtrains

import androidx.compose.runtime.Composable
import com.re.railexpert.screen.others.OtherFeatureCard
import com.re.railexpert.screen.others.OtherFeatureIcon

@Composable
internal fun UpcomingTrainsCard(open: () -> Unit) {
    OtherFeatureCard("Search Upcoming Trains", OtherFeatureIcon.UPCOMING, open)
}
