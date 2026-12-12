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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.material.icons.twotone.MoreVert
import androidx.compose.material.icons.twotone.Add
import androidx.compose.material.icons.twotone.Close
import kotlinx.coroutines.launch
import com.ai7en.filenger.ui.components.Icon
import androidx.compose.material.icons.twotone.Remove
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Slider
import androidx.compose.foundation.layout.widthIn
import com.ai7en.filenger.ui.theme.accentColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.material.icons.twotone.Check
import com.ai7en.filenger.ui.components.GlassTextButton
import com.ai7en.filenger.ui.components.GlassIconTile
import com.ai7en.filenger.ui.components.GlassIconButton
import com.ai7en.filenger.data.IconSet
import com.ai7en.filenger.data.ButtonStyle
import com.ai7en.filenger.data.AccentId
import androidx.compose.material.icons.twotone.Search
import androidx.compose.material.icons.twotone.Description
import androidx.compose.material.icons.twotone.FolderZip
import androidx.compose.material.icons.twotone.Audiotrack
import androidx.compose.material.icons.twotone.Movie
import androidx.compose.material.icons.twotone.Image
import androidx.compose.material.icons.twotone.Folder
import androidx.compose.material.icons.Icons
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableIntStateOf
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
    PaletteId.Custom -> R.string.palette_custom
}

