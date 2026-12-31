package io.github.soichi11208.zinna.ime

import android.view.inputmethod.EditorInfo
import org.mozc.android.inputmethod.japanese.protobuf.ProtoCommands.Context as MozcContext

internal fun isPasswordField(inputType: Int): Boolean {
    val variation = inputType and EditorInfo.TYPE_MASK_VARIATION
    return when (inputType and EditorInfo.TYPE_MASK_CLASS) {
        EditorInfo.TYPE_CLASS_TEXT -> variation == EditorInfo.TYPE_TEXT_VARIATION_PASSWORD ||
            variation == EditorInfo.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
            variation == EditorInfo.TYPE_TEXT_VARIATION_WEB_PASSWORD
        EditorInfo.TYPE_CLASS_NUMBER -> variation == EditorInfo.TYPE_NUMBER_VARIATION_PASSWORD
        else -> false
    }
}

internal fun editorContext(inputType: Int, before: () -> CharSequence?): MozcContext {
    val context = MozcContext.newBuilder()
    if (isPasswordField(inputType)) {
        context.inputFieldType = MozcContext.InputFieldType.PASSWORD
    } else {
        context.inputFieldType = MozcContext.InputFieldType.NORMAL
        val text = before()
        if (!text.isNullOrEmpty()) context.precedingText = text.toString()
    }
    return context.build()
}
