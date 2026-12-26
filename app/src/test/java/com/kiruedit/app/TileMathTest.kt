package com.kiruedit.app

import com.kiruedit.app.data.TileMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TileMathTest {

    @Test
    fun recommendedUpscaleMaxInput_scalesWithDeviceMemory() {
        assertEquals(640, TileMath.recommendedUpscaleMaxInput(memoryClassMb = 256, isLowRamDevice = true))
        assertEquals(640, TileMath.recommendedUpscaleMaxInput(memoryClassMb = 128, isLowRamDevice = false))
        assertEquals(800, TileMath.recommendedUpscaleMaxInput(memoryClassMb = 192, isLowRamDevice = false))
        assertEquals(800, TileMath.recommendedUpscaleMaxInput(memoryClassMb = 256, isLowRamDevice = false))
        assertEquals(1024, TileMath.recommendedUpscaleMaxInput(memoryClassMb = 512, isLowRamDevice = false))
    }

    @Test
    fun buildTiles_coversEntireImageWithoutGapsOrOverlaps() {
        val w = 300
        val h = 250
        val tiles = TileMath.buildTiles(imageWidth = w, imageHeight = h, tileSize = 128, pad = 8)

        // stride = 112 -> cols = ceil(300/112) = 3, rows = ceil(250/112) = 3 -> 9 tiles
        assertEquals(9, tiles.size)

        val coverage = Array(h * 2) { IntArray(w * 2) }
        for (tile in tiles) {
            assertEquals(-8, tiles.first().srcOriginX)
            for (y in tile.dstY until tile.dstY + tile.dstHeight) {
                for (x in tile.dstX until tile.dstX + tile.dstWidth) {
                    coverage[y][x]++
                }
            }
        }

        for (y in 0 until h * 2) {
            for (x in 0 until w * 2) {
                assertEquals("Pixel ($x, $y) harus ditulis tepat 1 kali", 1, coverage[y][x])
            }
        }
    }

    @Test
    fun buildTiles_handlesSmallImagesAndExactStride() {
        val small = TileMath.buildTiles(imageWidth = 50, imageHeight = 40)
        assertEquals(1, small.size)
        assertEquals(100, small[0].dstWidth)
        assertEquals(80, small[0].dstHeight)

        val exact = TileMath.buildTiles(imageWidth = 112, imageHeight = 112)
        assertEquals(1, exact.size)
        assertEquals(224, exact[0].dstWidth)
        assertEquals(224, exact[0].dstHeight)
    }

    @Test
    fun clampCoord_replicatesEdgesSafely() {
        assertEquals(0, TileMath.clampCoord(-5, 100))
        assertEquals(42, TileMath.clampCoord(42, 100))
        assertEquals(99, TileMath.clampCoord(120, 100))
        assertEquals(0, TileMath.clampCoord(3, 1))
    }

    @Test
    fun sample2x2Average_computesExactMean() {
        // 4x4 plane -> 2x2 downscaled
        val plane = floatArrayOf(
            0.0f, 0.2f, 1.0f, 1.0f,
            0.4f, 0.6f, 0.5f, 0.5f,
            0.0f, 0.0f, 0.2f, 0.4f,
            0.0f, 0.0f, 0.6f, 0.8f
        )
        assertEquals(0.3f, TileMath.sample2x2Average(plane, 0, 4, 0, 0), 1e-5f)
        assertEquals(0.75f, TileMath.sample2x2Average(plane, 0, 4, 1, 0), 1e-5f)
        assertEquals(0.5f, TileMath.sample2x2Average(plane, 0, 4, 1, 1), 1e-5f)
    }

    @Test
    fun rgbFloatToArgb_clampsOutOfRangeAndNaN() {
        val argb = TileMath.rgbFloatToArgb(r = -0.2f, g = 0.5f, b = 1.8f, alpha = 200)
        assertEquals(200, (argb ushr 24) and 0xFF)
        assertEquals(0, (argb ushr 16) and 0xFF)
        assertTrue(((argb ushr 8) and 0xFF) in 127..128)
        assertEquals(255, argb and 0xFF)

        val safeNan = TileMath.rgbFloatToArgb(Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY)
        assertEquals(0xFF000000.toInt(), safeNan)
    }
}
