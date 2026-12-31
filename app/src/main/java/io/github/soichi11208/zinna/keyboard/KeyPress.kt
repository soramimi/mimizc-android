package io.github.soichi11208.zinna.keyboard

/** Only the newest finger is pending. Repeatable keys emit immediately and never on release. */
internal class KeyPress {
    private var pointerId: Int? = null
    var key: KeySpec? = null
        private set

    fun start(id: Int, spec: KeySpec): KeyAction? {
        pointerId = id
        key = spec
        return spec.action.takeIf { spec.repeatable }
    }

    fun owns(id: Int): Boolean = pointerId == id

    fun finish(): KeyAction? {
        val pending = key
        cancel()
        return pending?.takeUnless { it.repeatable }?.action
    }

    fun cancel() {
        pointerId = null
        key = null
    }
}
