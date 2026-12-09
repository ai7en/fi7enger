package com.ai7en.filenger.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ai7en.filenger.data.AppSettings
import com.ai7en.filenger.data.PaletteId
import com.ai7en.filenger.data.SettingsRepository
import com.ai7en.filenger.data.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Один ViewModel на настройки: им пользуются и MainActivity (тема), и экран настроек. */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repo: SettingsRepository,
) : ViewModel() {

    val settings: StateFlow<AppSettings> =
        repo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    fun setTheme(mode: ThemeMode) { viewModelScope.launch { repo.setTheme(mode) } }

    fun setPalette(palette: PaletteId) { viewModelScope.launch { repo.setPalette(palette) } }
}
