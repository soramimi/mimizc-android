package io.github.soichi11208.zinna.keyboard

/** Pixel bounds shared by Canvas and pointer events. Right and bottom edges are exclusive. */
internal data class PlacedKey(
    val spec: KeySpec,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val centerX get() = (left + right) / 2
    val centerY get() = (top + bottom) / 2

    fun contains(x: Float, y: Float) = x >= left && x < right && y >= top && y < bottom
}

internal fun List<PlacedKey>.hitTest(x: Float, y: Float): KeySpec? =
    firstOrNull { it.contains(x, y) }?.spec

/** Accumulate weights before scaling so neighbours share the exact same cell boundary. */
internal fun KeyboardLayout.placeKeys(widthPx: Int, heightPx: Int, gapPx: Float): List<PlacedKey> {
    if (widthPx <= 0 || heightPx <= 0) return emptyList()
    val totalHeight = rows.sumOf { it.weight.toDouble() }
    return buildList {
        var y = 0.0
        for (row in rows) {
            val top = (heightPx * y / totalHeight).toFloat()
            y += row.weight
            val bottom = (heightPx * y / totalHeight).toFloat()
            val unit = widthPx / row.totalWeight
            var x = row.padStart
            for (key in row.keys) {
                val left = unit * x
                x += key.weight
                val right = (unit * x).coerceAtMost(widthPx.toFloat())
                // Preserve an active area even in a very narrow split-screen window.
                val dx = minOf(gapPx, (right - left) / 4)
                val dy = minOf(gapPx, (bottom - top) / 4)
                add(PlacedKey(key, left + dx, top + dy, right - dx, bottom - dy))
            }
        }
    }
}
