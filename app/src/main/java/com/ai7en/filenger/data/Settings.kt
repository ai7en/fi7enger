package com.ai7en.filenger.data

import androidx.glance.appwidget.updateAll

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

enum class ThemeMode { System, Light, Dark, Schedule }

enum class PaletteId { Aurora, Sunset, Mint, Rose, Mono, Dynamic, Custom }

/** Задание автосинхронизации: локальная папка → папка на сохранённом FTP/SMB-подключении. */
data class SyncJob(
    val id: String,
    val name: String,
    val localPath: String,
    val connectionId: Long,
    val remotePath: String,
    val hours: Int,
    val wifiOnly: Boolean,
    val lastRun: Long = 0,
    val lastResult: String = "",
)

/** Своя гамма, созданная по картинке: четыре цвета (ARGB). */
data class CustomPalette(val id: String, val name: String, val colors: List<Int>)

enum class DesignStyle { SoftGlass, LiquidGlass, SoftClay, Relief }

enum class AccentId { Palette, Blue, Green, Orange, Pink, Red, Violet, Teal, Yellow, Graphite }

enum class IconSet { Duotone, Rounded, Outlined, Filled }

enum class ButtonStyle { Capsule, Tile, Outline, Flat }

enum class StatusStyle { Fade, Panel }

enum class SortField { Name, Size, Date, Type }

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.System,
    val palette: PaletteId = PaletteId.Aurora,
    val sortField: SortField = SortField.Name,
    val sortAscending: Boolean = true,
    val foldersFirst: Boolean = true,
    val useTrash: Boolean = true,
    /** Через сколько дней очищать корзину; 0 — никогда. */
    val trashDays: Int = 30,
    val statusStyle: StatusStyle = StatusStyle.Fade,
    val designStyle: DesignStyle = DesignStyle.SoftGlass,
    val highRefresh: Boolean = true,
    val accent: AccentId = AccentId.Palette,
    val iconSet: IconSet = IconSet.Duotone,
    val buttonStyle: ButtonStyle = ButtonStyle.Capsule,
    val simpleGlass: Boolean = false,
    /** false — без градиентов: однотонный фон, заливки и значки. */
    val gradients: Boolean = true,
    val glassTint: Float = 0.34f,
    val darkFromHour: Int = 20,
    val darkToHour: Int = 7,
    val pinned: Set<String> = emptySet(),
    /** Цветные метки: путь → индекс цвета (0..5). */
    val tags: Map<String, Int> = emptyMap(),
    val recent: List<String> = emptyList(),
    val gridView: Boolean = false,
    /** Папки, закрытые биометрией внутри приложения (файлы не шифруются). */
    val protectedDirs: Set<String> = emptySet(),
    /** Эмулятор по умолчанию для каждой консоли: ключ — имя консоли (gba, nes…), значение — пакет приложения. */
    val emulators: Map<String, String> = emptyMap(),
    val customPalettes: List<CustomPalette> = emptyList(),
    val customPaletteId: String = "",
    val syncJobs: List<SyncJob> = emptyList(),
)

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

