package com.re.railexpert.screen.others.cancelledticket

import androidx.compose.runtime.Composable
import com.re.railexpert.screen.others.OtherFeatureCard
import com.re.railexpert.screen.others.OtherFeatureIcon

@Composable
internal fun CancelledTicketCard(open: () -> Unit) {
    OtherFeatureCard("Cancelled Ticket", OtherFeatureIcon.CANCELLATIONS, open)
}
