package com.kiruedit.app.data

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.IOException
import java.io.InputStream

/**
 * Memuat foto dari galeri dengan aman agar tidak menyebabkan kehabisan memori (OOM)
 * dan tetap menjaga orientasi foto kamera (EXIF).
 */
object ImageLoader {

    data class LoadedPhoto(
        val bitmap: Bitmap,
        val originalWidth: Int,
        val originalHeight: Int,
        val wasResized: Boolean
    )

    internal fun decodeImageBounds(
        openStream: () -> InputStream?,
        decodeBounds: (InputStream) -> Pair<Int, Int>
    ): Pair<Int, Int> {
        // Lempar error hanya jika InputStream tidak bisa dibuka (null), bukan dari hasil decodeStream.
        val input = openStream()
            ?: throw IOException("Tidak bisa membuka foto dari galeri.")
        val (rawWidth, rawHeight) = input.use { stream ->
            decodeBounds(stream)
        }
        if (rawWidth <= 0 || rawHeight <= 0) {
            throw IOException("Format gambar tidak didukung atau file rusak.")
        }
        return rawWidth to rawHeight
    }

    fun loadSafely(context: Context, uri: Uri): LoadedPhoto {
        val resolver = context.contentResolver
        val maxDim = getMaxDimensionForDevice(context)

        // Langkah 1: baca ukuran asli tanpa memuat piksel ke RAM.
        // Catatan: saat inJustDecodeBounds = true, decodeStream selalu mengembalikan null.
        val (rawWidth, rawHeight) = decodeImageBounds(
            openStream = { resolver.openInputStream(uri) },
            decodeBounds = { stream ->
                val boundsOptions = BitmapFactory.Options().apply {
                    inJustDecodeBounds = true
                }
                BitmapFactory.decodeStream(stream, null, boundsOptions)
                boundsOptions.outWidth to boundsOptions.outHeight
            }
        )

        // Langkah 2: decode dengan inSampleSize dan format ARGB_8888 (dibutuhkan ML Kit & alpha PNG).
        val sampleSize = ImageMath.calculateInSampleSize(rawWidth, rawHeight, maxDim)
        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }

        val decodeInput = resolver.openInputStream(uri)
            ?: throw IOException("Tidak bisa membuka foto dari galeri.")
        val sampledBitmap = decodeInput.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: throw IOException("Gagal membaca data foto.")

        // Langkah 3: koreksi rotasi EXIF (supaya foto potret tidak miring).
        val orientation = readExifOrientation(context, uri)
        val orientedBitmap = applyExifOrientation(sampledBitmap, orientation)
        if (orientedBitmap !== sampledBitmap) {
            sampledBitmap.recycle()
        }

        // Langkah 4: perkecil lagi jika sisi terpanjang masih di atas batas aman.
        val (targetW, targetH) = ImageMath.computeTargetSize(
            orientedBitmap.width,
            orientedBitmap.height,
            maxDim
        )
        val finalBitmap = if (targetW != orientedBitmap.width || targetH != orientedBitmap.height) {
            val scaled = Bitmap.createScaledBitmap(orientedBitmap, targetW, targetH, true)
            if (scaled !== orientedBitmap) {
                orientedBitmap.recycle()
            }
            scaled
        } else {
            orientedBitmap
        }

        val (origDisplayW, origDisplayH) = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90,
            ExifInterface.ORIENTATION_ROTATE_270,
            ExifInterface.ORIENTATION_TRANSPOSE,
            ExifInterface.ORIENTATION_TRANSVERSE -> rawHeight to rawWidth
            else -> rawWidth to rawHeight
        }

        val wasResized = finalBitmap.width < origDisplayW || finalBitmap.height < origDisplayH

        return LoadedPhoto(
            bitmap = finalBitmap,
            originalWidth = origDisplayW,
            originalHeight = origDisplayH,
            wasResized = wasResized
        )
    }

    private fun getMaxDimensionForDevice(context: Context): Int {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memoryClass = am?.memoryClass ?: 192
        val isLowRam = am?.isLowRamDevice ?: false
        return ImageMath.recommendedMaxDimension(memoryClass, isLowRam)
    }

    private fun readExifOrientation(context: Context, uri: Uri): Int {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }

        return Bitmap.createBitmap(
            bitmap,
            0,
            0,
            bitmap.width,
            bitmap.height,
            matrix,
            true
        )
    }
}
