package com.kiruedit.app.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kiruedit.app.ui.theme.KiruTeal
import kotlin.math.roundToInt

/**
 * Tampilan perbandingan sebelum/sesudah yang bisa digeser ke kiri atau kanan.
 */
@Composable
fun BeforeAfterSlider(
    beforeBitmap: Bitmap,
    afterBitmap: Bitmap,
    modifier: Modifier = Modifier
) {
    val beforeImage = remember(beforeBitmap) { beforeBitmap.asImageBitmap() }
    val afterImage = remember(afterBitmap) { afterBitmap.asImageBitmap() }
    var splitFraction by remember(beforeBitmap, afterBitmap) { mutableFloatStateOf(0.5f) }
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    if (size.width > 0) {
                        splitFraction = (offset.x / size.width.toFloat()).coerceIn(0.05f, 0.95f)
                    }
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    if (size.width > 0) {
                        splitFraction = (change.position.x / size.width.toFloat()).coerceIn(0.05f, 0.95f)
                    }
                }
            }
    ) {
        val widthPx = with(density) { maxWidth.toPx() }
        val handleXPx = (widthPx * splitFraction).roundToInt()

        if (afterBitmap.hasAlpha()) {
            CheckerboardBackground(
                modifier = Modifier.fillMaxSize(),
                squareSize = 12.dp
            )
        }

        // Lapisan bawah: hasil sesudah 2x
        Image(
            bitmap = afterImage,
            contentDescription = "Sesudah 2x",
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            contentScale = ContentScale.Fit
        )

        // Lapisan atas: gambar sebelum (dipotong sesuai posisi garis geser)
        Image(
            bitmap = beforeImage,
            contentDescription = "Sebelum",
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    clipRect(right = size.width * splitFraction) {
                        this@drawWithContent.drawContent()
                    }
                }
                .padding(8.dp),
            contentScale = ContentScale.Fit
        )

        // Garis pemisah vertikal
        Box(
            modifier = Modifier
                .offset { IntOffset(x = handleXPx - 1, y = 0) }
                .width(2.dp)
                .fillMaxHeight()
                .background(Color.White)
        )

        // Tombol pegangan tengah
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset { IntOffset(x = handleXPx - with(density) { 18.dp.roundToPx() }, y = 0) }
                .size(36.dp)
                .clip(CircleShape)
                .background(Color.White)
                .border(2.dp, KiruTeal, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "↔",
                color = KiruTeal,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // Label sudut
        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp),
            shape = RoundedCornerShape(999.dp),
            color = Color(0xBB14211F)
        ) {
            Text(
                text = "Sebelum",
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Surface(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp),
            shape = RoundedCornerShape(999.dp),
            color = Color(0xD90D5C56)
        ) {
            Text(
                text = "Sesudah 2x",
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
