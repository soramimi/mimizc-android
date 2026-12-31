package io.github.soichi11208.zinna.keyboard

import android.content.Context
import android.util.Log
import io.github.soichi11208.zinna.theme.KeyboardTheme
import kotlinx.serialization.json.Json
import java.io.File

/** Layouts are bundled only. Theme overrides remain independent. */
class LayoutRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    private val themesDir = File(context.filesDir, THEMES_DIR)

    fun loadLayout(plane: QwertyPlane): KeyboardLayout? {
        val path = "$LAYOUTS_DIR/${plane.id}.json"
        return runCatching {
            context.assets.open(path).bufferedReader().use { plane.decode(it.readText()) }
        }.onFailure { Log.e(TAG, "Invalid bundled layout $path", it) }.getOrNull()
    }

    fun loadTheme(id: String): KeyboardTheme? =
        readOverridable("$THEMES_DIR/$id.json", themesDir, "$id.json")
            ?.let { decode(it, "theme $id") { text -> json.decodeFromString<KeyboardTheme>(text) } }

    fun saveTheme(theme: KeyboardTheme) {
        themesDir.mkdirs()
        File(themesDir, "${theme.id}.json")
            .writeText(json.encodeToString(KeyboardTheme.serializer(), theme))
    }

    private fun readOverridable(assetPath: String, userDir: File, fileName: String): String? {
        val userFile = File(userDir, fileName)
        if (userFile.isFile) {
            runCatching { return userFile.readText() }
                .onFailure { Log.w(TAG, "unreadable override $userFile, falling back to asset", it) }
        }
        return runCatching {
            context.assets.open(assetPath).bufferedReader().use { it.readText() }
        }.getOrNull()
    }

    private fun <T> decode(text: String, what: String, block: (String) -> T): T? =
        runCatching { block(text) }
            .onFailure { Log.e(TAG, "failed to parse $what", it) }
            .getOrNull()

    companion object {
        private const val TAG = "LayoutRepository"
        private const val LAYOUTS_DIR = "layouts"
        const val THEMES_DIR = "themes"
    }
}
