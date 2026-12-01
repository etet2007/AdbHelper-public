package command

import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import kotlin.test.*

class WirelessQrPairingTest {
    @Test fun `paired phone connects despite stale mdns service before or after live service`() {
        for (liveFirst in listOf(false, true)) {
            val stale = "adb-5f74e17d-t3A09P _adb-tls-connect._tcp 192.168.31.126:37441"
            val live = "adb-5f74e17d-t3A09P (2) _adb-tls-connect._tcp 192.168.31.126:40345"
            val services = parseWirelessServices((if (liveFirst) listOf(live, stale) else listOf(stale, live)).joinToString("\n"))
            val client = WirelessAdbClient { args, _ ->
                when (args) {
                    listOf("connect", "192.168.31.126:37441") -> AdbResult(0, "failed to connect to '192.168.31.126:37441': Connection refused")
                    listOf("connect", "192.168.31.126:40345") -> AdbResult(0, "connected to 192.168.31.126:40345")
                    listOf("devices") -> AdbResult(0, "List of devices attached\n192.168.31.126:40345\tdevice")
                    else -> error("Unexpected command: $args")
                }
            }
            val phone = WirelessService("studio-session", WirelessEndpoint.parse("192.168.31.126:39999"), true)
            assertEquals("192.168.31.126:40345", client.connectPairedPhone(phone, services).connectedSerial)
        }
    }

    @Test fun `paired phone never connects to pairing service or another host`() {
        val services = parseWirelessServices("""
            studio-session _adb-tls-pairing._tcp 192.168.31.126:39999
            other-phone _adb-tls-connect._tcp 192.168.31.127:40345
        """.trimIndent())
        val client = WirelessAdbClient { args, _ -> error("Must not execute: $args") }
        val result = client.connectPairedPhone(services.first(), services)
        assertFalse(result.success)
        assertNull(result.connectedSerial)
    }

    @Test fun `failed candidates keep their connection error visible`() {
        val services = parseWirelessServices("phone _adb-tls-connect._tcp 192.168.31.126:37441")
        val phone = WirelessService("studio-session", WirelessEndpoint.parse("192.168.31.126:39999"), true)
        val client = WirelessAdbClient { _, _ -> AdbResult(0, "failed to connect: Connection refused") }
        val result = client.connectPairedPhone(phone, services)
        assertFalse(result.success)
        assertTrue(result.message.contains("Connection refused"))
    }

    @Test fun `QR contains Android ADB protocol and is locally decodable`() {
        val session = WirelessQrSession.create()
        assertTrue(session.serviceName.startsWith("studio-"))
        assertTrue(session.payload.startsWith("WIFI:T:ADB;S:${session.serviceName};P:"))
        assertTrue(session.payload.endsWith(";;"))
        assertFalse(session.toString().contains(session.secret))
        val image = session.qrImage()
        val pixels = image.getRGB(0, 0, image.width, image.height, null, 0, image.width)
        val decoded = QRCodeReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(image.width, image.height, pixels))))
        assertEquals(session.payload, decoded.text)
        assertNotEquals(session.payload, WirelessQrSession.create().payload)
    }

    @Test fun `QR pairing only accepts service belonging to the displayed session`() {
        val session = WirelessQrSession.create()
        val client = WirelessAdbClient { args, input ->
            assertEquals(listOf("pair", "192.168.1.8:37123"), args)
            assertEquals(session.secret + "\n", input)
            AdbResult(0, "Successfully paired to 192.168.1.8:37123 [guid=adb-phone]")
        }
        val endpoint = WirelessEndpoint.parse("192.168.1.8:37123")
        assertTrue(client.pairQr(session, WirelessService(session.serviceName, endpoint, true)).success)
        assertFailsWith<IllegalArgumentException> { client.pairQr(session, WirelessService("studio-other", endpoint, true)) }
        assertFailsWith<IllegalArgumentException> { client.pairQr(session, WirelessService(session.serviceName, endpoint, false)) }
    }

    @Test fun `connection recognizes matching online mdns transport instead of another phone`() {
        val client = WirelessAdbClient { args, _ ->
            when (args.first()) {
                "connect" -> AdbResult(0, "already connected to 192.168.1.8:41234")
                "devices" -> AdbResult(0, "List of devices attached\nadb-phone-guid._adb-tls-connect._tcp\tdevice\nadb-other._adb-tls-connect._tcp\tdevice")
                "mdns" -> AdbResult(0, "adb-phone-guid _adb-tls-connect._tcp 192.168.1.8:41234")
                else -> error("Unexpected command")
            }
        }
        assertEquals("adb-phone-guid._adb-tls-connect._tcp", client.connect("192.168.1.8:41234").connectedSerial)
    }
}
