package io.github.soichi11208.zinna.ime

import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import io.github.soichi11208.zinna.keyboard.QwertyKeyboardView
import io.github.soichi11208.zinna.keyboard.QwertyPlane
import io.github.soichi11208.zinna.keyboard.placeKeys
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Android framework simulation. The host JVM does not load the Android Mozc JNI library. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [24, 35], qualifiers = "w390dp-h844dp-mdpi")
class ImeCompatibilityTest {
    private val controller = Robolectric.buildService(ZinnaImeService::class.java).create()
    private val ime = controller.get()
    private val panel = ime.onCreateInputView() as ViewGroup
    private val keyboard = panel.getChildAt(1) as QwertyKeyboardView
    private val input = ime.onCreateInputMethodInterface()

    @After
    fun close() {
        controller.destroy()
    }

    private fun start(editor: EditText) {
        val info = EditorInfo()
        input.startInput(editor.onCreateInputConnection(info)!!, info)
        ime.onStartInputView(info, false)
        val width = View.MeasureSpec.makeMeasureSpec(390, View.MeasureSpec.EXACTLY)
        panel.measure(width, View.MeasureSpec.makeMeasureSpec(844, View.MeasureSpec.AT_MOST))
        panel.layout(0, 0, panel.measuredWidth, panel.measuredHeight)
    }

    private fun tap(id: String) {
        val key = keyboard.layout!!.placeKeys(keyboard.width, keyboard.height, 0f).single { it.spec.id == id }
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(0, 0, action, key.centerX, key.centerY, 0)
            keyboard.dispatchTouchEvent(event)
            event.recycle()
        }
    }

    @Test
    fun switchesPlanesAndCommitsToTheCurrentEditorOnly() {
        val first = EditText(RuntimeEnvironment.getApplication())
        val second = EditText(RuntimeEnvironment.getApplication())
        start(first)
        assertEquals(QwertyPlane.KANA.id, keyboard.layout!!.id)
        tap("to_ascii")
        tap("to_symbol")
        tap("to_symbol2")
        tap("digit_1")
        ime.onFinishInput()
        start(second)
        tap("digit_2")
        assertEquals("1", first.text.toString())
        assertEquals("2", second.text.toString())
    }
}
