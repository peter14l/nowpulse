package com.nowpulse.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

// Material shape slots mapped to One UI squircle radii.
val NowPulseShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

// Named geometry used directly by components.
object NpRadius {
    val inner = 16.dp
    val card = 26.dp
    val capsule = 32.dp
    val pill = 50.dp
    val field = 18.dp
    val chip = 12.dp
}