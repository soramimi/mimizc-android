package io.github.soichi11208.zinna.keyboard

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import io.github.soichi11208.zinna.theme.KeyboardTheme

class QwertyKeyboardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    fun interface OnKeyActionListener {
        fun onKeyAction(action: KeyAction)
    }

    var listener: OnKeyActionListener? = null

    var theme: KeyboardTheme = KeyboardTheme.Default
        set(value) {
            field = value
            applyTheme()
            refreshPlacement()
            requestLayout()
            invalidate()
        }

    private var shift = ShiftState.OFF
    private var composing = false
    private var enterLabel: String? = null

    fun showEditorState(active: Boolean, enter: String?) {
        if (composing == active && enterLabel == enter) return
        composing = active
        enterLabel = enter
        invalidate()
    }

    var layout: KeyboardLayout? = null
        set(value) {
            field = value
            // A same-size plane switch does not trigger onSizeChanged.
            shift = ShiftState.OFF
            press.cancel()
            cancelRepeat()
            refreshPlacement()
            requestLayout()
            invalidate()
        }

    private var placedKeys: List<PlacedKey> = emptyList()
    private val press = KeyPress()

    private val keyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val keyPressedPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val actionPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val modifierPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var labelSizePx = 0f
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }

    private val handler = Handler(Looper.getMainLooper())
    private var repeatRunnable: Runnable? = null

    init {
        isFocusable = false
        isClickable = true
        applyTheme()
    }

    private fun applyTheme() {
        keyPaint.color = theme.keyColor
        keyPressedPaint.color = theme.keyPressedColor
        modifierPaint.color = theme.modifierKeyColor
        keyPaint.alpha = theme.keyOpacity
        modifierPaint.alpha = theme.keyOpacity
        actionPaint.color = theme.actionColor
        labelPaint.color = theme.labelColor
        labelSizePx = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP, theme.labelSizeSp, resources.displayMetrics,
        )
        // The parent paints the panel — a colour, or the user's background image. Painting it here
        // too would cover that image with an opaque rectangle.
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val config = resources.configuration
        val size = KeyboardSize.forWindow(
            config.screenWidthDp, config.screenHeightDp, layout?.rows?.size ?: 5, theme.keyHeightDp,
        )
        val height = (size.keysDp * resources.displayMetrics.density).toInt()
        setMeasuredDimension(width, resolveSize(height, heightMeasureSpec))
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        refreshPlacement()
    }

    private fun refreshPlacement() {
        val gapPx = theme.keyGapDp * resources.displayMetrics.density
        placedKeys = layout?.placeKeys(width, height, gapPx).orEmpty()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val radius = theme.keyCornerRadiusDp * resources.displayMetrics.density

        for (placed in placedKeys) {
            val key = placed.spec
            val activeShift = key.action == KeyAction.Shift && shift != ShiftState.OFF
            val paint = when {
                press.key === key -> keyPressedPaint
                activeShift || key.style == KeyStyle.ACTION -> actionPaint
                key.style == KeyStyle.MODIFIER -> modifierPaint
                else -> keyPaint
            }
            labelPaint.color = if (paint === actionPaint) theme.actionLabelColor else theme.labelColor
            canvas.drawRoundRect(placed.left, placed.top, placed.right, placed.bottom, radius, radius, paint)
            val label = when (key.action) {
                KeyAction.Enter -> enterLabel ?: key.label
                KeyAction.Convert -> if (composing) "変換" else key.label
                else -> shift.labelFor(key)
            }
            val usableWidth = (placed.right - placed.left) * 0.88f
            labelPaint.textSize = minOf(labelSizePx, (placed.bottom - placed.top) * 0.62f)
            val measured = labelPaint.measureText(label)
            if (measured > usableWidth) labelPaint.textSize *= usableWidth / measured
            val baseline = placed.centerY - (labelPaint.descent() + labelPaint.ascent()) / 2f
            canvas.drawText(label, placed.centerX, baseline, labelPaint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val index = event.actionIndex
                onPointerDown(event.getPointerId(index), event.getX(index), event.getY(index))
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val index = event.actionIndex
                if (press.owns(event.getPointerId(index))) {
                    cancelRepeat()
                    press.finish()?.let(::emit)
                    invalidate()
                }
            }

            // Sliding keeps the original key until release or cancellation.
            MotionEvent.ACTION_MOVE -> Unit

            MotionEvent.ACTION_CANCEL -> {
                cancelRepeat()
                press.cancel()
                invalidate()
            }
        }
        return true
    }

    private fun onPointerDown(pointerId: Int, x: Float, y: Float) {
        val before = placedKeys
        val hit = before.hitTest(x, y) ?: return
        // Overlapping thumbs commit in press order. The previous key may switch planes.
        cancelRepeat()
        press.finish()?.let(::emit)
        invalidate()
        val key = if (before === placedKeys) hit else {
            placedKeys.hitTest(x, y) ?: return
        }
        if (theme.hapticFeedback) performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
        press.start(pointerId, key)?.let {
            emit(it)
            if (press.key === key) scheduleRepeat(key)
        }
    }

    private fun emit(action: KeyAction) {
        if (action is KeyAction.Shift) {
            // Tap cycles off → once → locked, the way every phone keyboard does it. Consumed here:
            // the service has nothing to do with it and never sees the key.
            shift = shift.toggle()
            invalidate()
            return
        }
        listener?.onKeyAction(shift.applyTo(action))
        val next = shift.after(action)
        if (shift != next) {
            shift = next
            invalidate()
        }
    }

    private fun scheduleRepeat(key: KeySpec) {
        val runnable = object : Runnable {
            override fun run() {
                emit(key.action)
                if (theme.hapticFeedback) {
                    performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                }
                if (repeatRunnable === this) handler.postDelayed(this, REPEAT_INTERVAL_MS)
            }
        }
        repeatRunnable = runnable
        handler.postDelayed(runnable, REPEAT_DELAY_MS)
    }

    private fun cancelRepeat() {
        repeatRunnable?.let { handler.removeCallbacks(it) }
        repeatRunnable = null
    }

    fun resetInput() {
        press.cancel()
        cancelRepeat()
        shift = ShiftState.OFF
        invalidate()
    }

    override fun onDetachedFromWindow() {
        press.cancel()
        cancelRepeat()
        super.onDetachedFromWindow()
    }

    companion object {
        /** How long the key must be held before it starts repeating. */
        private const val REPEAT_DELAY_MS = 400L

        /**
         * Gap between repeats. Explicit rather than ViewConfiguration.getKeyRepeatDelay(), which
         * despite the name is the initial delay and reads far too short to use as an interval.
         *
         * Slightly slower than a hardware key repeat on purpose: every repeat on a live composition
         * costs a full mozc prediction on this thread, and typing correction made those noticeably
         * more expensive.
         */
        private const val REPEAT_INTERVAL_MS = 70L
    }
}
