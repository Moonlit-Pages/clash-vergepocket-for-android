package io.github.moonlitpages.vergepocket.core

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QrImageDecoderTest {
    private fun qrPixels(text: String, size: Int = 360, inverted: Boolean = false): Triple<IntArray, Int, Int> {
        val matrix = QRCodeWriter().encode(
            text,
            BarcodeFormat.QR_CODE,
            size,
            size,
            mapOf(EncodeHintType.MARGIN to 2),
        )
        val black = if (inverted) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()
        val white = if (inverted) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
        val pixels = IntArray(size * size) { index ->
            if (matrix.get(index % size, index / size)) black else white
        }
        return Triple(pixels, size, size)
    }

    @Test
    fun decodesGeneratedQrFromPixels() {
        val text = "https://subscriptions.example.com/sub?token=unit-test-qr"
        val (pixels, width, height) = qrPixels(text)
        assertEquals(text, QrImageDecoder.decodePixels(pixels, width, height))
    }

    @Test
    fun decodesInvertedQrFromPixels() {
        val text = "clash://install-config?url=https%3A%2F%2Fsubscriptions.example.com%2Fsub"
        val (pixels, width, height) = qrPixels(text, inverted = true)
        assertEquals(text, QrImageDecoder.decodePixels(pixels, width, height))
    }

    @Test
    fun returnsNullForNonQrPixels() {
        val blank = IntArray(200 * 200) { 0xFFFFFFFF.toInt() }
        assertNull(QrImageDecoder.decodePixels(blank, 200, 200))
        assertNull(QrImageDecoder.decodePixels(IntArray(0), 10, 10))
    }
}
