package com.kiruedit.app

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kiruedit.app.ui.KiruEditScreen
import com.kiruedit.app.ui.MainViewModel
import com.kiruedit.app.ui.theme.KiruEditTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            KiruEditTheme {
                val context = LocalContext.current
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                val photoPickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.PickVisualMedia()
                ) { uri ->
                    if (uri != null) {
                        viewModel.onPhotoPicked(uri)
                    }
                }

                val legacyStoragePermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    if (granted) {
                        viewModel.saveResultPng()
                    } else {
                        viewModel.reportError(
                            "Izin penyimpanan diperlukan di Android 7–9 untuk menyimpan PNG ke galeri."
                        )
                    }
                }

                KiruEditScreen(
                    state = uiState,
                    onPickPhoto = {
                        try {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        } catch (_: ActivityNotFoundException) {
                            viewModel.reportError("Tidak ditemukan aplikasi galeri untuk memilih foto.")
                        }
                    },
                    onRemoveBackground = viewModel::removeBackground,
                    onUpscale2x = viewModel::upscale2x,
                    onCancelOperation = viewModel::cancelActiveOperation,
                    onSavePng = {
                        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
                            val hasPermission = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.WRITE_EXTERNAL_STORAGE
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasPermission) {
                                viewModel.saveResultPng()
                            } else {
                                legacyStoragePermissionLauncher.launch(
                                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                                )
                            }
                        } else {
                            viewModel.saveResultPng()
                        }
                    },
                    onPreviewModeChange = viewModel::setPreviewMode
                )
            }
        }
    }
}
