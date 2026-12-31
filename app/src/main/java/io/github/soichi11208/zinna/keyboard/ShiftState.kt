package io.github.soichi11208.zinna.keyboard

/** Shift affects letter input only. A plane change resets the state in the view. */
internal enum class ShiftState {
    OFF, ONCE, LOCKED;

    fun toggle(): ShiftState = when (this) {
        OFF -> ONCE
        ONCE -> LOCKED
        LOCKED -> OFF
    }

    fun after(action: KeyAction): ShiftState =
        if (this == ONCE && action is KeyAction.Input) OFF else this

    fun applyTo(output: KeyOutput): KeyOutput {
        val action = output.action
        if (this == OFF || action !is KeyAction.Input) return output
        val upper = action.text.uppercase()
        if (upper == action.text) return output
        return output.copy(label = upper, action = KeyAction.Input(upper))
    }
}
