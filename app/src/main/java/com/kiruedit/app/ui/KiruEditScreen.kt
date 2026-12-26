package com.kiruedit.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kiruedit.app.R
import com.kiruedit.app.ui.components.CheckerboardBackground
import com.kiruedit.app.ui.theme.KiruAmber
import com.kiruedit.app.ui.theme.KiruAmberContainer
import com.kiruedit.app.ui.theme.KiruBorder
import com.kiruedit.app.ui.theme.KiruError
import com.kiruedit.app.ui.theme.KiruErrorContainer
import com.kiruedit.app.ui.theme.KiruSurface
import com.kiruedit.app.ui.theme.KiruSurfaceVariant
import com.kiruedit.app.ui.theme.KiruTeal
import com.kiruedit.app.ui.theme.KiruTealContainer
import com.kiruedit.app.ui.theme.KiruTextPrimary
import com.kiruedit.app.ui.theme.KiruTextSecondary

@Composable
fun KiruEditScreen(
    state: MainUiState,
    onPickPhoto: () -> Unit,
    onRemoveBackground: () -> Unit,
    onSavePng: () -> Unit,
    onPreviewModeChange: (PreviewMode) -> Unit
) {
    val scrollState = rememberScrollState()
    val hasSource = state.sourceBitmap != null
    val hasResult = state.resultBitmap != null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header sederhana
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Kiru Edit",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = KiruTextPrimary
                    )
                )
                Text(
                    text = "Hapus background foto jadi PNG transparan",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = KiruTextSecondary
                    )
                )
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = KiruTealContainer
            ) {
                Text(
                    text = "Tahap 1",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = KiruTeal,
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }
        }

        // Toggle Asli / Transparan hanya tampil setelah background berhasil dihapus
        AnimatedVisibility(visible = hasResult) {
            PreviewModeToggle(
                selectedMode = state.previewMode,
                onSelect = onPreviewModeChange
            )
        }

        // Area pratinjau foto utama
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = KiruSurface,
            border = BorderStroke(1.dp, KiruBorder)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 5f),
                contentAlignment = Alignment.Center
            ) {
                if (!hasSource && !state.isBusy) {
                    EmptyPhotoPlaceholder(onPickPhoto = onPickPhoto)
                } else {
                    val activeBitmap = when {
                        state.previewMode == PreviewMode.RESULT && state.resultBitmap != null -> state.resultBitmap
                        else -> state.sourceBitmap
                    }

                    if (state.previewMode == PreviewMode.RESULT && state.resultBitmap != null) {
                        CheckerboardBackground(
                            modifier = Modifier.fillMaxSize(),
                            squareSize = 12.dp
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(KiruSurfaceVariant)
                        )
                    }

                    if (activeBitmap != null) {
                        val imageBitmap = remember(activeBitmap) { activeBitmap.asImageBitmap() }
                        Image(
                            bitmap = imageBitmap,
                            contentDescription = if (state.previewMode == PreviewMode.RESULT) {
                                "Hasil foto tanpa background"
                            } else {
                                "Foto asli"
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(8.dp),
                            contentScale = ContentScale.Fit
                        )
                    }

                    if (hasSource && state.imageWidth > 0 && state.imageHeight > 0 && !state.isBusy) {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(12.dp),
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xCC14211F)
                        ) {
                            Text(
                                text = "${state.imageWidth} × ${state.imageHeight} px",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                // Overlay proses agar tombol & layar tetap tenang saat AI bekerja
                if (state.isBusy) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xD9FFFFFF)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.padding(28.dp)
                        ) {
                            CircularProgressIndicator(
                                color = KiruTeal,
                                strokeWidth = 3.5.dp,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = state.busyMessage.ifBlank { "Memproses..." },
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = KiruTextPrimary,
                                    fontWeight = FontWeight.Medium
                                ),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }

        // Pesan error
        AnimatedVisibility(visible = state.errorMessage != null) {
            StatusBanner(
                backgroundColor = KiruErrorContainer,
                textColor = KiruError,
                text = state.errorMessage.orEmpty()
            )
        }

        // Pesan berhasil tersimpan / info penting
        AnimatedVisibility(visible = state.savedLocation != null) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = KiruTealContainer
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_check_circle),
                        contentDescription = null,
                        tint = KiruTeal,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Tersimpan di galeri: ${state.savedLocation}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = KiruTextPrimary,
                            fontWeight = FontWeight.Medium
                        )
                    )
                }
            }
        }

        AnimatedVisibility(visible = state.infoMessage != null && state.savedLocation == null) {
            StatusBanner(
                backgroundColor = KiruAmberContainer,
                textColor = KiruAmber,
                text = state.infoMessage.orEmpty()
            )
        }

        // Tombol aksi utama
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onPickPhoto,
                enabled = !state.isBusy,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, KiruBorder)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_photo),
                    contentDescription = null,
                    tint = KiruTeal,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (hasSource) "Ganti Foto" else "Pilih Foto",
                    color = KiruTeal,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }

            Button(
                onClick = onRemoveBackground,
                enabled = hasSource && !state.isBusy,
                modifier = Modifier
                    .weight(1.2f)
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = KiruTeal,
                    contentColor = Color.White,
                    disabledContainerColor = Color(0xFFB7CCC9),
                    disabledContentColor = Color.White
                )
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_cutout),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Hapus BG",
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }

        Button(
            onClick = onSavePng,
            enabled = hasResult && !state.isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF14211F),
                contentColor = Color.White,
                disabledContainerColor = Color(0xFFDCE4E2),
                disabledContentColor = Color(0xFF7B8E8B)
            )
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_download),
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Simpan PNG Transparan",
                fontWeight = FontWeight.SemiBold
            )
        }

        // Info jujur tentang status model offline
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = KiruSurfaceVariant
        ) {
            val statusText = when (state.isModelReady) {
                true -> "Model AI sudah siap di HP — bisa dipakai offline tanpa kuota."
                false -> "Saat pertama kali dipakai, Google Play Services akan mengunduh model AI gratis (butuh internet sekali saja). Setelah itu bisa offline."
                null -> "Proses dilakukan langsung di HP secara gratis, tanpa server berbayar."
            }
            Text(
                text = statusText,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                style = MaterialTheme.typography.bodySmall.copy(
                    color = KiruTextSecondary,
                    lineHeight = 18.sp
                )
            )
        }
    }
}

