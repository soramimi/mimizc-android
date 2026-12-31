package io.github.soichi11208.zinna.keyboard

import kotlinx.serialization.json.Json

/** Only these bundled planes may be displayed, regardless of restored preferences. */
enum class QwertyPlane(val id: String, val style: InputStyle) {
    KANA("qwerty_kana", InputStyle.QWERTY_HIRAGANA),
    ASCII("qwerty_ascii", InputStyle.QWERTY_HALFWIDTH_ASCII),
    SYMBOL("qwerty_symbol", InputStyle.QWERTY_HALFWIDTH_ASCII),
    SYMBOL2("qwerty_symbol2", InputStyle.QWERTY_HALFWIDTH_ASCII);

    internal fun decode(text: String): KeyboardLayout {
        val layout = Json.decodeFromString<KeyboardLayout>(text)
        require(layout.id == id && layout.inputStyle == style)
        val ids = mutableSetOf<String>()
        require(layout.label.isNotBlank() && layout.rows.isNotEmpty())
        for (row in layout.rows) {
            require(row.keys.isNotEmpty() && row.weight.isFinite() && row.weight > 0f)
            require(row.padStart >= 0f && row.padEnd >= 0f && row.totalWeight.isFinite())
            for (key in row.keys) {
                require(key.id.isNotBlank() && ids.add(key.id)) { "Invalid or duplicate key ID in $id: ${key.id}" }
                require(key.label.isNotBlank() && key.weight.isFinite() && key.weight > 0f) { "Invalid key: ${key.id}" }
                when (val action = key.action) {
                    is KeyAction.Input -> require(action.text.isNotEmpty())
                    is KeyAction.InsertSymbol -> require(action.text.isNotEmpty())
                    KeyAction.Shift -> require(this == ASCII && !key.repeatable)
                    is KeyAction.SwitchLayout -> require(!key.repeatable)
                    else -> Unit
                }
            }
        }
        val destinations = layout.rows.flatMap { it.keys }.mapNotNull {
            (it.action as? KeyAction.SwitchLayout)?.layoutId
        }
        require(destinations.all { fromId(it) != null })
        // Both symbol pages must offer a direct return to Latin; Latin leads back to kana.
        val returnTo = if (this == ASCII) KANA else ASCII
        require(returnTo.id in destinations)
        return layout
    }

    companion object {
        fun fromId(id: String): QwertyPlane? = entries.firstOrNull { it.id == id }
    }
}
