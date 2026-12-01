package command

import kotlin.test.*

class WirelessAdbTest {
    @Test fun `discovery preserves renamed services with spaces and stale endpoints`() {
        val services = parseWirelessServices("""
            List of discovered mdns services
            adb-5f74e17d-t3A09P (2) _adb-tls-connect._tcp 192.168.31.126:40345
            adb-5f74e17d-t3A09P _adb-tls-connect._tcp 192.168.31.126:37441
        """.trimIndent())
        assertEquals(listOf("192.168.31.126:40345", "192.168.31.126:37441"), services.map { it.endpoint.address })
        assertEquals("adb-5f74e17d-t3A09P (2)", services.first().name)
    }

    @Test fun `validates endpoints before executing adb`() {
        assertEquals("192.168.1.8:37123", WirelessEndpoint.parse(" 192.168.1.8:37123 ").address)
        for (bad in listOf("", "192.168.1.8", "256.1.1.1:5555", "1.2.3.4:0", "1.2.3.4:65536", "1.2.3.4:5555;touch /tmp/bad")) {
            assertFailsWith<IllegalArgumentException> { WirelessEndpoint.parse(bad) }
        }
    }

    @Test fun `discovery distinguishes pairing and connection ports and ignores noise`() {
        val services = parseWirelessServices("""
            List of discovered mdns services
            adb-phone-guid _adb-tls-pairing._tcp 192.168.1.8:37123
            adb-phone-other _adb-tls-connect._tcp. 192.168.1.8:41234
            old-device _adb._tcp 192.168.1.9:5555
            bad _adb-tls-connect._tcp 999.1.1.1:123
        """.trimIndent())
        assertEquals(2, services.size)
        assertTrue(services[0].isPairing)
        assertFalse(services[1].isPairing)
        assertEquals("192.168.1.8:41234", services[1].endpoint.address)
    }

    @Test fun `pairing passes code via stdin and rejects invalid codes`() {
        val client = WirelessAdbClient { args, input ->
            assertEquals(listOf("pair", "192.168.1.8:37123"), args)
            assertEquals("012345\n", input)
            AdbResult(0, "Successfully paired to 192.168.1.8:37123 [guid=adb-phone]")
        }
        assertTrue(client.pair("192.168.1.8:37123", "012345").success)
        assertFailsWith<IllegalArgumentException> { client.pair("192.168.1.8:37123", "12345;") }
    }

    @Test fun `exit zero with adb connection failure is not success`() {
        val client = WirelessAdbClient { _, _ -> AdbResult(0, "failed to connect to '192.168.1.8:41234': Connection refused") }
        assertFalse(client.connect("192.168.1.8:41234").success)
    }

    @Test fun `connection requires target online not another device or offline target`() {
        for (listing in listOf("usb-phone\tdevice", "192.168.1.8:41234\toffline")) {
            val client = WirelessAdbClient { args, _ ->
                if (args.first() == "connect") AdbResult(0, "connected to 192.168.1.8:41234")
                else AdbResult(0, "List of devices attached\n$listing")
            }
            assertFalse(client.connect("192.168.1.8:41234").success)
        }
        val client = WirelessAdbClient { args, _ ->
            if (args.first() == "connect") AdbResult(0, "already connected to 192.168.1.8:41234")
            else AdbResult(0, "List of devices attached\n192.168.1.8:41234\tdevice")
        }
        assertEquals("192.168.1.8:41234", client.connect("192.168.1.8:41234").connectedSerial)
    }

    @Test fun `online verification timeout preserves its cause`() {
        val client = WirelessAdbClient { args, _ ->
            if (args.first() == "connect") AdbResult(0, "connected to 192.168.1.8:41234")
            else AdbResult(-1, "", timedOut = true)
        }
        val result = client.connect("192.168.1.8:41234")
        assertFalse(result.success)
        assertTrue(result.message.contains("超时"))
    }

    @Test fun `timeout and pairing error remain failures`() {
        val timeout = WirelessAdbClient { _, _ -> AdbResult(-1, "", timedOut = true) }
        assertFalse(timeout.pair("192.168.1.8:37123", "012345").success)
        val error = WirelessAdbClient { _, _ -> AdbResult(1, "error: protocol fault (couldn't read status message)") }
        assertFalse(error.pair("192.168.1.8:37123", "012345").success)
        assertFailsWith<IllegalStateException> { error.discover() }
    }
}
