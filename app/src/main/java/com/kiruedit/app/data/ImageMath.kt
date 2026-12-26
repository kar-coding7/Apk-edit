package com.kiruedit.app.data

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Fungsi matematika murni untuk menjaga ukuran gambar aman di memori
 * dan mengonversi nilai confidence mask ML Kit menjadi nilai alpha PNG.
 */
object ImageMath {

    /**
     * Tentukan batas sisi terpanjang berdasarkan RAM kelas aplikasi agar HP kelas menengah
     * tidak mengalami OutOfMemoryError.
     */
    fun recommendedMaxDimension(memoryClassMb: Int, isLowRamDevice: Boolean): Int {
        return when {
            isLowRamDevice || memoryClassMb <= 128 -> 1280
            memoryClassMb <= 256 -> 1600
            else -> 2048
        }
    }

    /**
     * Hitung faktor pengecilan kelipatan 2 untuk BitmapFactory.Options.inSampleSize.
     */
    fun calculateInSampleSize(
        width: Int,
        height: Int,
        maxDimension: Int
    ): Int {
        if (width <= 0 || height <= 0 || maxDimension <= 0) return 1
        var sampleSize = 1
        val longest = max(width, height)
        // Jaga agar hasil sampleSize tidak terlalu kecil di bawah maxDimension
        while (longest / (sampleSize * 2) >= maxDimension) {
            sampleSize *= 2
        }
        return sampleSize
    }

    /**
     * Hitung ukuran target dengan mempertahankan rasio asli.
     * Gambar kecil tidak diperbesar agar tidak memboroskan memori.
     */
    fun computeTargetSize(
        width: Int,
        height: Int,
        maxDimension: Int
    ): Pair<Int, Int> {
        if (width <= 0 || height <= 0 || maxDimension <= 0) return Pair(width, height)
        val longest = max(width, height)
        if (longest <= maxDimension) return Pair(width, height)

        val scale = maxDimension.toFloat() / longest.toFloat()
        val targetW = max(1, (width * scale).roundToInt())
        val targetH = max(1, (height * scale).roundToInt())
        return Pair(targetW, targetH)
    }

    /**
     * Konversi nilai confidence ML Kit (0.0 .. 1.0) menjadi alpha 0..255.
     * Area sangat rendah (< 0.08) dibuat transparan penuh supaya sisa noise hilang,
     * sedangkan area sangat tinggi (> 0.92) dibuat solid penuh.
     */
    fun confidenceToAlpha(confidence: Float): Int {
        val clamped = min(1f, max(0f, confidence))
        val normalized = when {
            clamped <= 0.08f -> 0f
            clamped >= 0.92f -> 1f
            else -> (clamped - 0.08f) / (0.92f - 0.08f)
        }
        // Smoothstep ringan untuk tepi potongan yang halus
        val smooth = normalized * normalized * (3f - 2f * normalized)
        return (smooth * 255f).roundToInt().coerceIn(0, 255)
    }

    /**
     * Gabungkan alpha hasil segmentasi ke piksel ARGB sambil mengalikan alpha asli.
     */
    fun applyAlphaToPixel(argb: Int, maskAlpha: Int): Int {
        val originalAlpha = (argb ushr 24) and 0xFF
        val combinedAlpha = ((originalAlpha * maskAlpha) + 127) / 255
        return (combinedAlpha shl 24) or (argb and 0x00FFFFFF)
    }
}
