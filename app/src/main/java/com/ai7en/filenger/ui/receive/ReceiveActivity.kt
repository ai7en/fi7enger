package com.ai7en.filenger.ui.receive

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.twotone.Folder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.ai7en.filenger.R
import com.ai7en.filenger.ui.components.GlassBackground
import com.ai7en.filenger.ui.components.GlassButton
import com.ai7en.filenger.ui.components.GlassCard
import com.ai7en.filenger.ui.components.GlassTextButton
import com.ai7en.filenger.ui.components.Icon
import com.ai7en.filenger.ui.settings.SettingsViewModel
import com.ai7en.filenger.ui.theme.FilengerTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Принимает файлы и текст из «Поделиться» других приложений и сохраняет их в выбранную папку. */
@AndroidEntryPoint
class ReceiveActivity : ComponentActivity() {
    private val settingsViewModel: SettingsViewModel by viewModels()

    private fun incomingUris(): List<Uri> {
        val i = intent ?: return emptyList()
        val list = ArrayList<Uri>()
        @Suppress("DEPRECATION")
        when (i.action) {
            Intent.ACTION_SEND ->
                (if (Build.VERSION.SDK_INT >= 33) i.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java) else i.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))?.let { list += it }
            Intent.ACTION_SEND_MULTIPLE ->
                (if (Build.VERSION.SDK_INT >= 33) i.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java) else i.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM))?.let { list += it }
        }
        if (list.isEmpty()) i.clipData?.let { c: ClipData -> for (n in 0 until c.itemCount) c.getItemAt(n).uri?.let { list += it } }
        return list
    }

    private fun displayName(uri: Uri): String {
        runCatching {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0)?.let { n -> if (n.isNotBlank()) return n.replace('/', '_') }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { null } ?: "file"
    }

    private fun unique(dir: File, name: String): File {
        var f = File(dir, name)
        if (!f.exists()) return f
        val dot = name.lastIndexOf('.').takeIf { it > 0 }
        val stem = dot?.let { name.substring(0, it) } ?: name
        val ext = dot?.let { name.substring(it) } ?: ""
        var n = 1
        while (f.exists()) f = File(dir, "$stem ($n)$ext").also { n++ }
        return f
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val uris = incomingUris()
        val text = intent?.getStringExtra(Intent.EXTRA_TEXT)?.takeIf { uris.isEmpty() }
        val count = if (uris.isNotEmpty()) uris.size else if (text != null) 1 else 0
        if (count == 0) { finish(); return }
        val hasAccess = Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager()
        val start = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).takeIf { it.isDirectory }
            ?: Environment.getExternalStorageDirectory()
        val root = Environment.getExternalStorageDirectory()

        setContent {
            val settings by settingsViewModel.settings.collectAsStateWithLifecycle()
            FilengerTheme(settings) {
                GlassBackground {
                    var dir by remember { mutableStateOf(start) }
                    var busy by remember { mutableStateOf(false) }
                    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp), verticalArrangement = Arrangement.Center) {
                        GlassCard(Modifier.fillMaxWidth(), strong = true) {
                            Text(stringResource(R.string.receive_title), style = MaterialTheme.typography.titleLarge)
                            Text(stringResource(R.string.receive_body, count), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.size(8.dp))
                            if (!hasAccess) {
                                Text(stringResource(R.string.receive_need_access))
                                Spacer(Modifier.size(8.dp))
                                GlassButton({
                                    startActivity(Intent(this@ReceiveActivity, com.ai7en.filenger.MainActivity::class.java))
                                    finish()
                                }) { Text(stringResource(R.string.app_name)) }
                            } else {
                                Text(dir.absolutePath, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                val subs = remember(dir) {
                                    dir.listFiles { f -> f.isDirectory && !f.name.startsWith(".") }?.sortedBy { it.name.lowercase() } ?: emptyList()
                                }
                                LazyColumn(Modifier.heightIn(max = 320.dp).padding(vertical = 4.dp)) {
                                    if (dir != root && dir.parentFile != null) item {
                                        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { dir = dir.parentFile!! }.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text("..", style = MaterialTheme.typography.bodyLarge)
                                        }
                                    }
                                    items(subs, key = { it.path }) { d ->
                                        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { dir = d }.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.TwoTone.Folder, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
                                            Spacer(Modifier.size(12.dp))
                                            Text(d.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                                Spacer(Modifier.size(8.dp))
                                if (busy) {
                                    CircularProgressIndicator()
                                } else {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                                        GlassTextButton({ finish() }) { Text(stringResource(R.string.action_cancel)) }
                                        Spacer(Modifier.size(8.dp))
                                        GlassButton({
                                            busy = true
                                            val target = dir
                                            lifecycleScope.launch {
                                                val result = withContext(Dispatchers.IO) {
                                                    runCatching {
                                                        var saved = 0
                                                        if (uris.isNotEmpty()) {
                                                            for (u in uris) {
                                                                val out = unique(target, displayName(u))
                                                                contentResolver.openInputStream(u)!!.use { i -> out.outputStream().use { o -> i.copyTo(o) } }
                                                                saved++
                                                            }
                                                        } else {
                                                            unique(target, getString(R.string.receive_text_name)).writeText(text ?: "")
                                                            saved = 1
                                                        }
                                                        saved
                                                    }
                                                }
                                                result.onSuccess { Toast.makeText(this@ReceiveActivity, getString(R.string.receive_done, it), Toast.LENGTH_SHORT).show(); finish() }
                                                    .onFailure { busy = false; Toast.makeText(this@ReceiveActivity, getString(R.string.receive_failed, it.message ?: ""), Toast.LENGTH_LONG).show() }
                                            }
                                        }) { Text(stringResource(R.string.receive_here)) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
