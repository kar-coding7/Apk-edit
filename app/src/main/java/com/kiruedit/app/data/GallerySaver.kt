package com.kiruedit.app.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Menyimpan hasil gambar sebagai PNG transparan ke folder Pictures/KiruEdit.
 * - Android 10+ (API 29+): memakai MediaStore scoped storage (tanpa izin penyimpanan).
 * - Android 7-9 (API 24-28): menyimpan ke folder Pictures publik + scan galeri.
 */
object GallerySaver {

    data class SavedImageResult(
        val fileName: String,
        val displayLocation: String,
        val uri: Uri?
    )

    fun saveTransparentPng(context: Context, bitmap: Bitmap): SavedImageResult {
        val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "KiruEdit_$timeStamp.png"
        val relativeFolder = "${Environment.DIRECTORY_PICTURES}/KiruEdit"

        // Pastikan metadata alpha aktif sebelum disimpan sebagai PNG.
        bitmap.setHasAlpha(true)

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveWithMediaStore(context, bitmap, fileName, relativeFolder)
        } else {
            saveLegacy(context, bitmap, fileName, relativeFolder)
        }
    }

    private fun saveWithMediaStore(
        context: Context,
        bitmap: Bitmap,
        fileName: String,
        relativeFolder: String
    ): SavedImageResult {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, relativeFolder)
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }

        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("Gagal membuat file di galeri.")

        try {
            val stream = resolver.openOutputStream(uri)
                ?: throw IOException("Tidak bisa menulis file PNG ke galeri.")
            stream.use { out ->
                val ok = bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                if (!ok) {
                    throw IOException("Gagal mengompres gambar menjadi PNG.")
                }
                out.flush()
            }

            val completeValues = ContentValues().apply {
                put(MediaStore.Images.Media.IS_PENDING, 0)
            }
            resolver.update(uri, completeValues, null, null)

            return SavedImageResult(
                fileName = fileName,
                displayLocation = "$relativeFolder/$fileName",
                uri = uri
            )
        } catch (e: Exception) {
            // Hapus file sementara yang rusak agar tidak muncul file kosong di galeri.
            resolver.delete(uri, null, null)
            throw e
        }
    }

    @Suppress("DEPRECATION")
    private fun saveLegacy(
        context: Context,
        bitmap: Bitmap,
        fileName: String,
        relativeFolder: String
    ): SavedImageResult {
        val picturesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
        val kiruDir = File(picturesDir, "KiruEdit")
        if (!kiruDir.exists() && !kiruDir.mkdirs()) {
            throw IOException("Gagal membuat folder Pictures/KiruEdit.")
        }

        val outputFile = File(kiruDir, fileName)
        try {
            FileOutputStream(outputFile).use { out ->
                val ok = bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                if (!ok) {
                    throw IOException("Gagal menyimpan gambar PNG.")
                }
                out.flush()
            }
        } catch (e: Exception) {
            if (outputFile.exists()) {
                outputFile.delete()
            }
            throw e
        }

        MediaScannerConnection.scanFile(
            context,
            arrayOf(outputFile.absolutePath),
            arrayOf("image/png"),
            null
        )

        return SavedImageResult(
            fileName = fileName,
            displayLocation = "$relativeFolder/$fileName",
            uri = Uri.fromFile(outputFile)
        )
    }
}
