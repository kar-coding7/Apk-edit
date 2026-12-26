package com.kiruedit.app.ui

import android.graphics.Bitmap

enum class PreviewMode {
    ORIGINAL,
    RESULT
}

data class MainUiState(
    val sourceBitmap: Bitmap? = null,
    val resultBitmap: Bitmap? = null,
    val previewMode: PreviewMode = PreviewMode.ORIGINAL,
    val imageWidth: Int = 0,
    val imageHeight: Int = 0,
    val wasResizedForMemory: Boolean = false,
    val isBusy: Boolean = false,
    val busyMessage: String = "",
    val infoMessage: String? = null,
    val errorMessage: String? = null,
    val savedLocation: String? = null,
    val isModelReady: Boolean? = null
)
