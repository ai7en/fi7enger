package com.ai7en.filenger.widget

import android.content.Context
import android.os.Environment
import android.os.StatFs
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.layout.Row
import androidx.glance.layout.width
import kotlinx.coroutines.flow.first
import dagger.hilt.android.EntryPointAccessors
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.material3.ColorProviders
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.ai7en.filenger.MainActivity
import com.ai7en.filenger.R
import com.ai7en.filenger.ui.browser.formatSize

/** Виджет рабочего стола: свободное место во внутренней памяти; нажатие открывает приложение. */
class StorageWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val stat = runCatching { StatFs(Environment.getExternalStorageDirectory().path) }.getOrNull()
        val total = stat?.let { it.blockSizeLong * it.blockCountLong } ?: 0L
        val free = stat?.let { it.blockSizeLong * it.availableBlocksLong } ?: 0L
        val pinned = runCatching {
            EntryPointAccessors.fromApplication(context, com.ai7en.filenger.di.AppEntryPoint::class.java)
                .settings().settings.first().pinned.sorted().take(4)
        }.getOrDefault(emptyList())
        provideContent {
            GlanceTheme {
                Column(
                    GlanceModifier
                        .fillMaxSize()
                        .background(GlanceTheme.colors.widgetBackground)
                        .cornerRadius(28.dp)
                        .padding(16.dp)
                        .clickable(actionStartActivity<MainActivity>()),
                ) {
                    Text(
                        context.getString(R.string.files_local),
                        style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Medium),
                    )
                    Spacer(GlanceModifier.height(6.dp))
                    if (total > 0) {
                        Text(
                            context.getString(R.string.storage_free, formatSize(free), formatSize(total)),
                            style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 13.sp),
                        )
                        Spacer(GlanceModifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = 1f - free.toFloat() / total,
                            modifier = GlanceModifier.fillMaxWidth(),
                            color = GlanceTheme.colors.primary,
                            backgroundColor = GlanceTheme.colors.secondaryContainer,
                        )
                    }
                    if (pinned.isNotEmpty()) {
                        Spacer(GlanceModifier.height(12.dp))
                        pinned.forEach { path ->
                            Row(
                                GlanceModifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                                    .background(GlanceTheme.colors.secondaryContainer)
                                    .cornerRadius(14.dp)
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .clickable(actionStartActivity<MainActivity>(actionParametersOf(OpenPathKey to path))),
                            ) {
                                Text(
                                    path.trimEnd('/').substringAfterLast('/').ifEmpty { path },
                                    maxLines = 1,
                                    style = TextStyle(color = GlanceTheme.colors.onSecondaryContainer, fontSize = 13.sp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private val OpenPathKey = ActionParameters.Key<String>("open_path")

class StorageWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = StorageWidget()
}
