package com.ai7en.filenger.ui.convert

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ai7en.filenger.R

/** Конвертация выбранного образа: открывается из меню параметров файла. */
@Composable
fun ConvertDialog(path: String, onDismiss: () -> Unit, vm: ConverterViewModel = hiltViewModel(key = "convert-$path")) {
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(path) { vm.setInput(path) }

    Dialog(onDismissRequest = { if (!state.running) onDismiss() }) {
        Column(
            Modifier
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(stringResource(R.string.convert_title), style = MaterialTheme.typography.titleLarge)
            state.input?.let {
                Text(
                    stringResource(R.string.convert_source, it.name),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (state.options.isEmpty()) Text(stringResource(R.string.convert_none))
            state.options.forEach { c ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(c.labelRes), style = MaterialTheme.typography.titleMedium)
                        if (!c.available) Text(
                            stringResource(R.string.convert_unavailable),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Button(onClick = { vm.run(c) }, enabled = c.available && !state.running) {
                        Text(stringResource(R.string.action_convert))
                    }
                }
            }
            if (state.running) LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
            state.resultName?.let { Text(stringResource(R.string.convert_done, it)) }
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Spacer(Modifier.size(2.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss, enabled = !state.running) { Text(stringResource(R.string.action_close)) }
            }
        }
    }
}
