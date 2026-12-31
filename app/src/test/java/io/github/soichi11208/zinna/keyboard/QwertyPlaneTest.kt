package io.github.soichi11208.zinna.keyboard

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.mozc.android.inputmethod.japanese.protobuf.ProtoCommands.CompositionMode
import org.mozc.android.inputmethod.japanese.protobuf.ProtoCommands.Request.SpecialRomanjiTable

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
            source.replaceFirst("\"action\"", "\"left\": null, \"action\""),
            source.replace("qwerty_kana", "flick_kana"))) {
            assertThrows(IllegalArgumentException::class.java) { kana.decode(bad) }
        }
    }

    @Test
    fun bothSymbolPagesReturnThroughLatinToKana() {
        fun targets(plane: QwertyPlane) = plane.decode(asset(plane)).rows
            .flatMap { it.keys }
            .mapNotNull { (it.action as? KeyAction.SwitchLayout)?.layoutId }.toSet()
        assertEquals(setOf("qwerty_ascii", "qwerty_symbol"), targets(QwertyPlane.KANA))
        assertEquals(setOf("qwerty_kana", "qwerty_symbol"), targets(QwertyPlane.ASCII))
        assertEquals(setOf("qwerty_kana", "qwerty_ascii", "qwerty_symbol2"), targets(QwertyPlane.SYMBOL))
        assertEquals(setOf("qwerty_kana", "qwerty_ascii", "qwerty_symbol"), targets(QwertyPlane.SYMBOL2))
    }

    @Test
    fun symbolPagesCannotTrapUsersOrEscapeToFlick() {
        for (page in listOf(QwertyPlane.SYMBOL, QwertyPlane.SYMBOL2)) {
            for (bad in listOf("qwerty_symbol", "flick_ascii", "custom")) {
                assertThrows(IllegalArgumentException::class.java) {
                    page.decode(asset(page).replace("qwerty_ascii", bad))
                }
            }
        }
    }

    @Test
    fun mozcModeFollowsTheBundledPlaneInBothDirections() {
        val route = listOf(QwertyPlane.KANA, QwertyPlane.ASCII, QwertyPlane.SYMBOL,
            QwertyPlane.SYMBOL2, QwertyPlane.ASCII, QwertyPlane.KANA)
        for (plane in route) {
            val style = plane.decode(asset(plane)).inputStyle
            if (plane == QwertyPlane.KANA) {
                assertEquals(SpecialRomanjiTable.QWERTY_MOBILE_TO_HIRAGANA, style.mozcTable)
                assertEquals(CompositionMode.HIRAGANA, style.mozcCompositionMode)
            } else {
                assertEquals(SpecialRomanjiTable.QWERTY_MOBILE_TO_HALFWIDTHASCII, style.mozcTable)
                assertEquals(CompositionMode.HALF_ASCII, style.mozcCompositionMode)
            }
        }
    }
}
