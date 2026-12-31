package io.github.soichi11208.zinna.keyboard

import org.junit.Assert.assertEquals
import org.junit.Test
import org.mozc.android.inputmethod.japanese.protobuf.ProtoCommands.CompositionMode
import java.io.File

/** Every bundled layout must deserialize and be internally consistent. */
class LayoutParseTest {

    private val directory = File("src/main/assets/layouts")

    private fun layouts() = QwertyPlane.entries.map { plane ->
        plane.id to plane.decode(File(directory, "${plane.id}.json").readText())
    }

    @Test
    fun onlyQwertyAssetsAreBundled() {
        assertEquals(QwertyPlane.entries.map { "${it.id}.json" }.toSet(), directory.list()!!.toSet())
    }

    @Test
    fun qwertyRowsAreTheSameWidth() {
        for ((name, layout) in layouts()) {
            val widths = layout.rows.map { it.totalWeight }
            for (w in widths) {
                assertEquals("$name rows must align: $widths", widths[0], w, 0.001f)
            }
        }
    }

    /** Shift only belongs where mozc's table actually composes upper case. */
    @Test
    fun shiftOnlyOnLatinPlanes() {
        for ((name, layout) in layouts()) {
            val hasShift = layout.rows.any { row ->
                row.keys.any { it.center.action is KeyAction.Shift }
            }
            if (hasShift) {
                assertEquals(
                    "$name has shift but is not a latin plane",
                    CompositionMode.HALF_ASCII,
                    layout.inputStyle.mozcCompositionMode,
                )
            }
        }
    }
}
