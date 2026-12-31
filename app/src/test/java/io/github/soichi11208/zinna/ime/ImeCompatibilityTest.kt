package io.github.soichi11208.zinna.ime

import android.view.KeyEvent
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
        touch(id, MotionEvent.ACTION_DOWN)
        touch(id, MotionEvent.ACTION_UP)
    }

    private fun touch(id: String, action: Int) {
        val key = keyboard.layout!!.placeKeys(keyboard.width, keyboard.height, 0f).single { it.spec.id == id }
        val event = MotionEvent.obtain(0, 0, action, key.centerX, key.centerY, 0)
        keyboard.dispatchTouchEvent(event)
        event.recycle()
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

    @Test
    fun directInputInSpecializedEditors() {
        for (type in listOf(
            EditorInfo.TYPE_CLASS_TEXT or EditorInfo.TYPE_TEXT_VARIATION_URI,
            EditorInfo.TYPE_CLASS_TEXT or EditorInfo.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
            EditorInfo.TYPE_CLASS_NUMBER,
            EditorInfo.TYPE_CLASS_TEXT or EditorInfo.TYPE_TEXT_VARIATION_PASSWORD,
            EditorInfo.TYPE_CLASS_NUMBER or EditorInfo.TYPE_NUMBER_VARIATION_PASSWORD,
        )) {
            val editor = EditText(RuntimeEnvironment.getApplication())
            editor.inputType = type
            start(editor)
            tap("digit_3")
            if (type and EditorInfo.TYPE_MASK_CLASS == EditorInfo.TYPE_CLASS_NUMBER) {
                tap("digit_4")
                assertEquals("34", editor.text.toString())
            } else {
                tap("to_symbol")
                tap(if (type and EditorInfo.TYPE_MASK_VARIATION == EditorInfo.TYPE_TEXT_VARIATION_URI) "u002f" else "u0040")
                assertEquals(if (type and EditorInfo.TYPE_MASK_VARIATION == EditorInfo.TYPE_TEXT_VARIATION_URI) "3/" else "3@", editor.text.toString())
                tap("to_kana")
            }
            ime.onFinishInput()
        }
    }

    @Test
    fun passwordContextNeverReadsSurroundingText() {
        for (type in listOf(
            EditorInfo.TYPE_CLASS_TEXT or EditorInfo.TYPE_TEXT_VARIATION_PASSWORD,
            EditorInfo.TYPE_CLASS_TEXT or EditorInfo.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            EditorInfo.TYPE_CLASS_TEXT or EditorInfo.TYPE_TEXT_VARIATION_WEB_PASSWORD,
            EditorInfo.TYPE_CLASS_NUMBER or EditorInfo.TYPE_NUMBER_VARIATION_PASSWORD,
        )) {
            val context = editorContext(type or EditorInfo.TYPE_TEXT_FLAG_NO_SUGGESTIONS) { error("unexpected read") }
            assertEquals("PASSWORD", context.inputFieldType.name)
            assertEquals(false, context.hasPrecedingText())
        }
        assertEquals("sample", editorContext(EditorInfo.TYPE_CLASS_TEXT) { "sample" }.precedingText)
    }

    @Test
    fun enterDistinguishesSearchAndNewline() {
        val editor = EditText(RuntimeEnvironment.getApplication())
        editor.inputType = EditorInfo.TYPE_CLASS_TEXT or EditorInfo.TYPE_TEXT_FLAG_MULTI_LINE
        start(editor)
        tap("enter")
        assertEquals("\n", editor.text.toString())
        ime.onFinishInput()
        val search = EditText(RuntimeEnvironment.getApplication())
        search.setSingleLine()
        search.imeOptions = EditorInfo.IME_ACTION_SEARCH
        var action = -1
        search.setOnEditorActionListener { _, id, _ -> action = id; true }
        start(search)
        tap("enter")
        assertEquals(EditorInfo.IME_ACTION_SEARCH, action)
        assertEquals("", search.text.toString())
    }

    private fun render(state: MozcSession.State?) {
        org.robolectric.util.ReflectionHelpers.callInstanceMethod<Unit>(
            ime, "render",
            org.robolectric.util.ReflectionHelpers.ClassParameter.from(MozcSession.State::class.java, state),
        )
    }

    private fun showComposition() {
        render(MozcSession.State(
            preedit = "にほん", preeditCursor = 3,
            candidates = listOf(MozcSession.Candidate(9, "日本")), focusedCandidateIndex = 0,
        ))
    }

    private fun hasCandidate(): Boolean {
        val found = arrayListOf<View>()
        panel.findViewsWithText(found, "日本", View.FIND_VIEWS_WITH_TEXT)
        return found.isNotEmpty()
    }

    @Test
    fun lostResponseFinishesCompositionAndRemovesCandidates() {
        val editor = EditText(RuntimeEnvironment.getApplication())
        start(editor)
        showComposition()
        assertEquals("にほん", editor.text.toString())
        assertEquals(true, hasCandidate())
        render(null)
        assertEquals(false, hasCandidate())
        assertEquals(-1, android.view.inputmethod.BaseInputConnection.getComposingSpanStart(editor.text))
        tap("digit_5")
        assertEquals("にほん5", editor.text.toString())
    }

    @Test
    fun crossingEditorsClearsCompositionCandidatesAndHeldKey() {
        val first = EditText(RuntimeEnvironment.getApplication())
        start(first)
        showComposition()
        touch("digit_7", MotionEvent.ACTION_DOWN)
        ime.onFinishInputView(true)
        ime.onFinishInput()
        val second = EditText(RuntimeEnvironment.getApplication())
        start(second)
        touch("digit_7", MotionEvent.ACTION_UP)
        assertEquals(false, hasCandidate())
        assertEquals("", second.text.toString())
        assertEquals("にほん", first.text.toString())
    }

    @Test
    fun backspaceRemovesWholeCharactersAndPreservesNeighbours() {
        val editor = EditText(RuntimeEnvironment.getApplication())
        start(editor)
        for (unit in listOf("あ", "Ａ", "A", "𠮷", "😀", "か\u3099", "e\u0301", "✈️", "👍🏽", "🇯🇵", "👩‍💻")) {
            editor.setText("前${unit}後")
            editor.setSelection(1 + unit.length)
            tap("backspace")
            assertEquals("after deleting $unit", "前後", editor.text.toString())
        }
        // A joiner in ordinary text must not cause the previous letter to disappear.
        editor.setText("x\u200Dy")
        editor.setSelection(3)
        tap("backspace")
        assertEquals("x\u200D", editor.text.toString())

        editor.setText("前😀い後")
        editor.setSelection(1, 4)
        tap("backspace")
        assertEquals("前後", editor.text.toString())
    }

    @Test
    fun passwordBackspacePreservesSurrogatePairs() {
        val editor = EditText(RuntimeEnvironment.getApplication())
        editor.inputType = EditorInfo.TYPE_CLASS_TEXT or EditorInfo.TYPE_TEXT_VARIATION_PASSWORD
        start(editor)
        editor.setText("a😀")
        editor.setSelection(3)
        tap("backspace")
        assertEquals("a", editor.text.toString())
    }

    @Test
    @Config(sdk = [35], qualifiers = "w844dp-h390dp-land-night-xhdpi")
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun landscapeNightPanelDrawsAndExposesMode() {
        start(EditText(RuntimeEnvironment.getApplication()))
        val metrics = ime.resources.displayMetrics
        assertEquals(2f, metrics.density, 0.01f)
        val width = 844 * 2
        val height = 390 * 2
        panel.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.AT_MOST))
        panel.layout(0, 0, width, panel.measuredHeight)
        assertEquals(true, panel.height in 1..(height * 0.6).toInt())
        val bitmap = android.graphics.Bitmap.createBitmap(width, panel.height, android.graphics.Bitmap.Config.ARGB_8888)
        panel.draw(android.graphics.Canvas(bitmap))
        val keys = keyboard.layout!!.placeKeys(width, keyboard.height, 0f)
        val enter = keys.single { it.spec.action == io.github.soichi11208.zinna.keyboard.KeyAction.Enter }
        val pixel = bitmap.getPixel((enter.left + 20).toInt(), keyboard.top + enter.centerY.toInt())
        assertEquals(keyboard.theme.actionColor, pixel)
        val modes = arrayListOf<View>()
        panel.findViewsWithText(modes, "かな", View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION)
        assertEquals(1, modes.size)
    }

    @Test
    fun physicalLetterIsPassedThroughToEditor() {
        val editor = EditText(RuntimeEnvironment.getApplication())
        start(editor)
        for (action in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
            val key = KeyEvent(action, KeyEvent.KEYCODE_A)
            val consumed = if (action == KeyEvent.ACTION_DOWN) ime.onKeyDown(key.keyCode, key)
                else ime.onKeyUp(key.keyCode, key)
            assertEquals(false, consumed)
            editor.dispatchKeyEvent(key)
        }
        assertEquals("a", editor.text.toString())
    }
}