@Composable
private fun HourStepper(label: String, hour: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        GlassIconButton({ onChange((hour + 23) % 24) }, Icons.TwoTone.Remove, stringResource(R.string.action_less))
        Text("%02d:00".format(hour), Modifier.widthIn(min = 64.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        GlassIconButton({ onChange((hour + 1) % 24) }, Icons.TwoTone.Add, stringResource(R.string.action_more))
    }
}

@Composable
private fun AccentSwatch(id: AccentId, selected: Boolean, onClick: () -> Unit) {
    val dark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
    val color = accentColor(id, dark)
    val name = stringResource(accentLabel(id))
    Column(
        Modifier.clip(MaterialTheme.shapes.medium).clickable(onClick = onClick).padding(4.dp).widthIn(min = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(if (color != null) Brush.linearGradient(listOf(color, color)) else Brush.sweepGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.primary)))
                .border(
                    width = if (selected) 3.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) androidx.compose.material3.Icon(Icons.TwoTone.Check, null, Modifier.size(22.dp), tint = if ((color?.luminance() ?: 0f) > 0.5f) Color.Black else Color.White)
        }
        Spacer(Modifier.size(4.dp))
        Text(name, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

private fun accentLabel(id: AccentId) = when (id) {
    AccentId.Palette -> R.string.accent_palette
    AccentId.Blue -> R.string.accent_blue
    AccentId.Green -> R.string.accent_green
    AccentId.Orange -> R.string.accent_orange
    AccentId.Pink -> R.string.accent_pink
    AccentId.Red -> R.string.accent_red
    AccentId.Violet -> R.string.accent_violet
    AccentId.Teal -> R.string.accent_teal
    AccentId.Yellow -> R.string.accent_yellow
    AccentId.Graphite -> R.string.accent_graphite
}

@Composable
fun SettingsScreen(vm: SettingsViewModel = hiltViewModel()) {
    // Карточки настроек размывают фон при каждой прокрутке; размытие в меньшем разрешении заметно дешевле.
    androidx.compose.runtime.CompositionLocalProvider(
        dev.chrisbanes.haze.LocalHazePerformanceMode provides dev.chrisbanes.haze.HazePerformanceMode.Performance,
    ) { SettingsContent(vm) }
}

@Composable
private fun SettingsContent(vm: SettingsViewModel) {
    val ctx = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val dynamicAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var found by remember { mutableStateOf<List<Int>?>(null) }
    var deleteTarget by remember { mutableStateOf<com.ai7en.filenger.data.CustomPalette?>(null) }
    val imagePicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) scope.launch {
            vm.extractColors(uri)
                .onSuccess { found = it }
                .onFailure { android.widget.Toast.makeText(ctx, R.string.custom_error, android.widget.Toast.LENGTH_LONG).show() }
        }
    }
    found?.let { list -> CustomPaletteDialog(list, onSave = vm::saveCustomPalette, onDismiss = { found = null }) }
    deleteTarget?.let { cp ->
        com.ai7en.filenger.ui.components.GlassAlertDialog(
            onDismissRequest = { deleteTarget = null },
            text = { Text(stringResource(R.string.custom_delete_confirm, cp.name)) },
            confirmButton = {
                com.ai7en.filenger.ui.components.GlassButton({ vm.deleteCustomPalette(cp.id); deleteTarget = null }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                com.ai7en.filenger.ui.components.GlassTextButton({ deleteTarget = null }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Spacer(Modifier.size(4.dp))
        GlassCard(Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.titleLarge)
        }

        var tab by rememberSaveable { mutableIntStateOf(0) }
        GlassSegmented(
            listOf(stringResource(R.string.settings_tab_interface), stringResource(R.string.settings_tab_general)),
            tab,
            { tab = it },
        )
        if (tab == 0) {
        GlassCard(Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.settings_theme), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.size(8.dp))
            val modes = listOf(ThemeMode.System, ThemeMode.Light, ThemeMode.Dark, ThemeMode.Schedule)
            GlassSegmented(
                listOf(stringResource(R.string.theme_system), stringResource(R.string.theme_light), stringResource(R.string.theme_dark), stringResource(R.string.theme_schedule)),
                modes.indexOf(settings.themeMode),
                { vm.setTheme(modes[it]) },
            )
            if (settings.themeMode == ThemeMode.Schedule) {
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.theme_schedule_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                HourStepper(stringResource(R.string.theme_dark_from), settings.darkFromHour) { vm.setDarkHours(it, settings.darkToHour) }
                HourStepper(stringResource(R.string.theme_dark_to), settings.darkToHour) { vm.setDarkHours(settings.darkFromHour, it) }
            }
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
                    .filter { it != PaletteId.Custom && (it != PaletteId.Dynamic || dynamicAvailable) }
                    .forEach { id ->
                        PaletteSwatch(
                            id = id,
                            selected = settings.palette == id,
                            onClick = { vm.setPalette(id) },
                        )
                    }
                settings.customPalettes.forEach { cp ->
                    val isSel = settings.palette == PaletteId.Custom && settings.customPaletteId == cp.id
                    CustomSwatch(cp, isSel, { vm.selectCustomPalette(cp.id) }, { deleteTarget = cp })
                }
                AddSwatch { imagePicker.launch("image/*") }
            }
        }

        GlassCard(Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.settings_accent), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.size(8.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                AccentId.entries.forEach { id ->
                    AccentSwatch(id, settings.accent == id) { vm.setAccent(id) }
                }
            }
            Spacer(Modifier.size(4.dp))
            Text(stringResource(R.string.settings_accent_body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        GlassCard(Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.settings_icons), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.size(8.dp))
            val sets = IconSet.entries
            GlassSegmented(
                listOf(stringResource(R.string.icons_duotone), stringResource(R.string.icons_rounded), stringResource(R.string.icons_outlined), stringResource(R.string.icons_filled)),
                sets.indexOf(settings.iconSet),
                { vm.setIconSet(sets[it]) },
            )
            Spacer(Modifier.size(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                listOf(Icons.TwoTone.Folder, Icons.TwoTone.Image, Icons.TwoTone.Movie, Icons.TwoTone.Audiotrack, Icons.TwoTone.FolderZip, Icons.TwoTone.Description).forEach {
                    GlassIconTile(it, MaterialTheme.colorScheme.primary, size = 40.dp)
                }
            }
        }

        GlassCard(Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.settings_buttons), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.size(8.dp))
            val styles = ButtonStyle.entries
            GlassSegmented(
                listOf(stringResource(R.string.buttons_capsule), stringResource(R.string.buttons_tile), stringResource(R.string.buttons_outline), stringResource(R.string.buttons_flat)),
                styles.indexOf(settings.buttonStyle),
                { vm.setButtonStyle(styles[it]) },
            )
            Spacer(Modifier.size(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                GlassButton({}) { Text(stringResource(R.string.action_ok)) }
                GlassTextButton({}) { Text(stringResource(R.string.action_cancel)) }
                GlassIconButton({}, Icons.TwoTone.Search, null)
            }
        }

        GlassCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.settings_gradients), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.settings_gradients_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                GlassSwitch(settings.gradients, { vm.setGradients(it) })
            }
        }

        GlassCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.settings_simple_glass), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.settings_simple_glass_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                GlassSwitch(settings.simpleGlass, { vm.setSimpleGlass(it) })
            }
            Spacer(Modifier.size(12.dp))
            Text(stringResource(R.string.settings_glass_tint), style = MaterialTheme.typography.titleSmall)
            var tint by remember(settings.glassTint) { mutableStateOf(settings.glassTint) }
            Slider(
                value = tint,
                onValueChange = { tint = it },
                onValueChangeFinished = { vm.setGlassTint(tint) },
                valueRange = 0f..0.8f,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                ),
            )
            Text(stringResource(R.string.settings_glass_tint_body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

        } else {
        val backupMessage by vm.backupMessage.collectAsStateWithLifecycle()
        val backupCtx = androidx.compose.ui.platform.LocalContext.current
        LaunchedEffect(backupMessage) {
            backupMessage?.let {
                android.widget.Toast.makeText(backupCtx, backupCtx.getString(it), android.widget.Toast.LENGTH_LONG).show()
                vm.clearBackupMessage()
            }
        }
        val exportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json"),
        ) { uri -> if (uri != null) vm.exportTo(uri) }
        val importLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
        ) { uri -> if (uri != null) vm.importFrom(uri) }
        GlassCard(Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.settings_backup), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.settings_backup_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.size(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GlassButton({ exportLauncher.launch("filenger-backup.json") }) { Text(stringResource(R.string.backup_export)) }
                GlassTextButton({ importLauncher.launch(arrayOf("application/json", "*/*")) }) { Text(stringResource(R.string.backup_import)) }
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
            Text(stringResource(R.string.trash_auto), style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.size(6.dp))
            val days = listOf(0, 7, 30, 90)
            GlassSegmented(
                listOf(stringResource(R.string.trash_never), stringResource(R.string.trash_days, 7), stringResource(R.string.trash_days, 30), stringResource(R.string.trash_days, 90)),
                days.indexOf(settings.trashDays).coerceAtLeast(0),
                { vm.setTrashDays(days[it]) },
            )
            val trashSize by vm.trashSize.collectAsStateWithLifecycle()
            androidx.compose.runtime.LaunchedEffect(Unit) { vm.loadTrash() }
            Spacer(Modifier.size(6.dp))
            Text(stringResource(R.string.trash_size, formatTrashSize(trashSize)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.size(12.dp))
            GlassButton({ vm.loadTrash(); showTrash = true }) { Text(stringResource(R.string.trash_open)) }
        }
        if (showTrash) TrashDialog(vm, onDismiss = { showTrash = false })

        GlassCard(Modifier.fillMaxWidth()) {
            val thumbSize by vm.thumbSize.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) { vm.loadThumbSize() }
            Text(stringResource(R.string.thumbs_title), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.size(4.dp))
            Text(stringResource(R.string.thumbs_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.size(6.dp))
            Text(stringResource(R.string.thumbs_size, formatTrashSize(thumbSize)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.size(12.dp))
            GlassButton({ vm.clearThumbs() }) { Text(stringResource(R.string.thumbs_clear)) }
        }

        val syncConnections by vm.connectionList.collectAsStateWithLifecycle()
        SyncCard(settings.syncJobs, syncConnections, vm)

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

@Composable
private fun CustomSwatch(cp: com.ai7en.filenger.data.CustomPalette, selected: Boolean, onClick: () -> Unit, onDelete: () -> Unit) {
    val colors = cp.colors.take(3).map { Color(it) }.let { it + it.first() }
    Box {
        Column(
            Modifier.clip(MaterialTheme.shapes.medium).clickable(onClick = onClick).padding(4.dp).widthIn(max = 72.dp),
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
            Text(cp.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        Box(
            Modifier.align(Alignment.TopEnd).size(40.dp).clip(CircleShape).clickable(onClick = onDelete),
            contentAlignment = Alignment.TopEnd,
        ) {
            Box(Modifier.size(22.dp).clip(CircleShape).background(MaterialTheme.colorScheme.errorContainer), contentAlignment = Alignment.Center) {
                Icon(Icons.TwoTone.Close, stringResource(R.string.action_delete), Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onErrorContainer)
            }
        }
    }
}

@Composable
private fun AddSwatch(onClick: () -> Unit) {
    Column(
        Modifier.clip(MaterialTheme.shapes.medium).clickable(onClick = onClick).padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(56.dp).clip(CircleShape).border(1.5.dp, MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.TwoTone.Add, null) }
        Spacer(Modifier.size(6.dp))
        Text(stringResource(R.string.custom_from_image), style = MaterialTheme.typography.labelMedium)
    }
}

private fun formatTrashSize(bytes: Long): String = when {
    bytes >= 1L shl 30 -> "%.1f GB".format(bytes / (1L shl 30).toDouble())
    bytes >= 1L shl 20 -> "%.1f MB".format(bytes / (1L shl 20).toDouble())
    bytes >= 1L shl 10 -> "%.0f KB".format(bytes / 1024.0)
    else -> "$bytes B"
}
