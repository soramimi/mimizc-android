package io.github.soichi11208.zinna.keyboard

import android.content.Context
import android.util.Log

class LayoutRepository(private val context: Context) {
    // Bundled assets are immutable for the lifetime of this IME service.
    private val layouts = mutableMapOf<QwertyPlane, KeyboardLayout>()

    fun loadLayout(plane: QwertyPlane): KeyboardLayout? {
        layouts[plane]?.let { return it }
        val path = "$LAYOUTS_DIR/${plane.id}.json"
        return runCatching {
            context.assets.open(path).bufferedReader().use { plane.decode(it.readText()) }
        }.onFailure { Log.e(TAG, "Invalid bundled layout $path", it) }.getOrNull()?.also { layouts[plane] = it }
    }

    companion object {
        private const val TAG = "LayoutRepository"
        private const val LAYOUTS_DIR = "layouts"
    }
}
