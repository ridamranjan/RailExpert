package com.re.railexpert.screen.others.traindelays

import androidx.compose.runtime.Composable
import com.re.railexpert.screen.others.OtherFeatureCard
import com.re.railexpert.screen.others.OtherFeatureIcon

@Composable
internal fun TrainDelaysCard(open: () -> Unit) {
    OtherFeatureCard("Train Delays", OtherFeatureIcon.DELAYS, open)
}
