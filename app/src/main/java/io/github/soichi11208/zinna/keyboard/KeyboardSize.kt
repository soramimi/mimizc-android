package io.github.soichi11208.zinna.keyboard

/** Dimensions exclude the system bar padding owned by KeyboardPanelView. */
internal data class KeyboardSize(val keysDp: Float, val stripDp: Float) {
    companion object {
        fun forWindow(widthDp: Int, heightDp: Int, rows: Int, preferredRowDp: Float): KeyboardSize {
            val landscape = widthDp > heightDp && heightDp > 0
            val compact = landscape && heightDp < 500
            val strip = if (compact) 36f else 44f
            val limit = if (landscape) 0.60f else 0.46f
            val available = if (heightDp > 0) (heightDp * limit - strip).coerceAtLeast(1f)
                else Float.MAX_VALUE
            val preferred = rows * preferredRowDp * if (compact) 0.76f else 1f
            return KeyboardSize(minOf(available, preferred), strip)
        }
    }
}
