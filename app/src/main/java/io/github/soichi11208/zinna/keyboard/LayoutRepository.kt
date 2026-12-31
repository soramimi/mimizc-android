package io.github.soichi11208.zinna.keyboard

import android.content.Context
import android.util.Log
import io.github.soichi11208.zinna.theme.KeyboardTheme
import io.github.soichi11208.zinna.theme.MaterialYouTheme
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

    fun availableLayoutIds(): List<String> = QwertyPlane.entries.map { it.id }

    /**
     * Bundled and user themes, plus the dynamic Material You theme. That one has no file behind it
     * — it is derived from the system palette at runtime — so it has to be named explicitly or the
     * settings screen would not list the theme that is actually in use.
     */
    fun availableThemeIds(): List<String> =
        (listOf(MaterialYouTheme.ID) + availableIds(THEMES_DIR, themesDir)).distinct()

    fun saveTheme(theme: KeyboardTheme) {
        themesDir.mkdirs()
        File(themesDir, "${theme.id}.json")
            .writeText(json.encodeToString(KeyboardTheme.serializer(), theme))
    }

    private fun availableIds(assetDir: String, userDir: File): List<String> {
        val fromAssets = runCatching { context.assets.list(assetDir)?.toList() }.getOrNull().orEmpty()
        val fromUser = userDir.listFiles()?.map { it.name }.orEmpty()
        return (fromAssets + fromUser)
            .filter { it.endsWith(".json") }
            .map { it.removeSuffix(".json") }
            .distinct()
            .sorted()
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
