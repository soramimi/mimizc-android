package io.github.soichi11208.zinna.keyboard

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.mozc.android.inputmethod.japanese.protobuf.ProtoCommands.CompositionMode
import org.mozc.android.inputmethod.japanese.protobuf.ProtoCommands.Request.SpecialRomanjiTable

/** Bundled JSON specifies placement, labels and actions independently. */
@Serializable
data class KeyboardLayout(
    val id: String,
    val label: String,
    /** Which mozc romanji table this layout feeds. See [InputStyle]. */
    val inputStyle: InputStyle,
    val rows: List<KeyRow>,
)

@Serializable
data class KeyRow(
    val keys: List<KeySpec>,
    /** Row height relative to the other rows. */
    val weight: Float = 1f,
    /**
     * Empty space at the ends, in the same units as [KeySpec.weight].
     *
     * A row is stretched to the full width on its own, so a nine-key home row would otherwise come
     * out wider than the ten-key row above it and the columns would not line up. On a qwerty
     * surface that misalignment is not just untidy — the keys stop being where the thumb has
     * learned they are.
     */
    val padStart: Float = 0f,
    val padEnd: Float = 0f,
) {
    /** Total horizontal weight including the padding, which is what the row is divided into. */
    val totalWeight: Float
        get() = padStart + padEnd + keys.sumOf { it.weight.toDouble() }.toFloat()
}

@Serializable
data class KeySpec(
    /** Stable within a plane. Moving a key or changing its face leaves its ID intact. */
    val id: String,
    val label: String,
    val action: KeyAction,
    /** Relative width, in the same units as the end pads. */
    val weight: Float = 1f,
    val repeatable: Boolean = false,
    val style: KeyStyle = KeyStyle.CHARACTER,
)

@Serializable
sealed interface KeyAction {
    /** Feed [text] to mozc as a key event. The usual case for character keys. */
    @Serializable
    @SerialName("input")
    data class Input(val text: String) : KeyAction

    /** Commit a symbol verbatim after finishing any composition. */
    @Serializable
    @SerialName("symbol")
    data class InsertSymbol(val text: String) : KeyAction

    /** Request undo from the editor. */
    @Serializable
    @SerialName("undo")
    data object Undo : KeyAction

    @Serializable
    @SerialName("backspace")
    data object Backspace : KeyAction

    @Serializable
    @SerialName("enter")
    data object Enter : KeyAction

    @Serializable
    @SerialName("cursor_left")
    data object CursorLeft : KeyAction

    @Serializable
    @SerialName("cursor_right")
    data object CursorRight : KeyAction

    @Serializable
    @SerialName("space")
    data object Space : KeyAction

    /** Convert the current composition, or insert a Japanese space when idle. */
    @Serializable
    @SerialName("convert")
    data object Convert : KeyAction

    /** Switch to another layout by id, e.g. from kana to the alphabet plane. */
    @Serializable
    @SerialName("layout")
    data class SwitchLayout(val layoutId: String) : KeyAction

    /**
     * Shift, for the qwerty planes. Tap for one capital, tap again to lock, again to release.
     *
     * Handled inside [QwertyKeyboardView] rather than by the service, because the state is mostly a
     * drawing concern: every letter key has to re-label itself. The view applies the case to the
     * text on its way out, so nothing downstream needs to know shift exists.
     *
     * Deliberately absent from the kana qwerty layout. mozc's romaji table only composes lowercase
     * — feeding it "KA" yields a literal "KA" rather than か — so a shift key there would look like
     * it broke kana input.
     */
    @Serializable
    @SerialName("shift")
    data object Shift : KeyAction
}

enum class KeyStyle { CHARACTER, MODIFIER, ACTION }

enum class InputStyle(
    val mozcTable: SpecialRomanjiTable,
    val mozcCompositionMode: CompositionMode,
    /**
     * Which space to type, both in Mozc and in the client's unconsumed-key fallback.
     *
     * Japanese layouts use 全角 and other layouts use 半角. Configuring Mozc as well ensures
     * the same width when the engine inserts the space itself.
     */
    val fullWidthSpace: Boolean,
) {
    QWERTY_HIRAGANA(SpecialRomanjiTable.QWERTY_MOBILE_TO_HIRAGANA, CompositionMode.HIRAGANA, fullWidthSpace = true),
    QWERTY_HALFWIDTH_ASCII(SpecialRomanjiTable.QWERTY_MOBILE_TO_HALFWIDTHASCII, CompositionMode.HALF_ASCII, fullWidthSpace = false),
}
