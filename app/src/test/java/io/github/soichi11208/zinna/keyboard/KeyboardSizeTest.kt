package io.github.soichi11208.zinna.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyboardSizeTest {
    @Test
    fun landscapeAndShortWindowsLeaveRoomForTheEditor() {
        for ((w, h) in listOf(320 to 568, 390 to 844, 844 to 390, 800 to 1280, 1024 to 600)) {
            for (scale in listOf(0.7f, 1.06f, 1.5f)) {
                val size = KeyboardSize.forWindow(w, h, 5, 56f * scale)
                assertTrue(size.keysDp > 0)
                val limit = if (w > h) 0.60f else 0.46f
                assertTrue(size.keysDp + size.stripDp <= h * limit + 0.001f)
            }
        }
    }

    @Test
    fun respectsHeightPreferenceBeforeReachingTheCap() {
        val portrait = KeyboardSize.forWindow(400, 900, 5, 50f)
        assertEquals(250f, portrait.keysDp, 0.01f)
        assertEquals(44f, portrait.stripDp, 0.01f)
        val landscape = KeyboardSize.forWindow(900, 400, 5, 50f)
        assertEquals(36f, landscape.stripDp, 0.01f)
        assertTrue(landscape.keysDp < portrait.keysDp)
    }
}
