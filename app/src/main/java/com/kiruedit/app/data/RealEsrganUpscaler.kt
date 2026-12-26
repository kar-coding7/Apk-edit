package com.kiruedit.app.data

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.tensorflow.lite.Interpreter
import org.tensorflow.lite.gpu.GpuDelegate
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import java.util.concurrent.Executors
import kotlin.coroutines.coroutineContext
import kotlin.math.min

/**
 * Mesin upscale 2x offline berbasis LiteRT + model ringan Real-ESRGAN (realesr-general-x4v3,
 * lisensi BSD-3-Clause). Memproses gambar per potongan (tile 128x128 dengan padding 8 px)
 * dan mendukung pembatalan di antara setiap potongan.
 */
class RealEsrganUpscaler(private val context: Context) {

    data class UpscaleProgress(
        val completedTiles: Int,
        val totalTiles: Int,
        val backend: String
    )

    data class UpscaleResult(
        val beforeBitmap: Bitmap,
        val afterBitmap: Bitmap,
        val backend: String,
        val inputWasResized: Boolean,
        val totalTiles: Int
    )

    companion object {
        private const val MODEL_ASSET_NAME = "realesr_general_x4v3.tflite"
        private const val TILE_SIZE = TileMath.MODEL_INPUT_SIZE
        private const val OUT_TILE_SIZE_4X = TileMath.MODEL_OUTPUT_SIZE
        private const val OUT_PLANE_SIZE = OUT_TILE_SIZE_4X * OUT_TILE_SIZE_4X
        private const val FLOAT_BYTES = 4
    }

