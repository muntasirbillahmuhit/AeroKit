package com.example.aerokit

import android.graphics.Bitmap
import com.example.aerokit.data.CodeSymbology
import com.example.aerokit.data.QrBarcodeEngine
import com.example.aerokit.data.ScannedPayloadType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class QrBarcodeEngineTest {

    @Test
    fun encodeAndDecode_roundtripsAllSupportedSymbologies() {
        CodeSymbology.entries.forEach { symbology ->
            val encoded = QrBarcodeEngine.encodeCodeBitmap(
                rawPayload = symbology.samplePayload,
                symbology = symbology
            )
            assertTrue("Expected encoding success for ${symbology.label}", encoded.isSuccess)
            val bitmap = encoded.getOrThrow()
            try {
                val decoded = QrBarcodeEngine.decodeBitmap(bitmap)
                assertNotNull("Expected decoding success for ${symbology.label}", decoded)
                assertEquals(symbology.samplePayload, decoded!!.first)
                assertEquals(symbology.format.name, decoded.second)
            } finally {
                bitmap.recycle()
            }
        }
    }

    @Test
    fun decodeBitmap_handlesRotatedVertical1DBarcode() {
        val horizontal = QrBarcodeEngine.encodeCodeBitmap(
            rawPayload = "AEROKIT-9876",
            symbology = CodeSymbology.CODE_128
        ).getOrThrow()

        val w = horizontal.width
        val h = horizontal.height
        val srcPixels = IntArray(w * h)
        horizontal.getPixels(srcPixels, 0, w, 0, 0, w, h)
        horizontal.recycle()

        val rotatedPixels = IntArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                rotatedPixels[x * h + (h - 1 - y)] = srcPixels[y * w + x]
            }
        }
        val vertical = Bitmap.createBitmap(h, w, Bitmap.Config.ARGB_8888).apply {
            setPixels(rotatedPixels, 0, h, 0, 0, h, w)
        }

        try {
            val decoded = QrBarcodeEngine.decodeBitmap(vertical)
            assertNotNull(decoded)
            assertEquals("AEROKIT-9876", decoded!!.first)
            assertEquals("CODE_128", decoded.second)
        } finally {
            vertical.recycle()
        }
    }

    @Test
    fun encodeCodeBitmap_rejectsInvalidBarcodePayloadsWithClearErrors() {
        val badEan = QrBarcodeEngine.encodeCodeBitmap("1234", CodeSymbology.EAN_13)
        assertTrue(badEan.isFailure)

        val badUpc = QrBarcodeEngine.encodeCodeBitmap("abc", CodeSymbology.UPC_A)
        assertTrue(badUpc.isFailure)

        val badCode39 = QrBarcodeEngine.encodeCodeBitmap("lowercase_invalid", CodeSymbology.CODE_39)
        assertTrue(badCode39.isFailure)

        val badItf = QrBarcodeEngine.encodeCodeBitmap("123", CodeSymbology.ITF)
        assertTrue(badItf.isFailure)
    }

    @Test
    fun classifyPayload_detectsUrlsWifiEmailPhoneAndRetailBarcodes() {
        assertEquals(
            ScannedPayloadType.URL,
            QrBarcodeEngine.classifyPayload("https://aerokit.app", "QR_CODE").type
        )
        val wifi = QrBarcodeEngine.classifyPayload("WIFI:T:WPA;S:AeroGuest;P:pass123;;", "QR_CODE")
        assertEquals(ScannedPayloadType.WIFI, wifi.type)
        assertEquals("SSID: AeroGuest", wifi.detailHint)

        assertEquals(
            ScannedPayloadType.EMAIL,
            QrBarcodeEngine.classifyPayload("mailto:hello@example.com", "QR_CODE").type
        )
        assertEquals(
            ScannedPayloadType.PHONE,
            QrBarcodeEngine.classifyPayload("tel:+15550100", "QR_CODE").type
        )
        assertEquals(
            ScannedPayloadType.PRODUCT,
            QrBarcodeEngine.classifyPayload("4006381333931", "EAN_13").type
        )
    }
}
