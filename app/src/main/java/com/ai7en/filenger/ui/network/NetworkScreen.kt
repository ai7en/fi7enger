package com.ai7en.filenger.ui.network

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import com.ai7en.filenger.ui.components.glassSource
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.twotone.Add
import androidx.compose.material.icons.twotone.Cloud
import androidx.compose.material.icons.twotone.Delete
import androidx.compose.material.icons.twotone.Lan
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import com.ai7en.filenger.ui.components.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ai7en.filenger.R
import com.ai7en.filenger.ui.components.GlassIconButton
import com.ai7en.filenger.data.ConnType
import com.ai7en.filenger.data.ConnectionEntity
import com.ai7en.filenger.ui.components.GlassAlertDialog
import com.ai7en.filenger.ui.components.GlassChip
import com.ai7en.filenger.ui.components.GlassTextField
import com.ai7en.filenger.ui.components.GlassTextButton
import com.ai7en.filenger.ui.components.GlassButton
import com.ai7en.filenger.ui.components.GlassCard
import com.ai7en.filenger.ui.components.StatusBarGlass
import com.ai7en.filenger.ui.components.GlassDialog

@Composable
fun NetworkScreen(onConnected: () -> Unit, vm: NetworkViewModel = hiltViewModel()) {
    val connections by vm.connections.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<ConnectionEntity?>(null) }

    val density = LocalDensity.current
    var topBarHeight by remember { mutableStateOf(0.dp) }

    Box(Modifier.fillMaxSize()) {
        val listTop = topBarHeight + 8.dp
        if (connections.isEmpty()) {
            GlassCard(Modifier.fillMaxWidth().padding(top = listTop).padding(horizontal = 16.dp)) {
                Text(stringResource(R.string.network_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize().glassSource(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = listTop, bottom = 180.dp),
            ) {
                items(connections, key = { it.id }) { c ->
                        GlassCard(
                            Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            blur = false,
                            onClick = { vm.connect(c, onConnected) },
                            onLongClick = { editing = c },
                            contentPadding = 12.dp,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    if (c.type == ConnType.SMB) Icons.TwoTone.Lan else Icons.TwoTone.Cloud,
                                    null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp),
                                )
                                Spacer(Modifier.size(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(c.name, maxLines = 1)
                                    Text(
                                        "${c.type} · ${c.host}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                                GlassIconButton({ vm.delete(c) }, Icons.TwoTone.Delete, stringResource(R.string.action_delete), tint = MaterialTheme.colorScheme.error)
                            }
                        }
                }
            }
        }

        StatusBarGlass(topBarHeight, Modifier.align(Alignment.TopCenter))
        Column(
            Modifier
                .align(Alignment.TopCenter)
                .onSizeChanged { topBarHeight = with(density) { it.height.toDp() } }
                .statusBarsPadding()
                .padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.size(8.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.network_title), style = MaterialTheme.typography.titleLarge)
            }
        }

        GlassCard(
            Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 110.dp),
            shape = CircleShape,
            strong = true,
            onClick = { editing = ConnectionEntity(name = "", type = ConnType.FTP, host = "", port = 21, user = "", password = "") },
            contentPadding = 14.dp,
        ) { Icon(Icons.TwoTone.Add, stringResource(R.string.action_add)) }

        if (busy) CircularProgressIndicator(Modifier.align(Alignment.Center))
    }

    editing?.let { e ->
        ConnectionDialog(
            initial = e,
            onDismiss = { editing = null },
            onSave = { vm.save(it); editing = null },
        )
    }
    error?.let {
        GlassAlertDialog(
            onDismissRequest = vm::dismissError,
            text = { Text(it) },
            confirmButton = { GlassButton(vm::dismissError) { Text(stringResource(R.string.action_ok)) } },
        )
    }
}

private fun defaultPort(type: String) = when (type) {
    ConnType.FTPS -> 990
    ConnType.SMB -> 445
    ConnType.SFTP -> 22
    ConnType.WEBDAV -> 443
    else -> 21
}

@Composable
private fun ConnectionDialog(initial: ConnectionEntity, onDismiss: () -> Unit, onSave: (ConnectionEntity) -> Unit) {
    var name by remember { mutableStateOf(initial.name) }
    var type by remember { mutableStateOf(initial.type) }
    var host by remember { mutableStateOf(initial.host) }
    var port by remember { mutableStateOf(initial.port.toString()) }
    var user by remember { mutableStateOf(initial.user) }
    var password by remember { mutableStateOf(initial.password) }
    var share by remember { mutableStateOf(initial.share) }
    var domain by remember { mutableStateOf(initial.domain) }

    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.network_new)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        ConnType.FTP to R.string.type_ftp,
                        ConnType.FTPS to R.string.type_ftps,
                        ConnType.SFTP to R.string.type_sftp,
                        ConnType.SMB to R.string.type_smb,
                        ConnType.WEBDAV to R.string.type_webdav,
                    ).forEach { (t, label) ->
                        GlassChip(
                            selected = type == t,
                            onClick = {
                                type = t
                                port = defaultPort(t).toString()
                            },
                            label = stringResource(label),
                        )
                    }
                }
                GlassTextField(name, { name = it }, Modifier.fillMaxWidth(), label = stringResource(R.string.field_name))
                GlassTextField(
                    host, { host = it }, Modifier.fillMaxWidth(),
                    label = stringResource(if (type == ConnType.WEBDAV) R.string.field_url else R.string.field_host),
                )
                if (type == ConnType.SMB) {
                    GlassTextField(share, { share = it }, Modifier.fillMaxWidth(), label = stringResource(R.string.field_share))
                    GlassTextField(domain, { domain = it }, Modifier.fillMaxWidth(), label = stringResource(R.string.field_domain))
                } else if (type != ConnType.WEBDAV) {
                    GlassTextField(port, { port = it.filter(Char::isDigit) }, Modifier.fillMaxWidth(), label = stringResource(R.string.field_port))
                }
                GlassTextField(user, { user = it }, Modifier.fillMaxWidth(), label = stringResource(R.string.field_user))
                GlassTextField(
                    password,
                    { password = it },
                    Modifier.fillMaxWidth(),
                    label = stringResource(R.string.field_password),
                    visualTransformation = PasswordVisualTransformation(),
                )
            }
        },
        confirmButton = {
            GlassButton({
                if (host.isNotBlank() && (type != ConnType.SMB || share.isNotBlank())) {
                    onSave(
                        initial.copy(
                            name = name.ifBlank { host },
                            type = type,
                            host = host.trim(),
                            port = port.toIntOrNull() ?: defaultPort(type),
                            user = user,
                            password = password,
                            share = share.trim(),
                            domain = domain.trim(),
                        ),
                    )
                }
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { GlassTextButton(onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
