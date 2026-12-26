package com.kiruedit.app

import com.kiruedit.app.data.ImageLoader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.IOException

class ImageLoaderTest {

    private class TrackedInputStream(data: ByteArray) : ByteArrayInputStream(data) {
        var isClosed = false
            private set

        override fun close() {
            isClosed = true
            super.close()
        }
    }

    @Test
    fun decodeImageBounds_returnsDimensionsWhenDecodeReturnsNullAndClosesStream() {
        val stream = TrackedInputStream(byteArrayOf(1, 2, 3))

        val (width, height) = ImageLoader.decodeImageBounds(
            openStream = { stream },
            decodeBounds = {
                // Mensimulasikan BitmapFactory.decodeStream(..., inJustDecodeBounds = true)
                // yang selalu mengembalikan null namun mengisi outWidth & outHeight.
                1200 to 1600
            }
        )

        assertEquals(1200, width)
        assertEquals(1600, height)
        assertTrue("Stream seharusnya ditutup setelah membaca ukuran gambar", stream.isClosed)
    }

    @Test
    fun decodeImageBounds_throwsWhenOpenStreamReturnsNull() {
        try {
            ImageLoader.decodeImageBounds(
                openStream = { null },
                decodeBounds = { 100 to 100 }
            )
            fail("Seharusnya melempar IOException saat openInputStream null")
        } catch (e: IOException) {
            assertEquals("Tidak bisa membuka foto dari galeri.", e.message)
        }
    }

    @Test
    fun decodeImageBounds_throwsWhenDimensionsInvalidAndClosesStream() {
        val stream = TrackedInputStream(byteArrayOf(1, 2, 3))

        try {
            ImageLoader.decodeImageBounds(
                openStream = { stream },
                decodeBounds = { -1 to 0 }
            )
            fail("Seharusnya melempar IOException saat ukuran gambar <= 0")
        } catch (e: IOException) {
            assertEquals("Format gambar tidak didukung atau file rusak.", e.message)
            assertTrue("Stream tetap harus ditutup walau ukuran tidak valid", stream.isClosed)
        }
    }
}
