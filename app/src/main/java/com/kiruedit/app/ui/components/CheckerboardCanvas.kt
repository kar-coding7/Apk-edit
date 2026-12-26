package com.kiruedit.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.ceil

/**
 * Latar kotak-kotak halus agar pengguna langsung melihat area gambar yang transparan.
 */
@Composable
fun CheckerboardBackground(
    modifier: Modifier = Modifier,
    squareSize: Dp = 12.dp,
    lightColor: Color = Color(0xFFFFFFFF),
    darkColor: Color = Color(0xFFE3EAE8)
) {
    Canvas(modifier = modifier) {
        val cellPx = squareSize.toPx()
        if (cellPx <= 0f) return@Canvas

        drawRect(color = lightColor)

        val cols = ceil(size.width / cellPx).toInt()
        val rows = ceil(size.height / cellPx).toInt()

        for (row in 0 until rows) {
            val startCol = if (row % 2 == 0) 1 else 0
            var col = startCol
            while (col < cols) {
                drawRect(
                    color = darkColor,
                    topLeft = Offset(x = col * cellPx, y = row * cellPx),
                    size = Size(width = cellPx, height = cellPx)
                )
                col += 2
            }
        }
    }
}