@Composable
private fun EmptyPhotoPlaceholder(onPickPhoto: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(KiruTealContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_photo),
                contentDescription = null,
                tint = KiruTeal,
                modifier = Modifier.size(30.dp)
            )
        }

        Text(
            text = "Belum ada foto dipilih",
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.SemiBold,
                color = KiruTextPrimary
            ),
            textAlign = TextAlign.Center
        )

        Text(
            text = "Pilih foto dari galeri, lalu tekan Hapus BG untuk membuat gambar PNG transparan.",
            style = MaterialTheme.typography.bodySmall.copy(
                color = KiruTextSecondary,
                lineHeight = 19.sp
            ),
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(4.dp))

        Button(
            onClick = onPickPhoto,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = KiruTeal,
                contentColor = Color.White
            )
        ) {
            Text(
                text = "Pilih Foto dari Galeri",
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun PreviewModeToggle(
    selectedMode: PreviewMode,
    onSelect: (PreviewMode) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = KiruSurfaceVariant
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SegmentTab(
                label = "Asli",
                selected = selectedMode == PreviewMode.ORIGINAL,
                modifier = Modifier.weight(1f),
                onClick = { onSelect(PreviewMode.ORIGINAL) }
            )
            SegmentTab(
                label = "Transparan",
                selected = selectedMode == PreviewMode.RESULT,
                modifier = Modifier.weight(1f),
                onClick = { onSelect(PreviewMode.RESULT) }
            )
        }
    }
}

@Composable
private fun SegmentTab(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) KiruSurface else Color.Transparent,
        shadowElevation = if (selected) 1.dp else 0.dp
    ) {
        Box(
            modifier = Modifier.padding(vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = if (selected) KiruTeal else KiruTextSecondary,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                )
            )
        }
    }
}

@Composable
private fun StatusBanner(
    backgroundColor: Color,
    textColor: Color,
    text: String
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = backgroundColor
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            style = MaterialTheme.typography.bodySmall.copy(
                color = textColor,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Medium
            )
        )
    }
}
