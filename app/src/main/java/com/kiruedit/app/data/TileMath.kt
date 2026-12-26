package com.kiruedit.app.data

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Perhitungan murni untuk pemrosesan per potongan (tiling) model
 * Real-ESRGAN compact (input 128x128 NHWC -> output 512x512 NCHW -> hasil 2x 256x256).
 */
object TileMath {

    const val MODEL_INPUT_SIZE = 128
    const val MODEL_OUTPUT_SIZE = 512
    const val MODEL_SCALE = 4
    const val TARGET_SCALE = 2
    const val DEFAULT_PAD = 8

    /**
     * Definisi satu potongan (tile) dengan padding konteks agar sambungan antar tile mulus.
     */
    data class TileSpec(
        val index: Int,
        val innerX: Int,
        val innerY: Int,
        val innerWidth: Int,
        val innerHeight: Int,
        val pad: Int
    ) {
        /** Titik asal baca pada gambar sumber (bisa negatif di tepi, lalu di-clamp). */
        val srcOriginX: Int get() = innerX - pad
        val srcOriginY: Int get() = innerY - pad

        /** Posisi tujuan pada gambar output 2x. */
        val dstX: Int get() = innerX * TARGET_SCALE
        val dstY: Int get() = innerY * TARGET_SCALE
        val dstWidth: Int get() = innerWidth * TARGET_SCALE
        val dstHeight: Int get() = innerHeight * TARGET_SCALE
    }

    /**
     * Batas sisi terpanjang INPUT sebelum di-upscale 2x agar hasil tidak melebihi RAM aman.
     * Contoh: input 800x1000 -> output 1600x2000 (~12,8 MB ARGB_8888).
     */
    fun recommendedUpscaleMaxInput(memoryClassMb: Int, isLowRamDevice: Boolean): Int {
        return when {
            isLowRamDevice || memoryClassMb <= 128 -> 640
            memoryClassMb <= 256 -> 800
            else -> 1024
        }
    }

    /**
     * Susun daftar potongan (tile) yang menutupi seluruh gambar tanpa celah maupun tumpang tindih
     * pada area hasil akhir.
     */
    fun buildTiles(
        imageWidth: Int,
        imageHeight: Int,
        tileSize: Int = MODEL_INPUT_SIZE,
        pad: Int = DEFAULT_PAD
    ): List<TileSpec> {
        require(imageWidth > 0 && imageHeight > 0) { "Ukuran gambar harus lebih dari 0." }
        val stride = tileSize - 2 * pad
        require(stride > 0) { "Padding terlalu besar untuk ukuran tile." }

        val cols = ceil(imageWidth.toDouble() / stride.toDouble()).toInt().coerceAtLeast(1)
        val rows = ceil(imageHeight.toDouble() / stride.toDouble()).toInt().coerceAtLeast(1)
        val tiles = ArrayList<TileSpec>(cols * rows)

        var index = 0
        for (row in 0 until rows) {
            val innerY = row * stride
            val innerH = min(stride, imageHeight - innerY)
            for (col in 0 until cols) {
                val innerX = col * stride
                val innerW = min(stride, imageWidth - innerX)
                tiles.add(
                    TileSpec(
                        index = index++,
                        innerX = innerX,
                        innerY = innerY,
                        innerWidth = innerW,
                        innerHeight = innerH,
                        pad = pad
                    )
                )
            }
        }
        return tiles
    }

    /**
     * Jaga koordinat tetap di dalam rentang [0, size - 1] (edge replication).
     */
    fun clampCoord(value: Int, size: Int): Int {
        if (size <= 1) return 0
        return value.coerceIn(0, size - 1)
    }

    /**
     * Rata-rata blok 2x2 pada plane float NCHW (mengubah output 4x menjadi 2x yang halus).
     */
    fun sample2x2Average(
        plane: FloatArray,
        planeOffset: Int,
        planeWidth: Int,
        outX: Int,
        outY: Int
    ): Float {
        val x0 = outX * 2
        val y0 = outY * 2
        val row0 = planeOffset + y0 * planeWidth
        val row1 = row0 + planeWidth
        return (plane[row0 + x0] + plane[row0 + x0 + 1] + plane[row1 + x0] + plane[row1 + x0 + 1]) * 0.25f
    }

    /**
     * Konversi nilai RGB float [0..1] (tahan NaN/Inf/out-of-range) ke piksel ARGB.
     */
    fun rgbFloatToArgb(r: Float, g: Float, b: Float, alpha: Int = 255): Int {
        val ri = floatChannelToByte(r)
        val gi = floatChannelToByte(g)
        val bi = floatChannelToByte(b)
        val ai = alpha.coerceIn(0, 255)
        return (ai shl 24) or (ri shl 16) or (gi shl 8) or bi
    }

    fun floatChannelToByte(value: Float): Int {
        if (!value.isFinite()) return 0
        return (min(1f, max(0f, value)) * 255f).roundToInt().coerceIn(0, 255)
    }
}
