package com.kiruedit.app

import com.kiruedit.app.data.ImageMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageMathTest {

    @Test
    fun recommendedMaxDimension_respectsLowRamAndMemoryClass() {
        assertEquals(1280, ImageMath.recommendedMaxDimension(memoryClassMb = 256, isLowRamDevice = true))
        assertEquals(1280, ImageMath.recommendedMaxDimension(memoryClassMb = 128, isLowRamDevice = false))
        assertEquals(1600, ImageMath.recommendedMaxDimension(memoryClassMb = 192, isLowRamDevice = false))
        assertEquals(1600, ImageMath.recommendedMaxDimension(memoryClassMb = 256, isLowRamDevice = false))
        assertEquals(2048, ImageMath.recommendedMaxDimension(memoryClassMb = 512, isLowRamDevice = false))
    }

    @Test
    fun calculateInSampleSize_downsamplesLargePhotosSafely() {
        assertEquals(1, ImageMath.calculateInSampleSize(1080, 1920, 2048))
        assertEquals(2, ImageMath.calculateInSampleSize(4000, 3000, 1600))
        assertEquals(4, ImageMath.calculateInSampleSize(5000, 4000, 1024))
        assertEquals(8, ImageMath.calculateInSampleSize(8192, 6144, 1024))
    }

    @Test
    fun computeTargetSize_preservesAspectRatioAndDoesNotUpscale() {
        assertEquals(800 to 600, ImageMath.computeTargetSize(800, 600, 1600))
        assertEquals(1600 to 1200, ImageMath.computeTargetSize(3200, 2400, 1600))
        assertEquals(1080 to 1600, ImageMath.computeTargetSize(2160, 3200, 1600))
    }

    @Test
    fun confidenceToAlpha_clampsEdgesAndSmoothsMidtones() {
        assertEquals(0, ImageMath.confidenceToAlpha(-0.5f))
        assertEquals(0, ImageMath.confidenceToAlpha(0.05f))
        assertEquals(255, ImageMath.confidenceToAlpha(0.95f))
        assertEquals(255, ImageMath.confidenceToAlpha(1.5f))

        val mid = ImageMath.confidenceToAlpha(0.5f)
        assertTrue("Expected mid alpha around 128, got $mid", mid in 120..135)
    }

    @Test
    fun applyAlphaToPixel_preservesRgbAndScalesAlpha() {
        val opaqueRed = 0xFFFF2244.toInt()
        val transparentRed = ImageMath.applyAlphaToPixel(opaqueRed, 0)
        assertEquals(0x00FF2244, transparentRed)

        val halfOpaqueRed = 0x80FF2244.toInt()
        val quarterRed = ImageMath.applyAlphaToPixel(halfOpaqueRed, 128)
        val alpha = (quarterRed ushr 24) and 0xFF
        assertTrue("Expected combined alpha around 64, got $alpha", alpha in 63..65)
        assertEquals(0x00FF2244, quarterRed and 0x00FFFFFF)
    }
}
