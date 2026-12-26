package com.kiruedit.app.data

import android.content.Context
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.google.android.gms.common.moduleinstall.InstallStatusListener
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.android.gms.common.moduleinstall.ModuleInstallStatusUpdate
import com.google.android.gms.common.moduleinstall.ModuleInstallStatusUpdate.InstallState
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenter
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.Closeable
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Pembungkus ML Kit Subject Segmentation dengan pengelolaan modul otomatis
 * dan pemrosesan mask baris-per-baris agar hemat RAM.
 */
class SubjectRemover(private val context: Context) : Closeable {

    data class RemovalOutput(
        val bitmap: Bitmap,
        val subjectDetected: Boolean
    )

    private val segmenter: SubjectSegmenter by lazy {
        val options = SubjectSegmenterOptions.Builder()
            .enableForegroundConfidenceMask()
            .build()
        SubjectSegmentation.getClient(options)
    }

    /**
     * Cek apakah model ML Kit sudah ada di HP, atau null jika perlu diunduh dulu.
     */
    suspend fun isModelAvailable(): Boolean {
        return try {
            val client = ModuleInstall.getClient(context)
            client.areModulesAvailable(segmenter).await().areModulesAvailable()
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Pastikan model AI sudah terpasang di HP lewat Google Play Services.
     * Jika sudah tersedia, proses berjalan 100% offline.
     */
    suspend fun ensureModelReady(onStatus: (String) -> Unit) {
        val client = ModuleInstall.getClient(context)

        val alreadyAvailable = try {
            client.areModulesAvailable(segmenter).await().areModulesAvailable()
        } catch (e: Exception) {
            // Biarkan lanjut mencoba inference langsung jika API pengecekan bermasalah
            // pada sebagian versi Play Services.
            return
        }

        if (alreadyAvailable) return

        if (!isNetworkConnected(context)) {
            throw IllegalStateException(
                "Model AI belum terunduh. Hubungkan internet sekali saja untuk menyiapkan model, setelah itu bisa dipakai offline."
            )
        }

        onStatus("Menyiapkan model AI pertama kali...")

        suspendCancellableCoroutine { cont: CancellableContinuation<Unit> ->
            var finished = false
            val listener = object : InstallStatusListener {
                override fun onInstallStatusUpdated(update: ModuleInstallStatusUpdate) {
                    when (update.installState) {
                        InstallState.STATE_PENDING -> {
                            onStatus("Menunggu unduhan model AI...")
                        }
                        InstallState.STATE_DOWNLOADING -> {
                            val progress = update.progressInfo
                            if (progress != null && progress.totalBytesToDownload > 0L) {
                                val pct = (progress.bytesDownloaded * 100L / progress.totalBytesToDownload)
                                    .toInt()
                                    .coerceIn(0, 100)
                                onStatus("Mengunduh model AI ($pct%)...")
                            } else {
                                onStatus("Mengunduh model AI...")
                            }
                        }
                        InstallState.STATE_INSTALLING -> {
                            onStatus("Memasang model AI di HP...")
                        }
                        InstallState.STATE_COMPLETED -> {
                            if (!finished) {
                                finished = true
                                client.unregisterListener(this)
                                if (cont.isActive) cont.resume(Unit)
                            }
                        }
                        InstallState.STATE_FAILED -> {
                            if (!finished) {
                                finished = true
                                client.unregisterListener(this)
                                if (cont.isActive) {
                                    cont.resumeWithException(
                                        IllegalStateException(
                                            "Gagal mengunduh model AI (kode ${update.errorCode}). Coba periksa koneksi internet dan Google Play Services."
                                        )
                                    )
                                }
                            }
                        }
                        InstallState.STATE_CANCELED -> {
                            if (!finished) {
                                finished = true
                                client.unregisterListener(this)
                                if (cont.isActive) {
                                    cont.resumeWithException(
                                        IllegalStateException("Unduhan model AI dibatalkan.")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            cont.invokeOnCancellation {
                finished = true
                client.unregisterListener(listener)
            }

            val request = ModuleInstallRequest.newBuilder()
                .addApi(segmenter)
                .setListener(listener)
                .build()

            client.installModules(request)
                .addOnSuccessListener { response ->
                    if (response.areModulesAlreadyInstalled() && !finished) {
                        finished = true
                        client.unregisterListener(listener)
                        if (cont.isActive) cont.resume(Unit)
                    }
                }
                .addOnFailureListener { error ->
                    if (!finished) {
                        finished = true
                        client.unregisterListener(listener)
                        if (cont.isActive) {
                            cont.resumeWithException(
                                IllegalStateException(
                                    "Tidak dapat mengunduh model AI: ${error.localizedMessage ?: "Google Play Services bermasalah"}."
                                )
                            )
                        }
                    }
                }
        }
    }

    /**
     * Hapus background dari bitmap input dan kembalikan bitmap baru ARGB_8888 transparan.
     */
    suspend fun removeBackground(
        source: Bitmap,
        onStatus: (String) -> Unit
    ): RemovalOutput {
        ensureModelReady(onStatus)

        onStatus("Mendeteksi objek utama...")
        val inputImage = InputImage.fromBitmap(source, 0)
        val result = segmenter.process(inputImage).await()

        val maskBuffer = result.foregroundConfidenceMask
            ?: throw IllegalStateException(
                "Hasil segmentasi tidak tersedia. Coba ulangi beberapa saat lagi."
            )

        onStatus("Menghapus background...")
        return withContext(Dispatchers.Default) {
            maskBuffer.rewind()
            val width = source.width
            val height = source.height
            val expectedCount = width * height
            if (maskBuffer.remaining() < expectedCount) {
                throw IllegalStateException("Ukuran mask tidak sesuai dengan ukuran foto.")
            }

            val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            output.setHasAlpha(true)

            // Olah baris per baris agar tidak perlu alokasi IntArray sebesar seluruh foto.
            val rowPixels = IntArray(width)
            var maxConfidence = 0f

            for (y in 0 until height) {
                source.getPixels(rowPixels, 0, width, 0, y, width, 1)
                for (x in 0 until width) {
                    val confidence = maskBuffer.get()
                    if (confidence > maxConfidence) {
                        maxConfidence = confidence
                    }
                    val alpha = ImageMath.confidenceToAlpha(confidence)
                    rowPixels[x] = ImageMath.applyAlphaToPixel(rowPixels[x], alpha)
                }
                output.setPixels(rowPixels, 0, width, 0, y, width, 1)
            }

            RemovalOutput(
                bitmap = output,
                subjectDetected = maxConfidence >= 0.15f
            )
        }
    }

    override fun close() {
        try {
            segmenter.close()
        } catch (_: Exception) {
            // Abaikan error penutupan saat lifecycle berakhir.
        }
    }

    private fun isNetworkConnected(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
