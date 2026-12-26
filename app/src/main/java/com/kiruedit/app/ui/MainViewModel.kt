package com.kiruedit.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kiruedit.app.data.GallerySaver
import com.kiruedit.app.data.ImageLoader
import com.kiruedit.app.data.SubjectRemover
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val subjectRemover = SubjectRemover(appContext)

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
                    resultBitmap = null,
                    previewMode = PreviewMode.ORIGINAL,
                    isBusy = true,
                    busyMessage = "Membuka foto...",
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
                        resultBitmap = null,
                        previewMode = PreviewMode.ORIGINAL,
                        imageWidth = loaded.bitmap.width,
                        imageHeight = loaded.bitmap.height,
                        wasResizedForMemory = loaded.wasResized,
                        isBusy = false,
                        busyMessage = "",
                        infoMessage = resizeNote,
                        errorMessage = null
                    )
                }
            } catch (_: OutOfMemoryError) {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        busyMessage = "",
                        errorMessage = "Memori HP tidak cukup untuk membuka foto ini. Coba tutup aplikasi lain lalu pilih foto yang lebih kecil."
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        busyMessage = "",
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
                    resultBitmap = null,
                    isBusy = true,
                    busyMessage = "Menyiapkan proses...",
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
                        resultBitmap = output.bitmap,
                        previewMode = PreviewMode.RESULT,
                        isBusy = false,
                        busyMessage = "",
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
                        errorMessage = "Memori HP penuh saat memproses foto. Coba tutup aplikasi lain lalu ulangi."
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        busyMessage = "",
                        errorMessage = e.localizedMessage ?: "Gagal menghapus background."
                    )
                }
            }
        }
    }

    fun saveResultPng() {
        val current = _uiState.value
        val result = current.resultBitmap ?: return
        if (current.isBusy) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    busyMessage = "Menyimpan PNG transparan...",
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
                        errorMessage = "Memori HP tidak cukup saat menyimpan PNG."
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        busyMessage = "",
                        errorMessage = e.localizedMessage ?: "Gagal menyimpan PNG ke galeri."
                    )
                }
            }
        }
    }

    fun setPreviewMode(mode: PreviewMode) {
        if (mode == PreviewMode.RESULT && _uiState.value.resultBitmap == null) return
        _uiState.update { it.copy(previewMode = mode) }
    }

    fun reportError(message: String) {
        _uiState.update { it.copy(errorMessage = message) }
    }

    override fun onCleared() {
        subjectRemover.close()
        super.onCleared()
    }
}
