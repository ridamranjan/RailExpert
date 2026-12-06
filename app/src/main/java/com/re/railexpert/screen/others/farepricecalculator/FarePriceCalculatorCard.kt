package com.re.railexpert.screen.others.farepricecalculator

import androidx.compose.runtime.Composable
import com.re.railexpert.screen.others.OtherFeatureCard
import com.re.railexpert.screen.others.OtherFeatureIcon

@Composable
internal fun FarePriceCalculatorCard(open: () -> Unit) {
    OtherFeatureCard("Fare Price Calculator", OtherFeatureIcon.FARE, open)
}
