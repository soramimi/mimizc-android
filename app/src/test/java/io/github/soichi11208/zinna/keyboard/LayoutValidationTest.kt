package io.github.soichi11208.zinna.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class LayoutValidationTest {
    private val letter = """{"id":"a","label":"A","action":{"type":"input","text":"a"}}"""
    private val back = """{"id":"back","label":"かな","action":{"type":"layout","layoutId":"qwerty_kana"}}"""

    private fun decode(key: String, row: String = "") = QwertyPlane.ASCII.decode(
        """{"id":"qwerty_ascii","label":"ABC","inputStyle":"QWERTY_HALFWIDTH_ASCII",
           "rows":[{$row"keys":[$key,$back]}]}"""
    )

    @Test
    fun rejectsMissingDataDuplicateIdsAndInvalidActions() {
        decode(letter)
        for (bad in listOf(
            letter.replace("\"a\"", "\"back\""),
            letter.replace("\"id\":\"a\",", ""),
            letter.replace("\"A\"", "\"\""),
            letter.replace("\"a\"", "\"\""),
            letter.replace("\"text\":\"a\"", "\"text\":\"\""),
            letter.replace("input", "unknown"),
            """{"id":"a","label":"A"}""",
        )) {
            assertThrows(bad, IllegalArgumentException::class.java) { decode(bad) }
        }
    }

    @Test
    fun rejectsNonPositiveWeightsAndNegativePadding() {
        for (weight in listOf("0", "-0.1", "1e99")) {
            val field = "\"weight\":$weight,"
            assertThrows(IllegalArgumentException::class.java) { decode(letter, field) }
            assertThrows(IllegalArgumentException::class.java) { decode(letter.replaceFirst("{", "{$field")) }
        }
        for (pad in listOf("padStart", "padEnd")) {
            assertThrows(IllegalArgumentException::class.java) { decode(letter, "\"$pad\":-1,") }
        }
    }

    @Test
    fun shiftChangesLetterCaseIndependentlyOfItsFace() {
        val key = decode(letter).rows.single().keys.first().copy(label = "別")
        assertEquals("別", ShiftState.ONCE.labelFor(key))
        assertEquals(KeyAction.Input("A"), ShiftState.ONCE.applyTo(key.action))
        val symbol = key.copy(label = "π", action = KeyAction.InsertSymbol("π"))
        assertEquals("π", ShiftState.LOCKED.labelFor(symbol))
        assertEquals(symbol.action, ShiftState.LOCKED.applyTo(symbol.action))
    }
}
