package com.kiruedit.app.ui

import android.graphics.Bitmap

enum class PreviewMode {
    ORIGINAL,
    COMPARE,
    RESULT
}

enum class ResultKind {
    NONE,
    BG_REMOVED,
    UPSCALED_2X
}

data class MainUiState(
    val sourceBitmap: Bitmap? = null,
    val compareBeforeBitmap: Bitmap? = null,
    val resultBitmap: Bitmap? = null,
    val resultKind: ResultKind = ResultKind.NONE,
    val previewMode: PreviewMode = PreviewMode.ORIGINAL,
    val imageWidth: Int = 0,
    val imageHeight: Int = 0,
    val resultWidth: Int = 0,
    val resultHeight: Int = 0,
    val wasResizedForMemory: Boolean = false,
    val isBusy: Boolean = false,
    val busyMessage: String = "",
    val progress: Float? = null,
    val canCancel: Boolean = false,
    val infoMessage: String? = null,
    val errorMessage: String? = null,
    val savedLocation: String? = null,
    val isModelReady: Boolean? = null
)
