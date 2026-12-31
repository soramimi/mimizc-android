package io.github.soichi11208.zinna.keyboard

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyPlacementTest {
    @Test
    fun everyBundledKeyIsReachableAndInsideTheViewWithoutOverlap() {
        for (plane in QwertyPlane.entries) {
            val layout = plane.decode(File("src/main/assets/layouts/${plane.id}.json").readText())
            for ((width, height, gap) in listOf(
                Triple(1080, 672, 6f), Triple(1920, 360, 4f),
                Triple(1600, 800, 0f), Triple(241, 187, 8f),
            )) {
                val placed = layout.placeKeys(width, height, gap)
                assertEquals(layout.rows.flatMap { it.keys }, placed.map { it.spec })
                for ((index, key) in placed.withIndex()) {
                    val name = "${plane.id}/${key.spec.id} at ${width}x$height"
                    assertTrue(name, key.left >= 0 && key.top >= 0 && key.right <= width && key.bottom <= height)
                    assertTrue(name, key.left < key.right && key.top < key.bottom)
                    assertSame(name, key.spec, placed.hitTest(key.centerX, key.centerY))
                    for (other in placed.take(index)) {
                        assertFalse("$name overlaps ${other.spec.id}",
                            key.left < other.right && key.right > other.left &&
                                key.top < other.bottom && key.bottom > other.top)
                    }
                }
            }
        }
    }

    private val a = KeySpec("a", "A", KeyAction.Input("a"))
    private val b = KeySpec("b", "B", KeyAction.Input("b"), weight = 2f)
    private val layout = KeyboardLayout("test", "test", InputStyle.QWERTY_HALFWIDTH_ASCII, listOf(
        KeyRow(listOf(a, b), padStart = 0.5f, padEnd = 0.5f),
        KeyRow(listOf(KeySpec("next", "→", KeyAction.CursorRight)), weight = 2f),
    ))

    @Test
    fun offsetsRelativeDimensionsAndExclusiveEdges() {
        val keys = layout.placeKeys(400, 300, 0f)
        assertEquals(PlacedKey(a, 50f, 0f, 150f, 100f), keys[0])
        assertEquals(PlacedKey(b, 150f, 0f, 350f, 100f), keys[1])
        assertNull(keys.hitTest(49f, 50f))
        assertSame(a, keys.hitTest(50f, 0f))
        assertSame(b, keys.hitTest(150f, 0f))
        assertNull(keys.hitTest(350f, 0f))
        assertEquals(KeyAction.CursorRight, keys.hitTest(50f, 100f)?.action)
        assertNull(keys.hitTest(400f, 100f))
        assertNull(keys.hitTest(50f, 300f))
    }

    @Test
    fun gapsAreInactiveEvenAcrossRows() {
        val keys = layout.placeKeys(400, 300, 2f)
        assertNull(keys.hitTest(150f, 50f))
        assertNull(keys.hitTest(100f, 99f))
        assertNull(keys.hitTest(100f, 101f))
        assertTrue(layout.placeKeys(0, 10, 2f).isEmpty())
        assertTrue(layout.placeKeys(10, 0, 2f).isEmpty())
    }

    @Test
    fun movingAKeyMovesItsActionWithoutUsingItsLabel() {
        val moved = layout.copy(rows = listOf(KeyRow(listOf(b.copy(label = a.label), a))))
        val keys = moved.placeKeys(300, 100, 2f)
        val press = KeyPress()
        assertNull(press.start(0, keys.hitTest(150f, 50f)!!))
        assertEquals(b.action, press.finish())
        assertEquals(a.action, keys.hitTest(250f, 50f)?.action)
    }
}
