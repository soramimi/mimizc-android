package io.github.soichi11208.zinna.keyboard

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QwertyInputTest {
    private fun keys(plane: QwertyPlane): List<KeySpec> {
        val text = File("src/main/assets/layouts/${plane.id}.json").readText()
        return plane.decode(text).rows.flatMap { it.keys }
    }

    @Test
    fun kanaAndLatinSendLowercaseRomanKeys() {
        for (plane in listOf(QwertyPlane.KANA, QwertyPlane.ASCII)) {
            val keys = keys(plane)
            for (letter in 'a'..'z') {
                val key = keys.single { it.id == "letter_$letter" }
                assertEquals(KeyAction.Input(letter.toString()), key.action)
            }
            assertEquals(plane == QwertyPlane.ASCII, keys.any { it.action == KeyAction.Shift })
            assertEquals(plane == QwertyPlane.KANA, keys.any { it.action == KeyAction.Convert })
        }
    }

    @Test
    fun symbolKeysInsertVerbatimIncludingAllDigits() {
        val symbols = keys(QwertyPlane.SYMBOL)
        val digits = "1234567890".map { digit -> symbols.single { it.id == "digit_$digit" }.action }
        assertEquals("1234567890".map { KeyAction.InsertSymbol(it.toString()) }, digits)
        for (plane in listOf(QwertyPlane.SYMBOL, QwertyPlane.SYMBOL2)) {
            val actions = keys(plane).map { it.action }
            assertFalse(actions.any { it is KeyAction.Input })
            assertTrue(KeyAction.Space in actions)
        }
    }

    @Test
    fun backspaceRepeatsAndEnterDoesNotRepeatOnEveryPlane() {
        for (plane in QwertyPlane.entries) {
            val keys = keys(plane)
            assertTrue(keys.single { it.action == KeyAction.Backspace }.repeatable)
            assertFalse(keys.single { it.action == KeyAction.Enter }.repeatable)
        }
    }

    @Test
    fun shiftCanBeUsedOnceOrLocked() {
        val letter = keys(QwertyPlane.ASCII).single { it.action == KeyAction.Input("m") }.action
        val once = ShiftState.OFF.toggle()
        assertEquals(KeyAction.Input("M"), once.applyTo(letter))
        assertEquals(once, once.after(KeyAction.Backspace))
        assertEquals(ShiftState.OFF, once.after(letter))
        val locked = once.toggle()
        assertEquals(ShiftState.LOCKED, locked.after(letter))
        assertEquals(KeyAction.Input("M"), locked.applyTo(letter))
        assertEquals(letter, locked.toggle().applyTo(letter))
    }

    @Test
    fun overlappingThumbsCommitInOrderAndIgnoreOldRelease() {
        val press = KeyPress()
        val letters = keys(QwertyPlane.KANA)
        val first = letters.single { it.action == KeyAction.Input("k") }
        val second = letters.single { it.action == KeyAction.Input("a") }
        assertEquals(null, press.start(4, first))
        assertEquals(first.action, press.finish())
        assertEquals(null, press.start(7, second))
        assertFalse(press.owns(4))
        assertTrue(press.owns(7))
        assertEquals(second.action, press.finish())
        assertEquals(null, press.finish())
    }

    @Test
    fun repeatedBackspaceEmitsOnPressWithNoExtraDeleteOnRelease() {
        val press = KeyPress()
        for (plane in QwertyPlane.entries) {
            val delete = keys(plane).single { it.action == KeyAction.Backspace }
            assertEquals(delete.action, press.start(0, delete))
            assertEquals(null, press.finish())
            assertFalse(press.owns(0))
        }
    }

    @Test
    fun cancelledSymbolIsDiscardedAndRepeatedTapsAreIndependent() {
        val press = KeyPress()
        for (plane in listOf(QwertyPlane.SYMBOL, QwertyPlane.SYMBOL2)) {
            for (key in keys(plane).filter { it.action is KeyAction.InsertSymbol }) {
                assertEquals(null, press.start(0, key))
                press.cancel()
                assertFalse(press.owns(0))
                assertEquals(null, press.finish())
                repeat(2) {
                    assertEquals(null, press.start(0, key))
                    assertEquals(key.action, press.finish())
                }
            }
        }
    }

    @Test
    fun digitsAndEditingKeysStayInPlaceAcrossPlanes() {
        for (plane in QwertyPlane.entries) {
            val rows = plane.decode(File("src/main/assets/layouts/${plane.id}.json").readText()).rows
            assertEquals(5, rows.size)
            assertEquals("1234567890".map { KeyAction.InsertSymbol(it.toString()) },
                rows.first().keys.map { it.action })
            val bottom = rows.last().keys
            assertEquals(KeyAction.CursorLeft, bottom[3].action)
            assertEquals(KeyAction.CursorRight, bottom[5].action)
            assertTrue(bottom[3].repeatable && bottom[5].repeatable)
            assertEquals(KeyAction.Enter, bottom.last().action)
            assertEquals(KeyAction.Backspace, rows[3].keys.last().action)
            val center = if (plane == QwertyPlane.KANA) KeyAction.Convert else KeyAction.Space
            assertEquals(center, bottom[4].action)
        }
    }

    @Test
    fun longVowelGoesThroughMozcWithoutSwitchingPlanes() {
        val key = keys(QwertyPlane.KANA).single { it.label == "ー" }
        assertEquals(KeyAction.Input("-"), key.action)
    }
}
