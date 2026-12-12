package com.ai7en.filenger.ui.settings

import androidx.lifecycle.ViewModel
import com.ai7en.filenger.R
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import androidx.lifecycle.viewModelScope
import com.ai7en.filenger.data.AppSettings
import com.ai7en.filenger.data.PaletteId
import com.ai7en.filenger.data.SettingsRepository
import com.ai7en.filenger.data.TrashItem
import com.ai7en.filenger.data.TrashManager
import com.ai7en.filenger.data.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Один ViewModel на настройки: им пользуются и MainActivity (тема), и экран настроек. */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repo: SettingsRepository,
    private val trash: TrashManager,
    private val connections: com.ai7en.filenger.data.ConnectionDao,
    private val syncScheduler: com.ai7en.filenger.data.SyncScheduler,
    private val thumbs: com.ai7en.filenger.data.ThumbnailCache,
    @dagger.hilt.android.qualifiers.ApplicationContext private val context: android.content.Context,
) : ViewModel() {

    private val _backupMessage = MutableStateFlow<Int?>(null)
    val backupMessage: StateFlow<Int?> = _backupMessage.asStateFlow()
    fun clearBackupMessage() { _backupMessage.value = null }

    /** Резервная копия: настройки и подключения. Пароли подключений в файл не попадают. */
    fun exportTo(uri: android.net.Uri) {
        viewModelScope.launch {
            val ok = runCatching {
                withContext(kotlinx.coroutines.Dispatchers.IO) {
                    val root = org.json.JSONObject().put("version", 1).put("prefs", repo.exportPrefs())
                    val list = org.json.JSONArray()
                    connections.observeAll().first().forEach { c ->
                        list.put(
                            org.json.JSONObject().put("name", c.name).put("type", c.type).put("host", c.host).put("port", c.port)
                                .put("user", c.user).put("share", c.share).put("domain", c.domain),
                        )
                    }
                    root.put("connections", list)
                    context.contentResolver.openOutputStream(uri, "w")!!.use { it.write(root.toString(2).toByteArray()) }
                }
            }.isSuccess
            _backupMessage.value = if (ok) R.string.backup_exported else R.string.backup_failed
        }
    }

    fun importFrom(uri: android.net.Uri) {
        viewModelScope.launch {
            val ok = runCatching {
                withContext(kotlinx.coroutines.Dispatchers.IO) {
                    val text = context.contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) }
                    val root = org.json.JSONObject(text)
                    repo.importPrefs(root.getJSONObject("prefs"))
                    val existing = connections.observeAll().first()
                    val list = root.optJSONArray("connections")
                    for (i in 0 until (list?.length() ?: 0)) {
                        val o = list!!.getJSONObject(i)
                        val c = com.ai7en.filenger.data.ConnectionEntity(
                            name = o.getString("name"), type = o.getString("type"), host = o.getString("host"), port = o.getInt("port"),
                            user = o.optString("user"), password = "", share = o.optString("share"), domain = o.optString("domain"),
                        )
                        if (existing.none { it.name == c.name && it.host == c.host && it.user == c.user && it.type == c.type }) connections.upsert(c)
                    }
                }
            }.isSuccess
            _backupMessage.value = if (ok) R.string.backup_imported else R.string.backup_failed
        }
    }


    val settings: StateFlow<AppSettings> =
        repo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    fun setTheme(mode: ThemeMode) { viewModelScope.launch { repo.setTheme(mode) } }

    fun saveCustomPalette(name: String, colors: List<Int>) {
        val id = java.lang.Long.toString(System.currentTimeMillis(), 36)
        viewModelScope.launch { repo.saveCustomPalette(com.ai7en.filenger.data.CustomPalette(id, name.trim().ifEmpty { "Тема" }.take(24), colors)) }
    }

    fun selectCustomPalette(id: String) { viewModelScope.launch { repo.selectCustomPalette(id) } }

    fun deleteCustomPalette(id: String) { viewModelScope.launch { repo.deleteCustomPalette(id) } }

    /** Читает картинку и возвращает найденные цвета (самые массовые первыми). */
    suspend fun extractColors(uri: android.net.Uri): Result<List<Int>> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
        runCatching {
            val bmp = com.ai7en.filenger.ui.theme.ImagePalette.decode(context, uri)
            try { com.ai7en.filenger.ui.theme.ImagePalette.extract(bmp, 8) } finally { bmp.recycle() }
        }
    }

    fun setPalette(palette: PaletteId) { viewModelScope.launch { repo.setPalette(palette) } }

    fun setUseTrash(value: Boolean) { viewModelScope.launch { repo.setUseTrash(value) } }
    fun setGradients(value: Boolean) { viewModelScope.launch { repo.setGradients(value) } }
    fun setSimpleGlass(value: Boolean) { viewModelScope.launch { repo.setSimpleGlass(value) } }
    fun setGlassTint(value: Float) { viewModelScope.launch { repo.setGlassTint(value) } }
    fun setDarkHours(from: Int, to: Int) { viewModelScope.launch { repo.setDarkHours(from, to) } }
    fun setAccent(value: com.ai7en.filenger.data.AccentId) { viewModelScope.launch { repo.setAccent(value) } }
    fun setIconSet(value: com.ai7en.filenger.data.IconSet) { viewModelScope.launch { repo.setIconSet(value) } }
    fun setButtonStyle(value: com.ai7en.filenger.data.ButtonStyle) { viewModelScope.launch { repo.setButtonStyle(value) } }
    fun setHighRefresh(value: Boolean) { viewModelScope.launch { repo.setHighRefresh(value) } }
    fun setDesignStyle(value: com.ai7en.filenger.data.DesignStyle) { viewModelScope.launch { repo.setDesignStyle(value) } }
    fun setStatusStyle(value: com.ai7en.filenger.data.StatusStyle) { viewModelScope.launch { repo.setStatusStyle(value) } }

    private val _trashItems = MutableStateFlow<List<TrashItem>>(emptyList())
    val trashItems: StateFlow<List<TrashItem>> = _trashItems.asStateFlow()

    private val _trashSize = MutableStateFlow(0L)
    val trashSize: StateFlow<Long> = _trashSize.asStateFlow()

    private val _thumbSize = MutableStateFlow(0L)
    val thumbSize: StateFlow<Long> = _thumbSize.asStateFlow()
    fun loadThumbSize() { viewModelScope.launch { _thumbSize.value = thumbs.size() } }
    fun clearThumbs() { viewModelScope.launch { thumbs.clear(); _thumbSize.value = thumbs.size() } }

    fun loadTrash() { viewModelScope.launch { _trashItems.value = trash.list(); _trashSize.value = trash.totalSize() } }

    val connectionList: StateFlow<List<com.ai7en.filenger.data.ConnectionEntity>> =
        connections.observeAll().stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5000), emptyList())

    fun saveSyncJob(job: com.ai7en.filenger.data.SyncJob) {
        viewModelScope.launch { repo.saveSyncJob(job); syncScheduler.schedule(job) }
    }
    fun deleteSyncJob(id: String) {
        viewModelScope.launch { syncScheduler.cancel(id); repo.deleteSyncJob(id) }
    }
    fun runSyncNow(job: com.ai7en.filenger.data.SyncJob) { syncScheduler.runNow(job) }

    fun setTrashDays(days: Int) { viewModelScope.launch { repo.setTrashDays(days) } }

    init {
        // Виджет повторяет тему приложения: перерисовываем его при смене оформления.
        viewModelScope.launch {
            settings.map { listOf(it.themeMode, it.palette, it.designStyle, it.accent, it.customPaletteId, it.darkFromHour, it.darkToHour) }
                .distinctUntilChanged().drop(1).collect {
                    runCatching { com.ai7en.filenger.widget.StorageWidget().updateAll(context) }
                }
        }
        // Автоочистка корзины при запуске и при смене срока.
        viewModelScope.launch {
            settings.map { it.trashDays }.distinctUntilChanged().collect { d ->
                if (trash.purgeOlderThan(d) > 0) loadTrash()
            }
        }
    }

    fun restore(item: TrashItem) {
        viewModelScope.launch { runCatching { trash.restore(item.id) }; _trashItems.value = trash.list() }
    }

    fun deleteForever(item: TrashItem) {
        viewModelScope.launch { trash.delete(item.id); _trashItems.value = trash.list() }
    }

    fun emptyTrash() {
        viewModelScope.launch { trash.empty(); _trashItems.value = emptyList() }
    }
}
