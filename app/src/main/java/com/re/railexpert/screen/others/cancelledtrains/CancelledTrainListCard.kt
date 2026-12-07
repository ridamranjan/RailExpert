package com.re.railexpert.screen.others.cancelledtrains

import androidx.compose.runtime.Composable
import com.re.railexpert.screen.others.OtherFeatureCard
import com.re.railexpert.screen.others.OtherFeatureIcon

@Composable
internal fun CancelledTrainListCard(open: () -> Unit) {
    OtherFeatureCard("Cancelled Train List", OtherFeatureIcon.CANCELLATIONS, open)
}
