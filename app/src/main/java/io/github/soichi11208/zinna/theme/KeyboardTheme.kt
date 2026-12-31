package io.github.soichi11208.zinna.theme

import android.graphics.Color

data class KeyboardTheme(
    val backgroundColor: Int,
    val keyColor: Int,
    val keyPressedColor: Int,
    val modifierKeyColor: Int,
    val labelColor: Int,
    val candidateBackgroundColor: Int,
    val candidateTextColor: Int,
    val keyHeightDp: Float = 56f,
    val keyGapDp: Float = 2f,
    val keyCornerRadiusDp: Float = 8f,
    val labelSizeSp: Float = 17f,
    val hapticFeedback: Boolean = true,
    /**
     * Draw keys as bare labels with no filled shape behind them.
     *
     * The label already says where the key is; an outline around each one is decoration that costs
     * contrast and gets in the way of a background image. Set false for the older filled look,
     * which then uses [keyColor] and [modifierKeyColor].
     */
    val flatKeys: Boolean = true,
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
            backgroundColor = Color.parseColor("#1B1C1E"),
            keyColor = Color.parseColor("#2E3033"),
            keyPressedColor = Color.parseColor("#4A4D52"),
            modifierKeyColor = Color.parseColor("#232528"),
            labelColor = Color.parseColor("#ECEDEE"),
            candidateBackgroundColor = Color.parseColor("#1B1C1E"),
            candidateTextColor = Color.parseColor("#ECEDEE"),
        )

        val Light = Default.copy(
            backgroundColor = Color.parseColor("#E7E9EC"),
            keyColor = Color.parseColor("#FDFDFD"),
            keyPressedColor = Color.parseColor("#C9CDD3"),
            modifierKeyColor = Color.parseColor("#D3D7DD"),
            labelColor = Color.parseColor("#1B1C1E"),
            candidateBackgroundColor = Color.parseColor("#E7E9EC"),
            candidateTextColor = Color.parseColor("#1B1C1E"),
        )
    }
}
