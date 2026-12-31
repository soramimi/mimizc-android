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
                val key = keys.single { it.faceLabel == letter.toString() }
                assertEquals(KeyAction.Input(letter.toString()), key.center.action)
            }
            assertEquals(plane == QwertyPlane.ASCII, keys.any { it.center.action == KeyAction.Shift })
            assertEquals(plane == QwertyPlane.KANA, keys.any { it.center.action == KeyAction.Convert })
        }
    }

    @Test
    fun symbolKeysInsertVerbatimIncludingAllDigits() {
        val digits = keys(QwertyPlane.SYMBOL).take(10).map { it.center.action }
        assertEquals("1234567890".map { KeyAction.InsertSymbol(it.toString()) }, digits)
        for (plane in listOf(QwertyPlane.SYMBOL, QwertyPlane.SYMBOL2)) {
            val actions = keys(plane).map { it.center.action }
            assertFalse(actions.any { it is KeyAction.Input })
            assertTrue(KeyAction.Space in actions)
        }
    }

    @Test
    fun backspaceRepeatsAndEnterDoesNotRepeatOnEveryPlane() {
        for (plane in QwertyPlane.entries) {
            val keys = keys(plane)
            assertTrue(keys.single { it.center.action == KeyAction.Backspace }.repeatable)
            assertFalse(keys.single { it.center.action == KeyAction.Enter }.repeatable)
        }
    }

    @Test
    fun shiftCanBeUsedOnceOrLocked() {
        val letter = keys(QwertyPlane.ASCII).single { it.faceLabel == "m" }.center
        val once = ShiftState.OFF.toggle()
        assertEquals(KeyAction.Input("M"), once.applyTo(letter).action)
        assertEquals(once, once.after(KeyAction.Backspace))
        assertEquals(ShiftState.OFF, once.after(letter.action))
        val locked = once.toggle()
        assertEquals(ShiftState.LOCKED, locked.after(letter.action))
        assertEquals(KeyAction.Input("M"), locked.applyTo(letter).action)
        assertEquals(letter, locked.toggle().applyTo(letter))
    }

    @Test
    fun overlappingThumbsCommitInOrderAndIgnoreOldRelease() {
        val press = KeyPress()
        val letters = keys(QwertyPlane.KANA)
        val first = letters.single { it.faceLabel == "k" }
        val second = letters.single { it.faceLabel == "a" }
        assertEquals(null, press.start(4, first))
        assertEquals(first.center, press.finish())
        assertEquals(null, press.start(7, second))
        assertFalse(press.owns(4))
        assertTrue(press.owns(7))
        assertEquals(second.center, press.finish())
        assertEquals(null, press.finish())
    }

    @Test
    fun repeatedBackspaceEmitsOnPressWithNoExtraDeleteOnRelease() {
        val press = KeyPress()
        for (plane in QwertyPlane.entries) {
            val delete = keys(plane).single { it.center.action == KeyAction.Backspace }
            assertEquals(delete.center, press.start(0, delete))
            assertEquals(null, press.finish())
            assertFalse(press.owns(0))
        }
    }

    @Test
    fun cancelledSymbolIsDiscardedAndRepeatedTapsAreIndependent() {
        val press = KeyPress()
        for (plane in listOf(QwertyPlane.SYMBOL, QwertyPlane.SYMBOL2)) {
            for (key in keys(plane).filter { it.center.action is KeyAction.InsertSymbol }) {
                assertEquals(null, press.start(0, key))
                press.cancel()
                assertFalse(press.owns(0))
                assertEquals(null, press.finish())
                repeat(2) {
                    assertEquals(null, press.start(0, key))
                    assertEquals(key.center, press.finish())
                }
            }
        }
    }
}
