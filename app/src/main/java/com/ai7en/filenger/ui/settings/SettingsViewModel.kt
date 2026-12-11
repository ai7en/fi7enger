package com.ai7en.filenger.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ai7en.filenger.data.AppSettings
import com.ai7en.filenger.data.PaletteId
import com.ai7en.filenger.data.SettingsRepository
import com.ai7en.filenger.data.TrashItem
import com.ai7en.filenger.data.TrashManager
import com.ai7en.filenger.data.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Один ViewModel на настройки: им пользуются и MainActivity (тема), и экран настроек. */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repo: SettingsRepository,
    private val trash: TrashManager,
) : ViewModel() {

    val settings: StateFlow<AppSettings> =
        repo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    fun setTheme(mode: ThemeMode) { viewModelScope.launch { repo.setTheme(mode) } }

    fun setPalette(palette: PaletteId) { viewModelScope.launch { repo.setPalette(palette) } }

    fun setUseTrash(value: Boolean) { viewModelScope.launch { repo.setUseTrash(value) } }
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

    fun loadTrash() { viewModelScope.launch { _trashItems.value = trash.list() } }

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
