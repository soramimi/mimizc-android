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

    fun applyTo(action: KeyAction): KeyAction =
        if (this != OFF && action is KeyAction.Input) KeyAction.Input(action.text.uppercase())
        else action

    fun labelFor(key: KeySpec): String = when {
        this == OFF -> key.label
        key.action == KeyAction.Shift -> if (this == ONCE) "⬆" else "⇪"
        key.action is KeyAction.Input -> key.label.uppercase()
        else -> key.label
    }
}
