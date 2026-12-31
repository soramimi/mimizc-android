package io.github.soichi11208.zinna.keyboard

import kotlinx.serialization.json.Json

/** Only these bundled planes may be displayed, regardless of restored preferences. */
enum class QwertyPlane(val id: String, val style: InputStyle) {
    KANA("qwerty_kana", InputStyle.QWERTY_HIRAGANA),
    ASCII("qwerty_ascii", InputStyle.QWERTY_HALFWIDTH_ASCII),
    SYMBOL("qwerty_symbol", InputStyle.QWERTY_HALFWIDTH_ASCII),
    SYMBOL2("qwerty_symbol2", InputStyle.QWERTY_HALFWIDTH_ASCII);

    internal fun decode(text: String): KeyboardLayout {
        val layout = json.decodeFromString<KeyboardLayout>(text)
        require(layout.id == id && layout.inputStyle == style)
        require(layout.rows.isNotEmpty() && layout.rows.all { row ->
            row.keys.isNotEmpty() && row.keys.none { it.hasFlicks }
        })
        return layout
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }
        fun fromId(id: String): QwertyPlane? = entries.firstOrNull { it.id == id }
    }
}
