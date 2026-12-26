package com.kiruedit.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kiruedit.app.data.GallerySaver
import com.kiruedit.app.data.ImageLoader
import com.kiruedit.app.data.RealEsrganUpscaler
import com.kiruedit.app.data.SubjectRemover
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val subjectRemover = SubjectRemover(appContext)
    private val upscaler = RealEsrganUpscaler(appContext)

    private var activeUpscaleJob: Job? = null

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val ready = subjectRemover.isModelAvailable()
            _uiState.update { it.copy(isModelReady = ready) }
        }
    }

    fun onPhotoPicked(uri: Uri) {
        if (_uiState.value.isBusy) return

        viewModelScope.launch {
            // Lepas referensi gambar lama lebih dulu agar RAM segera lega.
            _uiState.update {
                it.copy(
                    sourceBitmap = null,
                    compareBeforeBitmap = null,
                    resultBitmap = null,
                    resultKind = ResultKind.NONE,
                    resultWidth = 0,
                    resultHeight = 0,
                    previewMode = PreviewMode.ORIGINAL,
                    isBusy = true,
                    busyMessage = "Membuka foto...",
                    progress = null,
                    canCancel = false,
                    infoMessage = null,
                    errorMessage = null,
                    savedLocation = null
                )
            }

            try {
                val loaded = withContext(Dispatchers.IO) {
                    ImageLoader.loadSafely(appContext, uri)
                }

                val resizeNote = if (loaded.wasResized) {
                    "Ukuran foto otomatis disesuaikan dari ${loaded.originalWidth}×${loaded.originalHeight} ke ${loaded.bitmap.width}×${loaded.bitmap.height} piksel supaya HP tetap ringan."
                } else {
                    null
                }

                _uiState.update {
                    it.copy(
                        sourceBitmap = loaded.bitmap,
                        compareBeforeBitmap = null,
                        resultBitmap = null,
                        resultKind = ResultKind.NONE,
                        previewMode = PreviewMode.ORIGINAL,
                        imageWidth = loaded.bitmap.width,
                        imageHeight = loaded.bitmap.height,
                        resultWidth = 0,
                        resultHeight = 0,
                        wasResizedForMemory = loaded.wasResized,
                        isBusy = false,
                        busyMessage = "",
                        progress = null,
                        canCancel = false,
                        infoMessage = resizeNote,
                        errorMessage = null
                    )
                }
            } catch (_: OutOfMemoryError) {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        busyMessage = "",
                        progress = null,
                        canCancel = false,
                        errorMessage = "Memori HP tidak cukup untuk membuka foto ini. Coba tutup aplikasi lain lalu pilih foto yang lebih kecil."
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        busyMessage = "",
                        progress = null,
                        canCancel = false,
                        errorMessage = e.localizedMessage ?: "Gagal membuka foto dari galeri."
                    )
                }
            }
        }
    }

    fun removeBackground() {
        val current = _uiState.value
        val source = current.sourceBitmap ?: return
        if (current.isBusy) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    busyMessage = "Menyiapkan proses...",
                    progress = null,
                    canCancel = false,
                    infoMessage = null,
                    errorMessage = null,
                    savedLocation = null
                )
            }

            try {
                val output = subjectRemover.removeBackground(source) { status ->
                    _uiState.update { state -> state.copy(busyMessage = status) }
                }

                val info = if (output.subjectDetected) {
                    "Background berhasil dihapus. Cek kotak-kotak di belakang objek sebagai tanda transparan."
                } else {
                    "Objek utama kurang jelas terdeteksi. Coba foto dengan orang/objek lebih jelas dan cahaya cukup."
                }

                _uiState.update {
                    it.copy(
                        compareBeforeBitmap = null,
                        resultBitmap = output.bitmap,
                        resultKind = ResultKind.BG_REMOVED,
                        resultWidth = output.bitmap.width,
                        resultHeight = output.bitmap.height,
                        previewMode = PreviewMode.RESULT,
                        isBusy = false,
                        busyMessage = "",
                        progress = null,
                        canCancel = false,
                        infoMessage = info,
                        errorMessage = null,
                        isModelReady = true
                    )
                }
            } catch (_: OutOfMemoryError) {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        busyMessage = "",
                        progress = null,
                        canCancel = false,
                        errorMessage = "Memori HP penuh saat memproses foto. Coba tutup aplikasi lain lalu ulangi."
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        busyMessage = "",
                        progress = null,
                        canCancel = false,
                        errorMessage = e.localizedMessage ?: "Gagal menghapus background."
                    )
                }
            }
        }
    }

    fun upscale2x() {
        val current = _uiState.value
        val source = current.sourceBitmap ?: return
        if (current.isBusy) return

        activeUpscaleJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    busyMessage = "Menyiapkan model Real-ESRGAN...",
                    progress = 0f,
                    canCancel = true,
                    infoMessage = null,
                    errorMessage = null,
                    savedLocation = null
                )
            }

            try {
                val output = upscaler.upscale2x(source) { p ->
                    val fraction = if (p.totalTiles > 0) {
                        p.completedTiles.toFloat() / p.totalTiles.toFloat()
                    } else {
                        0f
                    }
                    val percent = (fraction * 100f).toInt().coerceIn(0, 100)
                    _uiState.update { state ->
                        state.copy(
                            progress = fraction,
                            busyMessage = "Memperjelas 2x (${p.completedTiles}/${p.totalTiles} bagian • $percent% • ${p.backend})"
                        )
                    }
                }

                val resizeNote = if (output.inputWasResized) {
                    " Agar ringan di HP, input disesuaikan ke ${output.beforeBitmap.width}×${output.beforeBitmap.height} px."
                } else {
                    ""
                }

                _uiState.update {
                    it.copy(
                        compareBeforeBitmap = output.beforeBitmap,
                        resultBitmap = output.afterBitmap,
                        resultKind = ResultKind.UPSCALED_2X,
                        resultWidth = output.afterBitmap.width,
                        resultHeight = output.afterBitmap.height,
                        previewMode = PreviewMode.COMPARE,
                        isBusy = false,
                        busyMessage = "",
                        progress = null,
                        canCancel = false,
                        infoMessage = "Selesai 2x (${output.afterBitmap.width}×${output.afterBitmap.height} px, ${output.totalTiles} bagian, ${output.backend}). Geser garis tengah untuk membandingkan.$resizeNote",
                        errorMessage = null
                    )
                }
            } catch (_: CancellationException) {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        busyMessage = "",
                        progress = null,
                        canCancel = false,
                        infoMessage = "Proses perjelas 2x dibatalkan."
                    )
                }
            } catch (_: OutOfMemoryError) {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        busyMessage = "",
                        progress = null,
                        canCancel = false,
                        errorMessage = "Memori HP penuh saat memperjelas foto. Coba tutup aplikasi lain lalu ulangi."
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        busyMessage = "",
                        progress = null,
                        canCancel = false,
                        errorMessage = e.localizedMessage ?: "Gagal memperjelas foto."
                    )
                }
            } finally {
                activeUpscaleJob = null
            }
        }
    }

    fun cancelActiveOperation() {
        val job = activeUpscaleJob ?: return
        _uiState.update {
            it.copy(
                busyMessage = "Membatalkan setelah potongan aktif selesai...",
                canCancel = false
            )
        }
        job.cancel()
    }

    fun saveResultPng() {
        val current = _uiState.value
        val result = current.resultBitmap ?: return
        if (current.isBusy) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    busyMessage = "Menyimpan gambar PNG...",
                    progress = null,
                    canCancel = false,
                    errorMessage = null
                )
            }

            try {
                val saved = withContext(Dispatchers.IO) {
                    GallerySaver.saveTransparentPng(appContext, result)
                }

                _uiState.update {
                    it.copy(
                        isBusy = false,
                        busyMessage = "",
                        progress = null,
                        canCancel = false,
                        savedLocation = saved.displayLocation,
                        infoMessage = "Tersimpan sebagai ${saved.displayLocation}",
                        errorMessage = null
                    )
                }
            } catch (_: OutOfMemoryError) {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        busyMessage = "",
                        progress = null,
                        canCancel = false,
                        errorMessage = "Memori HP tidak cukup saat menyimpan PNG."
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        busyMessage = "",
                        progress = null,
                        canCancel = false,
                        errorMessage = e.localizedMessage ?: "Gagal menyimpan PNG ke galeri."
                    )
                }
            }
        }
    }

    fun setPreviewMode(mode: PreviewMode) {
        val current = _uiState.value
        if (mode == PreviewMode.RESULT && current.resultBitmap == null) return
        if (mode == PreviewMode.COMPARE && (current.compareBeforeBitmap == null || current.resultBitmap == null)) return
        _uiState.update { it.copy(previewMode = mode) }
    }

    fun reportError(message: String) {
        _uiState.update { it.copy(errorMessage = message) }
    }

    override fun onCleared() {
        activeUpscaleJob?.cancel()
        subjectRemover.close()
        super.onCleared()
    }
}
