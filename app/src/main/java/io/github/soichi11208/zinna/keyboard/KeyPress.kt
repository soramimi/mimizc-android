package io.github.soichi11208.zinna.keyboard

/** Only the newest finger is pending. Repeatable keys emit immediately and never on release. */
internal class KeyPress {
    var pointerId: Int? = null
        private set
    var key: KeySpec? = null
        private set

    fun start(id: Int, spec: KeySpec): KeyOutput? {
        pointerId = id
        key = spec
        return spec.center.takeIf { spec.repeatable }
    }

    fun finish(): KeyOutput? {
        val pending = key
        cancel()
        return pending?.takeUnless { it.repeatable }?.center
    }

    fun cancel() {
        pointerId = null
        key = null
    }
}
