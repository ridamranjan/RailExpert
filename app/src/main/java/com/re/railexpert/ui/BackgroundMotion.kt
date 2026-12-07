package com.re.railexpert.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import kotlin.random.Random

internal val LocalBackgroundDrift = staticCompositionLocalOf<(() -> Offset)?> { null }

@Composable
internal fun rememberBackgroundDrift(): () -> Offset {
    val waypoints = remember {
        List(24) {
            Offset(Random.nextFloat() * .16f - .08f, Random.nextFloat() * .12f - .06f)
        }.let { it + it.first() }
    }
    val transition = rememberInfiniteTransition(label = "Background motion")
    val phase = transition.animateFloat(
        initialValue = 0f,
        targetValue = (waypoints.size - 1).toFloat(),
        animationSpec = infiniteRepeatable(tween(100_000, easing = LinearEasing)),
        label = "Background drift"
    )
    return remember(phase, waypoints) {
        {
            val position = phase.value
            val segment = position.toInt().coerceAtMost(waypoints.lastIndex - 1)
            val fraction = position - segment
            val eased = fraction * fraction * (3f - 2f * fraction)
            waypoints[segment] + (waypoints[segment + 1] - waypoints[segment]) * eased
        }
    }
}
