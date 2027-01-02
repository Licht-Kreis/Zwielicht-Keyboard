package com.metrowin.keyboard

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.metrowin.keyboard.backup.Backup
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
class BackupTest {
    private val c: Context get() = ApplicationProvider.getApplicationContext()

    @Test fun settingsAndFilesComeBackAfterTheyAreLost() {
        val prefs = KeyboardApp.of(c).prefs
        prefs.putInt(K.KEY_HEIGHT, 120); prefs.putString(K.GIF_API_KEY, "secret"); prefs.putBoolean(K.VIBRATION, false)
        File(c.filesDir, "user").apply { mkdirs() }.resolve("it.txt").writeText("U\tciao\t3\n")
        File(c.filesDir, "background.jpg").writeBytes(byteArrayOf(1, 2, 3))
        val out = ByteArrayOutputStream(); Backup.write(c, out)

        prefs.sp.edit().clear().commit()
        File(c.filesDir, "user").deleteRecursively(); File(c.filesDir, "background.jpg").delete()
        assertEquals(100, prefs.keyHeight)

        assertTrue(Backup.restore(c, ByteArrayInputStream(out.toByteArray())) >= 3)
        assertEquals(120, prefs.keyHeight); assertEquals("secret", prefs.gifApiKey); assertFalse(prefs.vibration)
        assertEquals("U\tciao\t3\n", File(c.filesDir, "user/it.txt").readText())
        assertArrayEquals(byteArrayOf(1, 2, 3), File(c.filesDir, "background.jpg").readBytes())
    }

    private fun zip(vararg entries: Pair<String, String>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z -> for ((n, t) in entries) { z.putNextEntry(ZipEntry(n)); z.write(t.toByteArray()); z.closeEntry() } }
        return out.toByteArray()
    }

    private val meta = "backup.json" to """{"format":"metrowin-keyboard-backup","version":1,"prefs":[]}"""

    @Test fun aFileThatLeavesItsFolderIsRefusedAndNothingIsTouched() {
        val prefs = KeyboardApp.of(c).prefs
        prefs.putInt(K.KEY_HEIGHT, 130)
        for (bad in listOf("files/../evil.txt", "files/user/../../evil.txt", "files//etc/evil", "files/other/x.txt", "outside.txt")) {
            assertThrows(bad, Backup.Invalid::class.java) { Backup.restore(c, ByteArrayInputStream(zip(meta, bad to "x"))) }
        }
        assertEquals(130, prefs.keyHeight)
    }

    @Test fun somethingThatIsNotABackupIsRefused() {
        assertThrows(Exception::class.java) { Backup.restore(c, ByteArrayInputStream("not a zip".toByteArray())) }
        assertThrows(Backup.Invalid::class.java) { Backup.restore(c, ByteArrayInputStream(zip("backup.json" to """{"format":"other","version":1,"prefs":[]}"""))) }
    }

    @Test fun malformedSettingsLeaveExistingFilesAndPreferencesIntact() {
        val original = File(c.filesDir, "user/it.txt")
        original.parentFile!!.mkdirs()
        original.writeText("original")
        val prefs = KeyboardApp.of(c).prefs
        prefs.putInt(K.KEY_HEIGHT, 130)
        val bad = meta.second.replace("[]", """[{"k":"height","t":"unknown","v":123}]""")
        val data = zip("backup.json" to bad, "files/user/it.txt" to "different")
        assertThrows(Backup.Invalid::class.java) { Backup.restore(c, ByteArrayInputStream(data)) }
        assertEquals("original", original.readText())
        assertEquals(130, prefs.keyHeight)
    }

    @Test fun restoredProfilesAndClipsAreVisibleWithoutRestarting() {
        val app = KeyboardApp.of(c)
        app.profiles.save("travel")
        app.clipboard.addText("remember")
        val out = ByteArrayOutputStream()
        Backup.write(c, out, setOf("settings", "clipboard"))
        app.profiles.delete("travel")
        app.clipboard.clear()
        Backup.restore(c, out.toByteArray().inputStream())
        assertTrue("travel" in app.profiles.names())
        assertEquals("remember", app.clipboard.latestText()?.text)
    }

    @Test fun legacyArchivesLeaveProfilesAlone() {
        val profiles = KeyboardApp.of(c).profiles
        profiles.save("local")
        Backup.restore(c, zip(meta).inputStream())
        assertTrue("local" in profiles.names())
    }

    @Test fun restoreReplacesJapaneseHistoryInMemory() {
        val ja = KeyboardApp.of(c).ja
        ja.learn("はし", "橋")
        val original = ja.history.serialize()
        assertTrue(original.isNotEmpty())
        val out = ByteArrayOutputStream()
        Backup.write(c, out, setOf("words"))
        ja.clearHistory()
        Backup.restore(c, out.toByteArray().inputStream())
        assertEquals(original, ja.history.serialize())
    }

    @Test fun lockedBackupsAuthenticateBeforeChangingSettings() {
        val prefs = KeyboardApp.of(c).prefs
        val password = "correct horse 雨".toCharArray()
        val data = ByteArrayOutputStream()
        prefs.putInt(K.KEY_HEIGHT, 130)
        com.metrowin.keyboard.backup.LockedBackup.export(c, password, setOf("settings")) { data }
        val bytes = data.toByteArray()
        assertTrue(com.metrowin.keyboard.backup.LockedBackup.matches(bytes.inputStream()))
        assertFalse(com.metrowin.keyboard.backup.LockedBackup.matches(zip(meta).inputStream()))
        prefs.putInt(K.KEY_HEIGHT, 110)
        fun restore(content: ByteArray, key: CharArray) =
            com.metrowin.keyboard.backup.LockedBackup.restore(c, content.inputStream(), key)
        assertThrows(java.security.GeneralSecurityException::class.java) {
            restore(bytes, "wrong passphrase".toCharArray())
        }
        assertThrows(java.security.GeneralSecurityException::class.java) {
            restore(bytes.copyOf(bytes.size - 1), password)
        }
        assertEquals(110, prefs.keyHeight)
        restore(bytes, password)
        assertEquals(130, prefs.keyHeight)
    }
}
