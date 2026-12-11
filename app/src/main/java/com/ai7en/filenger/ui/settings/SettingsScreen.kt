package com.ai7en.filenger.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ai7en.filenger.R
import com.ai7en.filenger.data.PaletteId
import com.ai7en.filenger.data.ThemeMode
import com.ai7en.filenger.ui.components.GlassButton
import com.ai7en.filenger.ui.components.GlassCard
import com.ai7en.filenger.ui.components.GlassSegmented
import com.ai7en.filenger.ui.components.GlassSwitch
import com.ai7en.filenger.ui.theme.Palettes

private fun paletteLabel(id: PaletteId): Int = when (id) {
    PaletteId.Aurora -> R.string.palette_aurora
    PaletteId.Sunset -> R.string.palette_sunset
    PaletteId.Mint -> R.string.palette_mint
    PaletteId.Rose -> R.string.palette_rose
    PaletteId.Mono -> R.string.palette_mono
    PaletteId.Dynamic -> R.string.palette_dynamic
}

@Composable
fun SettingsScreen(vm: SettingsViewModel = hiltViewModel()) {
    val ctx = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val dynamicAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    Column(
        Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Spacer(Modifier.size(4.dp))
        GlassCard(Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.titleLarge)
        }

        GlassCard(Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.settings_theme), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.size(8.dp))
            val modes = listOf(ThemeMode.System, ThemeMode.Light, ThemeMode.Dark)
            GlassSegmented(
                listOf(stringResource(R.string.theme_system), stringResource(R.string.theme_light), stringResource(R.string.theme_dark)),
                modes.indexOf(settings.themeMode),
                { vm.setTheme(modes[it]) },
            )
        }

        GlassCard(Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.settings_design), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.size(8.dp))
            val designs = com.ai7en.filenger.data.DesignStyle.entries
            GlassSegmented(
                listOf(stringResource(R.string.design_soft_glass), stringResource(R.string.design_liquid), stringResource(R.string.design_clay)),
                designs.indexOf(settings.designStyle),
                { vm.setDesignStyle(designs[it]) },
            )
            Spacer(Modifier.size(8.dp))
            Text(
                stringResource(
                    when (settings.designStyle) {
                        com.ai7en.filenger.data.DesignStyle.SoftGlass -> R.string.design_soft_glass_desc
                        com.ai7en.filenger.data.DesignStyle.LiquidGlass -> R.string.design_liquid_desc
                        com.ai7en.filenger.data.DesignStyle.SoftClay -> R.string.design_clay_desc
                    },
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        GlassCard(Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.settings_status_bar), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.size(8.dp))
            val styles = com.ai7en.filenger.data.StatusStyle.entries
            GlassSegmented(
                listOf(stringResource(R.string.status_fade), stringResource(R.string.status_panel)),
                styles.indexOf(settings.statusStyle),
                { vm.setStatusStyle(styles[it]) },
            )
            Spacer(Modifier.size(8.dp))
            Text(
                stringResource(if (settings.statusStyle == com.ai7en.filenger.data.StatusStyle.Fade) R.string.status_fade_desc else R.string.status_panel_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        GlassCard(Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.settings_palette), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.size(12.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                PaletteId.entries
                    .filter { it != PaletteId.Dynamic || dynamicAvailable }
                    .forEach { id ->
                        PaletteSwatch(
                            id = id,
                            selected = settings.palette == id,
                            onClick = { vm.setPalette(id) },
                        )
                    }
            }
        }

        GlassCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.settings_refresh), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.settings_refresh_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                GlassSwitch(settings.highRefresh, { vm.setHighRefresh(it) })
            }
        }

        var showTrash by remember { mutableStateOf(false) }
        GlassCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.settings_trash), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.settings_trash_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                GlassSwitch(settings.useTrash, { vm.setUseTrash(it) })
            }
            Spacer(Modifier.size(12.dp))
            GlassButton({ vm.loadTrash(); showTrash = true }) { Text(stringResource(R.string.trash_open)) }
        }
        if (showTrash) TrashDialog(vm, onDismiss = { showTrash = false })

        GlassCard(Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.size(4.dp))
            Text(stringResource(R.string.settings_language_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Spacer(Modifier.size(12.dp))
                GlassButton({
                    ctx.startActivity(
                        Intent(Settings.ACTION_APP_LOCALE_SETTINGS, Uri.parse("package:${ctx.packageName}")),
                    )
                }) { Text(stringResource(R.string.settings_open_language)) }
            }
        }

        GlassCard(Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.settings_about), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.size(4.dp))
            Text(stringResource(R.string.settings_about_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.size(120.dp))
    }
}

@Composable
private fun PaletteSwatch(id: PaletteId, selected: Boolean, onClick: () -> Unit) {
    val dark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
    val ctx = LocalContext.current
    val colors: List<Color> = if (id == PaletteId.Dynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val s = if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        listOf(s.primary, s.tertiary, s.secondary, s.primary)
    } else {
        Palettes.preview(id, dark).let { it + it.first() }
    }
    Column(
        Modifier.clip(MaterialTheme.shapes.medium).clickable(onClick = onClick).padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(Brush.sweepGradient(colors))
                .border(
                    width = if (selected) 3.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                    shape = CircleShape,
                ),
        )
        Spacer(Modifier.size(6.dp))
        Text(stringResource(paletteLabel(id)), style = MaterialTheme.typography.labelMedium)
    }
}