private inline fun <reified T : Enum<T>> parse(value: String?, default: T): T =
    runCatching { if (value == null) default else enumValueOf<T>(value) }.getOrDefault(default)

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val theme = stringPreferencesKey("theme")
        val palette = stringPreferencesKey("palette")
        val sortField = stringPreferencesKey("sort_field")
        val sortAscending = booleanPreferencesKey("sort_ascending")
        val foldersFirst = booleanPreferencesKey("folders_first")
        val useTrash = booleanPreferencesKey("use_trash")
        val trashDays = intPreferencesKey("trash_days")
        val statusStyle = stringPreferencesKey("status_style")
        val designStyle = stringPreferencesKey("design_style")
        val highRefresh = booleanPreferencesKey("high_refresh")
        val accent = stringPreferencesKey("accent")
        val iconSet = stringPreferencesKey("icon_set")
        val buttonStyle = stringPreferencesKey("button_style")
        val simpleGlass = booleanPreferencesKey("simple_glass")
        val gradients = booleanPreferencesKey("gradients")
        val glassTint = floatPreferencesKey("glass_tint")
        val darkFrom = intPreferencesKey("dark_from")
        val darkTo = intPreferencesKey("dark_to")
        val pinned = stringSetPreferencesKey("pinned")
        val tags = stringSetPreferencesKey("tags")
        val recent = stringPreferencesKey("recent")
        val gridView = booleanPreferencesKey("grid_view")
        val protectedDirs = stringSetPreferencesKey("protected_dirs")
        val emulators = stringSetPreferencesKey("emulators")
        val customPalettes = stringSetPreferencesKey("custom_palettes")
        val customPaletteId = stringPreferencesKey("custom_palette_id")
        val syncJobs = stringSetPreferencesKey("sync_jobs")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { p ->
        AppSettings(
            themeMode = parse(p[Keys.theme], ThemeMode.System),
            palette = parse(p[Keys.palette], PaletteId.Aurora),
            sortField = parse(p[Keys.sortField], SortField.Name),
            sortAscending = p[Keys.sortAscending] ?: true,
            foldersFirst = p[Keys.foldersFirst] ?: true,
            useTrash = p[Keys.useTrash] ?: true,
            trashDays = p[Keys.trashDays] ?: 30,
            statusStyle = parse(p[Keys.statusStyle], StatusStyle.Fade),
            designStyle = parse(p[Keys.designStyle], DesignStyle.SoftGlass),
            highRefresh = p[Keys.highRefresh] ?: true,
            accent = parse(p[Keys.accent], AccentId.Palette),
            iconSet = parse(p[Keys.iconSet], IconSet.Duotone),
            buttonStyle = parse(p[Keys.buttonStyle], ButtonStyle.Capsule),
            simpleGlass = p[Keys.simpleGlass] ?: false,
            gradients = p[Keys.gradients] ?: true,
            glassTint = p[Keys.glassTint] ?: 0.34f,
            darkFromHour = p[Keys.darkFrom] ?: 20,
            darkToHour = p[Keys.darkTo] ?: 7,
            pinned = p[Keys.pinned] ?: emptySet(),
            tags = (p[Keys.tags] ?: emptySet()).mapNotNull { e ->
                val i = e.indexOf('|')
                val c = if (i > 0) e.substring(0, i).toIntOrNull() else null
                if (c == null) null else e.substring(i + 1) to c
            }.toMap(),
            recent = (p[Keys.recent] ?: "").split('\n').filter { it.isNotEmpty() },
            gridView = p[Keys.gridView] ?: false,
            protectedDirs = p[Keys.protectedDirs] ?: emptySet(),
            emulators = (p[Keys.emulators] ?: emptySet()).mapNotNull { e -> e.split("=", limit = 2).takeIf { it.size == 2 }?.let { it[0] to it[1] } }.toMap(),
            customPalettes = (p[Keys.customPalettes] ?: emptySet()).mapNotNull { e ->
                val parts = e.split('|')
                if (parts.size != 3) return@mapNotNull null
                val cols = parts[2].split(',').mapNotNull { it.toLongOrNull(16)?.toInt() }
                if (cols.size < 4) null else CustomPalette(parts[0], parts[1], cols)
            }.sortedBy { it.id },
            customPaletteId = p[Keys.customPaletteId] ?: "",
            syncJobs = (p[Keys.syncJobs] ?: emptySet()).mapNotNull { e ->
                val f = e.split('\u001F')
                if (f.size < 9) null else SyncJob(
                    f[0], f[1], f[2], f[3].toLongOrNull() ?: return@mapNotNull null, f[4],
                    f[5].toIntOrNull() ?: 24, f[6] == "1", f[7].toLongOrNull() ?: 0, f[8],
                )
            }.sortedBy { it.id },
        )
    }

    suspend fun setTheme(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.theme] = mode.name }
    }

    suspend fun setPalette(palette: PaletteId) {
        context.dataStore.edit { it[Keys.palette] = palette.name }
    }

    suspend fun setSort(field: SortField, ascending: Boolean) {
        context.dataStore.edit {
            it[Keys.sortField] = field.name
            it[Keys.sortAscending] = ascending
        }
    }

    suspend fun setFoldersFirst(value: Boolean) {
        context.dataStore.edit { it[Keys.foldersFirst] = value }
    }

    suspend fun setUseTrash(value: Boolean) {
        context.dataStore.edit { it[Keys.useTrash] = value }
    }

    suspend fun setStatusStyle(value: StatusStyle) {
        context.dataStore.edit { it[Keys.statusStyle] = value.name }
    }

    suspend fun setDesignStyle(value: DesignStyle) {
        context.dataStore.edit { it[Keys.designStyle] = value.name }
    }

    suspend fun setHighRefresh(value: Boolean) {
        context.dataStore.edit { it[Keys.highRefresh] = value }
    }

    suspend fun setAccent(value: AccentId) {
        context.dataStore.edit { it[Keys.accent] = value.name }
    }

    suspend fun setIconSet(value: IconSet) {
        context.dataStore.edit { it[Keys.iconSet] = value.name }
    }

    suspend fun setButtonStyle(value: ButtonStyle) {
        context.dataStore.edit { it[Keys.buttonStyle] = value.name }
    }

    suspend fun setTrashDays(value: Int) {
        context.dataStore.edit { it[Keys.trashDays] = value }
    }

    suspend fun setGradients(value: Boolean) {
        context.dataStore.edit { it[Keys.gradients] = value }
    }

    suspend fun setSimpleGlass(value: Boolean) {
        context.dataStore.edit { it[Keys.simpleGlass] = value }
    }

    suspend fun setGlassTint(value: Float) {
        context.dataStore.edit { it[Keys.glassTint] = value }
    }

    suspend fun setDarkHours(from: Int, to: Int) {
        context.dataStore.edit {
            it[Keys.darkFrom] = from.mod(24)
            it[Keys.darkTo] = to.mod(24)
        }
    }

    suspend fun togglePinned(path: String) {
        context.dataStore.edit {
            val current = it[Keys.pinned] ?: emptySet()
            it[Keys.pinned] = if (path in current) current - path else current + path
        }
        runCatching { com.ai7en.filenger.widget.StorageWidget().updateAll(context) }
    }

    /** Назначить цвет метки (null — снять). */
    suspend fun setTag(path: String, color: Int?) {
        context.dataStore.edit {
            val current = (it[Keys.tags] ?: emptySet()).filterNot { e -> e.substringAfter('|') == path }.toSet()
            it[Keys.tags] = if (color == null) current else current + "$color|$path"
        }
    }

    suspend fun addRecent(path: String) {
        context.dataStore.edit {
            val list = (it[Keys.recent] ?: "").split('\n').filter { p -> p.isNotEmpty() && p != path }
            it[Keys.recent] = (listOf(path) + list).take(30).joinToString("\n")
        }
    }

    suspend fun clearRecent() {
        context.dataStore.edit { it.remove(Keys.recent) }
    }

    suspend fun setEmulator(console: String, pkg: String?) {
        context.dataStore.edit {
            val cur = (it[Keys.emulators] ?: emptySet()).filterNot { e -> e.startsWith("$console=") }.toSet()
            it[Keys.emulators] = if (pkg == null) cur else cur + "$console=$pkg"
        }
    }

    suspend fun setProtected(path: String, on: Boolean) {
        context.dataStore.edit {
            val cur = it[Keys.protectedDirs] ?: emptySet()
            it[Keys.protectedDirs] = if (on) cur + path else cur - path
        }
    }

    private fun encode(j: SyncJob) = listOf(j.id, j.name, j.localPath, j.connectionId, j.remotePath, j.hours, if (j.wifiOnly) "1" else "0", j.lastRun, j.lastResult)
        .joinToString("\u001F") { it.toString().replace('\u001F', ' ') }

    suspend fun saveSyncJob(job: SyncJob) {
        context.dataStore.edit {
            val rest = (it[Keys.syncJobs] ?: emptySet()).filterNot { e -> e.substringBefore('\u001F') == job.id }
            it[Keys.syncJobs] = (rest + encode(job)).toSet()
        }
    }

    suspend fun deleteSyncJob(id: String) {
        context.dataStore.edit {
            it[Keys.syncJobs] = (it[Keys.syncJobs] ?: emptySet()).filterNot { e -> e.substringBefore('\u001F') == id }.toSet()
        }
    }

    suspend fun saveCustomPalette(p: CustomPalette) {
        context.dataStore.edit {
            val entry = p.id + "|" + p.name.replace('|', ' ') + "|" + p.colors.joinToString(",") { c -> (c.toLong() and 0xFFFFFFFFL).toString(16) }
            it[Keys.customPalettes] = (it[Keys.customPalettes] ?: emptySet()) + entry
            it[Keys.palette] = PaletteId.Custom.name
            it[Keys.customPaletteId] = p.id
        }
    }

    suspend fun selectCustomPalette(id: String) {
        context.dataStore.edit {
            it[Keys.palette] = PaletteId.Custom.name
            it[Keys.customPaletteId] = id
        }
    }

    suspend fun deleteCustomPalette(id: String) {
        context.dataStore.edit {
            it[Keys.customPalettes] = (it[Keys.customPalettes] ?: emptySet()).filterNot { e -> e.substringBefore('|') == id }.toSet()
            if (it[Keys.customPaletteId] == id) {
                it[Keys.customPaletteId] = ""
                if (it[Keys.palette] == PaletteId.Custom.name) it[Keys.palette] = PaletteId.Aurora.name
            }
        }
    }

    suspend fun setGridView(value: Boolean) {
        context.dataStore.edit { it[Keys.gridView] = value }
    }

    /** Все сохранённые настройки в виде JSON с типами значений (для резервной копии). */
    suspend fun exportPrefs(): JSONObject {
        val out = JSONObject()
        context.dataStore.data.first().asMap().forEach { (key, value) ->
            val e = JSONObject()
            when (value) {
                is Boolean -> e.put("t", "b").put("v", value)
                is Int -> e.put("t", "i").put("v", value)
                is Float -> e.put("t", "f").put("v", value.toDouble())
                is String -> e.put("t", "s").put("v", value)
                is Set<*> -> e.put("t", "ss").put("v", JSONArray(value.map { it.toString() }))
                else -> return@forEach
            }
            out.put(key.name, e)
        }
        return out
    }

    suspend fun importPrefs(json: JSONObject) {
        context.dataStore.edit { p ->
            json.keys().forEach { name ->
                val e = json.getJSONObject(name)
                when (e.getString("t")) {
                    "b" -> p[booleanPreferencesKey(name)] = e.getBoolean("v")
                    "i" -> p[intPreferencesKey(name)] = e.getInt("v")
                    "f" -> p[floatPreferencesKey(name)] = e.getDouble("v").toFloat()
                    "s" -> p[stringPreferencesKey(name)] = e.getString("v")
                    "ss" -> {
                        val a = e.getJSONArray("v")
                        p[stringSetPreferencesKey(name)] = (0 until a.length()).map { a.getString(it) }.toSet()
                    }
                }
            }
        }
    }
}
