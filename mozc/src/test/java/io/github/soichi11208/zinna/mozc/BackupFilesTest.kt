package io.github.soichi11208.zinna.mozc

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class BackupFilesTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun restoreSkipsRetiredOverridesAndKeepsBackground() {
        val root = temporary.root
        val data = byteArrayOf(1, 2, 3)
        for (directory in listOf("layouts", "themes")) {
            ProfileBackup.restoreFile(root, "./$directory/custom.json", data)
            assertFalse(File(root, directory).exists())
        }
        val path = "backgrounds/keyboard_background"
        ProfileBackup.restoreFile(root, path, data)
        assertArrayEquals(data, File(root, path).readBytes())
    }
}
