package com.ai7en.filenger.ui

import android.net.Uri
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.twotone.Cloud
import androidx.compose.material.icons.twotone.Folder
import androidx.compose.material.icons.twotone.Settings
import com.ai7en.filenger.ui.components.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.ai7en.filenger.R
import com.ai7en.filenger.ui.browser.BrowserScreen
import com.ai7en.filenger.ui.components.GlassBackground
import com.ai7en.filenger.ui.components.GlassCard
import com.ai7en.filenger.ui.components.GlassPill
import com.ai7en.filenger.ui.editor.EditorScreen
import com.ai7en.filenger.ui.media.MediaScreen
import com.ai7en.filenger.ui.network.NetworkScreen
import com.ai7en.filenger.ui.settings.SettingsScreen
import com.ai7en.filenger.ui.viewer.ImageScreen
import com.ai7en.filenger.ui.viewer.PdfScreen

private object Routes {
    const val BROWSER = "browser"
    const val NETWORK = "network"
    const val SETTINGS = "settings"
    const val EDITOR = "editor"
    const val MEDIA = "media"
    const val IMAGE = "image"
    const val PDF = "pdf"
}

private data class NavItem(val route: String, val label: Int, val icon: ImageVector)

private val navItems = listOf(
    NavItem(Routes.BROWSER, R.string.nav_files, Icons.TwoTone.Folder),
    NavItem(Routes.NETWORK, R.string.nav_network, Icons.TwoTone.Cloud),
    NavItem(Routes.SETTINGS, R.string.nav_settings, Icons.TwoTone.Settings),
)

@Composable
fun FilengerRoot(startRoute: String? = null, onRouteHandled: () -> Unit = {}) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route?.substringBefore('/')

    fun go(route: String) = nav.navigate(route) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

    LaunchedEffect(startRoute) {
        val target = when (startRoute) {
            "network" -> Routes.NETWORK
            "settings" -> Routes.SETTINGS
            else -> null
        }
        if (target != null) go(target)
        if (startRoute != null) onRouteHandled()
    }

    GlassBackground {
        NavHost(
            nav,
            startDestination = Routes.BROWSER,
            modifier = Modifier.fillMaxSize(),
            enterTransition = { fadeIn(tween(220)) + scaleIn(tween(220), initialScale = 0.96f) },
            exitTransition = { fadeOut(tween(160)) },
            popEnterTransition = { fadeIn(tween(220)) + scaleIn(tween(220), initialScale = 0.96f) },
            popExitTransition = { fadeOut(tween(200)) + scaleOut(tween(200), targetScale = 0.92f) },
        ) {
            composable(Routes.BROWSER) {
                BrowserScreen(
                    onOpenEditor = { nav.navigate("${Routes.EDITOR}/${Uri.encode(it)}") },
                    onOpenMedia = { nav.navigate("${Routes.MEDIA}/${Uri.encode(it)}") },
                    onOpenImage = { nav.navigate("${Routes.IMAGE}/${Uri.encode(it)}") },
                    onOpenPdf = { nav.navigate("${Routes.PDF}/${Uri.encode(it)}") },
                )
            }
            composable(Routes.NETWORK) { NetworkScreen(onConnected = { go(Routes.BROWSER) }) }
            composable(Routes.SETTINGS) { SettingsScreen() }
            composable("${Routes.EDITOR}/{path}") { entry ->
                EditorScreen(entry.arguments?.getString("path").orEmpty(), onBack = { nav.popBackStack() })
            }
            composable("${Routes.MEDIA}/{path}") { entry ->
                MediaScreen(entry.arguments?.getString("path").orEmpty(), onBack = { nav.popBackStack() })
            }
            composable("${Routes.IMAGE}/{path}") { entry ->
                ImageScreen(entry.arguments?.getString("path").orEmpty(), onBack = { nav.popBackStack() })
            }
            composable("${Routes.PDF}/{path}") { entry ->
                PdfScreen(entry.arguments?.getString("path").orEmpty(), onBack = { nav.popBackStack() })
            }
        }

        ConflictHost()
        if (currentRoute in navItems.map { it.route }) {
            TaskBar(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 84.dp))
            GlassCard(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 12.dp),
                shape = CircleShape,
                strong = true,
                contentPadding = 6.dp,
            ) {
                Row {
                    navItems.forEach { item ->
                        val selected = currentRoute == item.route
                        GlassPill(selected = selected, onClick = { go(item.route) }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    item.icon,
                                    stringResource(item.label),
                                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(24.dp),
                                )
                                if (selected) {
                                    Spacer(Modifier.size(6.dp))
                                    Text(stringResource(item.label), style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
