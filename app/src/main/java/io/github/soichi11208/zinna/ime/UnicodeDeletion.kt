package io.github.soichi11208.zinna.ime

import android.icu.text.BreakIterator
import android.view.inputmethod.InputConnection

/** Never retrieve surrounding password text or delete half of a UTF-16 pair. */
internal fun InputConnection.deletePreviousCharacter(password: Boolean) {
    val before = if (password) null else getTextBeforeCursor(128, 0)?.toString()
    val count = if (before.isNullOrEmpty() || before.last().isHighSurrogate()) 1
        else previousClusterSize(before)
    deleteSurroundingTextInCodePoints(count, 0)
}

private fun previousClusterSize(text: String): Int {
    val iterator = BreakIterator.getCharacterInstance()
    iterator.setText(text)
    var start = iterator.preceding(text.length)
    // Older Android ICU versions can split modifiers and joined emoji into separate clusters.
    while (start > 0) {
        val first = text.codePointAt(start)
        val previous = text.codePointBefore(start)
        val emojiBase = previous in 0x1F000..0x1FAFF || previous in 0x2600..0x27FF || previous == 0xFE0F
        if (first in 0x1F3FB..0x1F3FF && emojiBase ||
            previous == 0x200D || first == 0x200D) {
            start = iterator.preceding(start)
        } else break
    }
    if (start < 0 || text[start].isLowSurrogate()) return 1
    return text.codePointCount(start, text.length)
}
