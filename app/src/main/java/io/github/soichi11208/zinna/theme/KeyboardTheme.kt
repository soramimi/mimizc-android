package io.github.soichi11208.zinna.theme

import android.graphics.Color

data class KeyboardTheme(
    val backgroundColor: Int,
    val keyColor: Int,
    val actionColor: Int,
    val actionLabelColor: Int,
    val keyPressedColor: Int,
    val modifierKeyColor: Int,
    val labelColor: Int,
    val candidateBackgroundColor: Int,
    val candidateTextColor: Int,
    val keyHeightDp: Float = 56f,
    val keyGapDp: Float = 1.75f,
    val keyCornerRadiusDp: Float = 7f,
    val labelSizeSp: Float = 18f,
    val keyOpacity: Int = 255,
    val hapticFeedback: Boolean = true,
) {
    /**
     * True-black variant for OLED panels, where a black pixel is an unlit pixel.
     *
     * Only the large flat areas go to black — key press feedback and labels keep the source
     * theme's colours, since blacking those out would just make the keyboard unreadable.
     */
    fun asPureBlack(): KeyboardTheme = copy(
        backgroundColor = Color.BLACK,
        candidateBackgroundColor = Color.BLACK,
        keyColor = Color.BLACK,
        modifierKeyColor = Color.BLACK,
    )

    companion object {
        val Default = KeyboardTheme(
            backgroundColor = Color.parseColor("#14212B"),
            actionColor = Color.parseColor("#62E2C8"),
            actionLabelColor = Color.parseColor("#07362F"),
            keyColor = Color.parseColor("#293A48"),
            keyPressedColor = Color.parseColor("#3B706D"),
            modifierKeyColor = Color.parseColor("#394F60"),
            labelColor = Color.parseColor("#ECEDEE"),
            candidateBackgroundColor = Color.parseColor("#14212B"),
            candidateTextColor = Color.parseColor("#ECEDEE"),
        )

        val Light = Default.copy(
            backgroundColor = Color.parseColor("#DCE7EC"),
            actionColor = Color.parseColor("#006B60"),
            actionLabelColor = Color.WHITE,
            keyColor = Color.parseColor("#FDFDFD"),
            keyPressedColor = Color.parseColor("#87DCCA"),
            modifierKeyColor = Color.parseColor("#BDD1DC"),
            labelColor = Color.parseColor("#14212B"),
            candidateBackgroundColor = Color.parseColor("#DCE7EC"),
            candidateTextColor = Color.parseColor("#14212B"),
        )
    }
}
