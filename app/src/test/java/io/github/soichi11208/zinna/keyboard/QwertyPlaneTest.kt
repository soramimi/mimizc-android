package io.github.soichi11208.zinna.keyboard

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class QwertyPlaneTest {
    private fun asset(plane: QwertyPlane) =
        File("src/main/assets/layouts/${plane.id}.json").readText()

    @Test
    fun onlyFourBundledPlanesAreAddressable() {
        assertEquals(4, QwertyPlane.entries.size)
        for (plane in QwertyPlane.entries) {
            assertEquals(plane, QwertyPlane.fromId(plane.id))
            assertEquals(plane.style, plane.decode(asset(plane)).inputStyle)
        }
        for (id in listOf("flick_kana", "flick_ascii", "flick_symbol", "flick_symbol2",
            "FLICK", "MIXED", "../qwerty_kana", "", "custom")) {
            assertNull(id, QwertyPlane.fromId(id))
        }
    }

    @Test
    fun corruptedOrSubstitutedKanaIsRejected() {
        val kana = QwertyPlane.KANA
        val source = asset(kana)
        for (bad in listOf("{", asset(QwertyPlane.ASCII),
            source.replace("QWERTY_HIRAGANA", "FLICK_HIRAGANA"),
            source.replace("qwerty_kana", "flick_kana"))) {
            assertThrows(IllegalArgumentException::class.java) { kana.decode(bad) }
        }
    }
}
