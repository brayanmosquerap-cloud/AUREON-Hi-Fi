package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Custom vector-drawn AUREON Hi-Fi 5-bar audiophile soundwave emblem.
 */
@Composable
fun AureonLogo(
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    color: Color = Color(0xFFF5F5F5),
    contentDesc: String? = "Logotipo de AUREON Hi-Fi",
) {
    Canvas(
        modifier = modifier
            .size(size)
            .then(
                if (contentDesc != null) {
                    Modifier.semantics { contentDescription = contentDesc }
                } else Modifier
            )
    ) {
        val barHeights = floatArrayOf(0.36f, 0.66f, 1.0f, 0.66f, 0.36f)
        val count = barHeights.size
        val barWidth = this.size.width / (count * 2f - 0.5f)
        val gap = barWidth * 0.85f
        val totalWidth = count * barWidth + (count - 1) * gap
        val startX = (this.size.width - totalWidth) / 2f
        val radius = CornerRadius(barWidth / 2f, barWidth / 2f)

        barHeights.forEachIndexed { index, ratio ->
            val h = this.size.height * ratio
            val x = startX + index * (barWidth + gap)
            val y = (this.size.height - h) / 2f
            drawRoundRect(
                color = color,
                topLeft = Offset(x, y),
                size = Size(barWidth, h),
                cornerRadius = radius,
            )
        }
    }
}
