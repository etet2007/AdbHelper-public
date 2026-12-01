package command

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.awt.image.BufferedImage
import java.security.SecureRandom

/** Kept only in memory for the displayed pairing session. Never log the payload. */
class WirelessQrSession private constructor(val serviceName: String, internal val secret: String) {
    val payload: String get() = "WIFI:T:ADB;S:$serviceName;P:$secret;;"

    fun qrImage(): BufferedImage {
        val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 320, 320,
            mapOf(EncodeHintType.MARGIN to 4))
        return BufferedImage(matrix.width, matrix.height, BufferedImage.TYPE_INT_RGB).apply {
            for (y in 0 until height) for (x in 0 until width) {
                setRGB(x, y, if (matrix[x, y]) 0x000000 else 0xFFFFFF)
            }
        }
    }

    override fun toString(): String = "WirelessQrSession($serviceName)"

    companion object {
        fun create(): WirelessQrSession {
            val random = SecureRandom()
            val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789"
            fun token(length: Int) = (1..length).map { alphabet[random.nextInt(alphabet.length)] }.joinToString("")
            return WirelessQrSession("studio-${token(12)}", token(16))
        }
    }
}
