package command

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppStorageDirectoriesTest {
    @Test
    fun `rejects package names that cannot be Android package paths`() {
        assertEquals(false, isValidApplicationId("com.example.music;rm -rf /"))
        assertEquals(false, isValidApplicationId(""))
        assertEquals(true, isValidApplicationId("com.example.music_2"))
    }

    @Test
    fun `exposes the four app storage roots for file management`() {
        assertEquals(
            listOf(
                AppStorageRoot("内部存储", "/data/data/com.example.music"),
                AppStorageRoot("外部私有", "/sdcard/Android/data/com.example.music"),
                AppStorageRoot("外部媒体", "/sdcard/Android/media/com.example.music"),
                AppStorageRoot("外部 OBB", "/sdcard/Android/obb/com.example.music")
            ),
            appStorageRoots("com.example.music")
        )
    }

    @Test
    fun `parses directories and files from a device listing`() {
        assertEquals(
            DeviceDirectoryListing(
                path = "/sdcard/Android/data/com.example.music",
                entries = listOf(
                    DeviceDirectoryEntry("cache", "/sdcard/Android/data/com.example.music/cache", true),
                    DeviceDirectoryEntry("settings.json", "/sdcard/Android/data/com.example.music/settings.json", false)
                )
            ),
            parseDeviceDirectoryListing(
                "/sdcard/Android/data/com.example.music",
                listOf("cache/", "settings.json")
            )
        )
    }

    @Test
    fun `retries internal storage access with run as only after permission denial`() {
        assertEquals(
            StorageAccessMethod.RUN_AS,
            nextStorageAccessMethod(StorageAccessMethod.ADB_SHELL, listOf("ls: /data/data/app: Permission denied"))
        )
        assertEquals(
            null,
            nextStorageAccessMethod(StorageAccessMethod.ADB_SHELL, listOf("ls: missing: No such file or directory"))
        )
    }

    @Test
    fun `creates an incremented download name instead of overwriting`() {
        val downloads = File("/tmp/Downloads")
        val candidate = nextAvailableDownloadPath(
            downloadsDirectory = downloads,
            packageName = "com.example.music",
            root = AppStorageRoot("外部私有", "/sdcard/Android/data/com.example.music"),
            remotePath = "/sdcard/Android/data/com.example.music/cache/report.txt",
            exists = { file ->
                file.path in setOf(
                    "/tmp/Downloads/AdbHelper/com.example.music/外部私有/cache/report.txt",
                    "/tmp/Downloads/AdbHelper/com.example.music/外部私有/cache/report (1).txt"
                )
            }
        )

        assertEquals(
            File("/tmp/Downloads/AdbHelper/com.example.music/外部私有/cache/report (2).txt"),
            candidate
        )
    }

    private fun downloadWithCommand(destination: File, command: String): DeviceDownload {
        val output = StringBuffer()
        val process = CommandExecutor().startStreamingCommand(
            command,
            onLine = { output.appendLine(it) },
            onError = { output.appendLine(it) }
        )
        return DeviceDownload(process, destination, output)
    }

    @Test
    fun `failed transfer preserves final error even when a partial file exists`() {
        val directory = Files.createTempDirectory("download-test").toFile()
        try {
            val partial = directory.resolve("partial.txt").apply { writeText("partial") }
            val result = downloadWithCommand(partial, "echo 'adb: Permission denied' >&2; exit 1").awaitResult()
            assertNull(result.file)
            assertTrue(result.error.orEmpty().contains("Permission denied"))
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun `successful exit without downloaded file is a failure`() {
        val directory = Files.createTempDirectory("download-test").toFile()
        try {
            val result = downloadWithCommand(directory.resolve("missing"), "exit 0").awaitResult()
            assertNull(result.file)
            assertTrue(result.error.orEmpty().contains("未生成"))
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun `successful transfer accepts a file or directory and informational stderr`() {
        val directory = Files.createTempDirectory("download-test").toFile()
        try {
            val file = directory.resolve("empty.txt").apply { createNewFile() }
            for (destination in listOf(file, directory)) {
                val result = downloadWithCommand(destination, "echo '1 file pulled' >&2; exit 0").awaitResult()
                assertEquals(destination, result.file)
                assertNull(result.error)
            }
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun `actual adb download failure never reports a downloaded file`() {
        val directory = Files.createTempDirectory("download-test").toFile()
        try {
            val executor = CommandExecutor().apply {
                deviceSerial = "adbhelper-nonexistent-device-probe"
            }
            val destination = directory.resolve("外部私有/report with spaces.txt")
            val result = executor.startDeviceDownload(
                "/sdcard/Android/data/com.example.probe/files/report.txt", destination
            ).awaitResult()
            assertNull(result.file)
            assertTrue(result.error.orEmpty().contains("下载失败"))
            assertEquals(false, destination.exists())
        } finally {
            directory.deleteRecursively()
        }
    }

}
