package io.github.soichi11208.zinna.keyboard

/** Only these bundled planes may be displayed, regardless of restored preferences. */
enum class QwertyPlane(val id: String, val style: InputStyle) {
    KANA("qwerty_kana", InputStyle.QWERTY_HIRAGANA),
    ASCII("qwerty_ascii", InputStyle.QWERTY_HALFWIDTH_ASCII),
    SYMBOL("qwerty_symbol", InputStyle.QWERTY_HALFWIDTH_ASCII),
    SYMBOL2("qwerty_symbol2", InputStyle.QWERTY_HALFWIDTH_ASCII);

    companion object {
        fun fromId(id: String): QwertyPlane? = entries.firstOrNull { it.id == id }
    }
}
