package com.ai7en.filenger

import android.content.Intent
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import android.os.Build
import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent
import android.graphics.Color
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import com.ai7en.filenger.ui.components.LocalStatusStyle
import com.ai7en.filenger.ui.theme.resolveDark
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ai7en.filenger.ui.FilengerRoot
import com.ai7en.filenger.ui.settings.SettingsViewModel
import com.ai7en.filenger.ui.theme.FilengerTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    private val settingsViewModel: SettingsViewModel by viewModels()
    private var pendingRoute by mutableStateOf<String?>(null)
    @javax.inject.Inject lateinit var openRequests: com.ai7en.filenger.data.OpenRequests

    private fun handleOpen(i: Intent?) {
        i?.getStringExtra("open_path")?.let { openRequests.post(it); pendingRoute = "browser"; i.removeExtra("open_path") }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        pendingRoute = intent.getStringExtra("route")
        handleOpen(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingRoute = intent?.getStringExtra("route")
        handleOpen(intent)
        setContent {
            val settings by settingsViewModel.settings.collectAsStateWithLifecycle()
            val dark = resolveDark(settings)
            // Значки статус-бара и навигации подстраиваются под тему приложения, а не системы.
            DisposableEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                    navigationBarStyle = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                )
                onDispose {}
            }
            LaunchedEffect(settings.highRefresh) { applyRefreshRate(settings.highRefresh) }
            FilengerTheme(settings) {
                CompositionLocalProvider(LocalStatusStyle provides settings.statusStyle) { FilengerRoot(pendingRoute) { pendingRoute = null } }
            }
        }
    }

    /**
     * Многие прошивки держат приложения на 60 Гц, пока те явно не попросят режим с большей частотой.
     * Берём самый быстрый режим с текущим разрешением (чтобы экран не переключал размер картинки).
     */
    @Suppress("DEPRECATION")
    private fun applyRefreshRate(enabled: Boolean) {
        val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) display else windowManager.defaultDisplay
        val params = window.attributes
        if (enabled && display != null) {
            val current = display.mode
            val best = display.supportedModes
                .filter { it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight }
                .maxByOrNull { it.refreshRate }
            params.preferredDisplayModeId = best?.modeId ?: 0
        } else {
            params.preferredDisplayModeId = 0
        }
        window.attributes = params
    }
}