    /**
     * Menaikkan resolusi foto 2x menggunakan satu thread OS khusus supaya GPU delegate
     * selalu dijalankan pada thread yang sama saat dibuat dan ditutup.
     */
    suspend fun upscale2x(
        source: Bitmap,
        onProgress: (UpscaleProgress) -> Unit
    ): UpscaleResult {
        val executor = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "kiru-esrgan-worker").apply { isDaemon = true }
        }
        val dispatcher = executor.asCoroutineDispatcher()

        return try {
            withContext(dispatcher) {
                runOnSingleThread(source, onProgress)
            }
        } finally {
            dispatcher.close()
            executor.shutdownNow()
        }
    }

    private suspend fun runOnSingleThread(
        source: Bitmap,
        onProgress: (UpscaleProgress) -> Unit
    ): UpscaleResult {
        val maxInputDim = getMaxInputDimension()
        val (targetInW, targetInH) = ImageMath.computeTargetSize(
            source.width,
            source.height,
            maxInputDim
        )
        val inputWasResized = targetInW != source.width || targetInH != source.height

        // Pastikan input selalu berbentuk salinan ARGB_8888 aman yang ukurannya dibatasi RAM.
        val preparedInput = if (inputWasResized) {
            Bitmap.createScaledBitmap(source, targetInW, targetInH, true)
        } else if (source.config != Bitmap.Config.ARGB_8888) {
            source.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            source
        }

        val srcW = preparedInput.width
        val srcH = preparedInput.height
        val dstW = srcW * TileMath.TARGET_SCALE
        val dstH = srcH * TileMath.TARGET_SCALE
        val tiles = TileMath.buildTiles(srcW, srcH, TILE_SIZE, TileMath.DEFAULT_PAD)

        val modelBuffer = loadModelFromAssets()
        val inputBuffer = ByteBuffer
            .allocateDirect(TILE_SIZE * TILE_SIZE * 3 * FLOAT_BYTES)
            .order(ByteOrder.nativeOrder())
        val outputBuffer = ByteBuffer
            .allocateDirect(3 * OUT_PLANE_SIZE * FLOAT_BYTES)
            .order(ByteOrder.nativeOrder())
        val outputFloats = FloatArray(3 * OUT_PLANE_SIZE)

        val inputPixels = IntArray(srcW * srcH)
        preparedInput.getPixels(inputPixels, 0, srcW, 0, 0, srcW, srcH)

        // Cek apakah gambar sumber punya transparansi (mis. hasil dari Tahap 1).
        var hasTransparency = false
        for (px in inputPixels) {
            if ((px ushr 24) and 0xFF < 255) {
                hasTransparency = true
                break
            }
        }

        val alphaScaledBytes = if (hasTransparency) {
            val srcAlpha = Bitmap.createBitmap(srcW, srcH, Bitmap.Config.ALPHA_8)
            val alphaBytes = ByteArray(srcW * srcH)
            for (i in inputPixels.indices) {
                alphaBytes[i] = ((inputPixels[i] ushr 24) and 0xFF).toByte()
            }
            srcAlpha.copyPixelsFromBuffer(ByteBuffer.wrap(alphaBytes))
            val scaledAlphaBmp = Bitmap.createScaledBitmap(srcAlpha, dstW, dstH, true)
            if (scaledAlphaBmp !== srcAlpha) {
                srcAlpha.recycle()
            }
            val rowStride = scaledAlphaBmp.rowBytes
            val rawOut = ByteArray(rowStride * dstH)
            scaledAlphaBmp.copyPixelsToBuffer(ByteBuffer.wrap(rawOut))
            scaledAlphaBmp.recycle()
            if (rowStride == dstW) {
                rawOut
            } else {
                val packed = ByteArray(dstW * dstH)
                for (y in 0 until dstH) {
                    System.arraycopy(rawOut, y * rowStride, packed, y * dstW, dstW)
                }
                packed
            }
        } else {
            null
        }

        val outBitmap = Bitmap.createBitmap(dstW, dstH, Bitmap.Config.ARGB_8888)
        outBitmap.setHasAlpha(hasTransparency)

        var session = createSession(modelBuffer, preferGpu = true)
        var completed = false

        try {
            onProgress(UpscaleProgress(0, tiles.size, session.backend))
            val maxRowBuffer = IntArray(TileMath.MODEL_INPUT_SIZE * TileMath.TARGET_SCALE)

            var i = 0
            while (i < tiles.size) {
                coroutineContext.ensureActive()
                val tile = tiles[i]

                fillInputBuffer(inputBuffer, inputPixels, srcW, srcH, tile)
                outputBuffer.rewind()

                val ranFine = try {
                    session.interpreter.run(inputBuffer, outputBuffer)
                    outputBuffer.rewind()
                    outputBuffer.asFloatBuffer().get(outputFloats)
                    !hasInvalidFloatsSample(outputFloats)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    false
                }

                if (!ranFine) {
                    if (session.backend == "GPU") {
                        // Driver GPU bermasalah di HP tertentu: otomatis beralih ke CPU dan ulangi tile ini.
                        session.close()
                        session = createSession(modelBuffer, preferGpu = false)
                        onProgress(UpscaleProgress(i, tiles.size, session.backend))
                        continue
                    } else {
                        throw IllegalStateException("Gagal menjalankan model AI pada potongan gambar.")
                    }
                }

                writeTileToOutput(
                    outBitmap = outBitmap,
                    outputFloats = outputFloats,
                    tile = tile,
                    rowBuffer = maxRowBuffer,
                    alphaScaledBytes = alphaScaledBytes,
                    fullDstWidth = dstW
                )

                i++
                onProgress(UpscaleProgress(i, tiles.size, session.backend))
            }

            completed = true
            return UpscaleResult(
                beforeBitmap = preparedInput,
                afterBitmap = outBitmap,
                backend = session.backend,
                inputWasResized = inputWasResized,
                totalTiles = tiles.size
            )
        } finally {
            session.close()
            if (!completed) {
                outBitmap.recycle()
                if (preparedInput !== source) {
                    preparedInput.recycle()
                }
            }
        }
    }

    private class InferenceSession(
        val interpreter: Interpreter,
        private val gpuDelegate: GpuDelegate?,
        val backend: String
    ) {
        fun close() {
            try {
                interpreter.close()
            } catch (_: Exception) {
                // Abaikan error penutupan
            }
            try {
                gpuDelegate?.close()
            } catch (_: Exception) {
                // Abaikan error penutupan
            }
        }
    }

    private fun createSession(modelBuffer: MappedByteBuffer, preferGpu: Boolean): InferenceSession {
        if (preferGpu) {
            var delegate: GpuDelegate? = null
            try {
                val delegateOptions = GpuDelegate.Options().apply {
                    setPrecisionLossAllowed(false)
                }
                delegate = GpuDelegate(delegateOptions)
                val options = Interpreter.Options().apply {
                    addDelegate(delegate)
                }
                val interpreter = Interpreter(modelBuffer, options)
                return InferenceSession(interpreter, delegate, "GPU")
            } catch (_: Throwable) {
                try {
                    delegate?.close()
                } catch (_: Exception) {
                    // Abaikan
                }
            }
        }

        val cpuThreads = min(4, Runtime.getRuntime().availableProcessors().coerceAtLeast(1))
        val cpuOptions = Interpreter.Options().apply {
            setNumThreads(cpuThreads)
            setUseXNNPACK(true)
        }
        val interpreter = Interpreter(modelBuffer, cpuOptions)
        return InferenceSession(interpreter, null, "CPU")
    }

    private fun fillInputBuffer(
        inputBuffer: ByteBuffer,
        srcPixels: IntArray,
        srcW: Int,
        srcH: Int,
        tile: TileMath.TileSpec
    ) {
        inputBuffer.rewind()
        val floatView = inputBuffer.asFloatBuffer()
        val inv255 = 1f / 255f
        val originX = tile.srcOriginX
        val originY = tile.srcOriginY

        // Model menerima [1, 128, 128, 3] NHWC RGB [0..1]
        for (iy in 0 until TILE_SIZE) {
            val sy = TileMath.clampCoord(originY + iy, srcH)
            val rowOffset = sy * srcW
            for (ix in 0 until TILE_SIZE) {
                val sx = TileMath.clampCoord(originX + ix, srcW)
                val argb = srcPixels[rowOffset + sx]
                floatView.put(((argb ushr 16) and 0xFF) * inv255)
                floatView.put(((argb ushr 8) and 0xFF) * inv255)
                floatView.put((argb and 0xFF) * inv255)
            }
        }
    }

    private fun writeTileToOutput(
        outBitmap: Bitmap,
        outputFloats: FloatArray,
        tile: TileMath.TileSpec,
        rowBuffer: IntArray,
        alphaScaledBytes: ByteArray?,
        fullDstWidth: Int
    ) {
        val padOut2x = tile.pad * TileMath.TARGET_SCALE
        val dstW = tile.dstWidth
        val dstH = tile.dstHeight
        val outTileWidth2x = TILE_SIZE * TileMath.TARGET_SCALE // 256
        val redOffset = 0
        val greenOffset = OUT_PLANE_SIZE
        val blueOffset = OUT_PLANE_SIZE * 2

        // Model menghasilkan [1, 3, 512, 512] NCHW; kita rata-rata 2x2 agar menjadi hasil 2x yang halus.
        for (dy in 0 until dstH) {
            val ty = padOut2x + dy
            val fullY = tile.dstY + dy
            val alphaRowOffset = fullY * fullDstWidth + tile.dstX
            for (dx in 0 until dstW) {
                val tx = padOut2x + dx
                val r = TileMath.sample2x2Average(outputFloats, redOffset, OUT_TILE_SIZE_4X, tx, ty)
                val g = TileMath.sample2x2Average(outputFloats, greenOffset, OUT_TILE_SIZE_4X, tx, ty)
                val b = TileMath.sample2x2Average(outputFloats, blueOffset, OUT_TILE_SIZE_4X, tx, ty)
                val alpha = if (alphaScaledBytes != null) {
                    alphaScaledBytes[alphaRowOffset + dx].toInt() and 0xFF
                } else {
                    255
                }
                rowBuffer[dx] = TileMath.rgbFloatToArgb(r, g, b, alpha)
            }
            if (dstW <= outTileWidth2x) {
                outBitmap.setPixels(rowBuffer, 0, dstW, tile.dstX, fullY, dstW, 1)
            }
        }
    }

    private fun hasInvalidFloatsSample(values: FloatArray): Boolean {
        val step = (values.size / 64).coerceAtLeast(1)
        var i = 0
        while (i < values.size) {
            if (!values[i].isFinite()) return true
            i += step
        }
        return false
    }

    private fun loadModelFromAssets(): MappedByteBuffer {
        context.assets.openFd(MODEL_ASSET_NAME).use { afd ->
            FileInputStream(afd.fileDescriptor).use { fis ->
                return fis.channel.map(
                    FileChannel.MapMode.READ_ONLY,
                    afd.startOffset,
                    afd.declaredLength
                )
            }
        }
    }

    private fun getMaxInputDimension(): Int {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memoryClass = am?.memoryClass ?: 192
        val isLowRam = am?.isLowRamDevice ?: false
        return TileMath.recommendedUpscaleMaxInput(memoryClass, isLowRam)
    }
}
