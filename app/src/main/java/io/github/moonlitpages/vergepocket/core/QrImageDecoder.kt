package io.github.moonlitpages.vergepocket.core

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer

/**
 * Decodes a QR code from an already-loaded ARGB pixel array. Used for images
 * picked from the gallery; returns null when no QR is found (never throws).
 */
object QrImageDecoder {
    private val hints: Map<DecodeHintType, Any> = mapOf(
        DecodeHintType.TRY_HARDER to true,
        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
        DecodeHintType.CHARACTER_SET to "UTF-8",
    )

    fun decodePixels(pixels: IntArray, width: Int, height: Int): String? {
        if (width <= 0 || height <= 0 || pixels.size < width * height) return null
        fun attempt(invert: Boolean): String? {
            val source = RGBLuminanceSource(width, height, pixels)
            val luminance = if (invert) source.invert() else source
            val bitmap = BinaryBitmap(HybridBinarizer(luminance))
            return runCatching { MultiFormatReader().decode(bitmap, hints).text }.getOrNull()
        }
        return (attempt(false) ?: attempt(true))?.trim()?.takeIf { it.isNotEmpty() }
    }
}
