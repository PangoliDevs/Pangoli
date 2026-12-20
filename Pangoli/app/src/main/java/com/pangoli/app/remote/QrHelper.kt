package com.pangoli.app.remote

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter

data class QrLinkPayload(val ip: String, val port: Int, val pin: String)

object QrHelper {
    fun buildUri(ip: String, port: Int, pin: String): String =
        "pangoli://link?ip=$ip&port=$port&pin=$pin"

    fun generateQrBitmap(content: String, sizePx: Int = 420): Bitmap? {
        return runCatching {
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            for (x in 0 until sizePx) {
                for (y in 0 until sizePx) {
                    bmp.setPixel(x, y, if (matrix[x, y]) Color.parseColor("#0B0B0B") else Color.WHITE)
                }
            }
            bmp
        }.getOrNull()
    }

    fun decodeFromBitmap(bitmap: Bitmap): QrLinkPayload? {
        return runCatching {
            val w = bitmap.width
            val h = bitmap.height
            val pixels = IntArray(w * h)
            bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
            val source = RGBLuminanceSource(w, h, pixels)
            val binary = BinaryBitmap(HybridBinarizer(source))
            val result = MultiFormatReader().decode(binary)
            parseUri(result.text)
        }.getOrNull()
    }

    fun parseUri(raw: String): QrLinkPayload? {
        val uri = Uri.parse(raw.trim())
        if (uri.scheme != "pangoli") return null
        val ip = uri.getQueryParameter("ip").orEmpty()
        val pin = uri.getQueryParameter("pin").orEmpty()
        val port = uri.getQueryParameter("port")?.toIntOrNull() ?: PangoliRemote.PC_PORT
        if (ip.isBlank() || pin.isBlank()) return null
        return QrLinkPayload(ip, port, pin)
    }
}
