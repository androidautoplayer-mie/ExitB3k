package by.bmk.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpdateCheckerTest {

    @Test
    fun `stable updater selects APK matching release tag instead of older first asset`() {
        val assets = listOf(
            "ExitB3k-v0.1.2.apk" to "https://example.test/old.apk",
            "ExitB3k-v0.1.3.apk" to "https://example.test/current.apk",
        )

        assertEquals(
            "https://example.test/current.apk",
            UpdateChecker.selectApkAssetUrl(assets, "ExitB3k-v0.1.3.apk"),
        )
    }

    @Test
    fun `stable updater does not fall back to a mismatched APK`() {
        val assets = listOf("ExitB3k-v0.1.2.apk" to "https://example.test/old.apk")

        assertNull(UpdateChecker.selectApkAssetUrl(assets, "ExitB3k-v0.1.3.apk"))
    }

    @Test
    fun `dev updater can still select its first APK asset`() {
        val assets = listOf("app-debug.apk" to "https://example.test/dev.apk")

        assertEquals("https://example.test/dev.apk", UpdateChecker.selectApkAssetUrl(assets))
    }
}
