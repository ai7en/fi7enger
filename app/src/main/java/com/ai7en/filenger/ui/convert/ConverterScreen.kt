package com.ai7en.filenger.ui.convert

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ai7en.filenger.R
import com.ai7en.filenger.ui.components.GlassCard

@Composable
fun ConverterScreen(initialPath: String?, vm: ConverterViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(initialPath) { vm.setInput(initialPath) }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Spacer(Modifier.size(4.dp))
        GlassCard(Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.convert_title), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.size(4.dp))
            Text(
                stringResource(R.string.convert_formats),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        val input = state.input
        if (input == null) {
            GlassCard(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.convert_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            GlassCard(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.convert_source, input.name))
            }
            if (state.options.isEmpty()) {
                GlassCard(Modifier.fillMaxWidth()) { Text(stringResource(R.string.convert_none)) }
            }
            state.options.forEach { c ->
                GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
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
            }
            if (state.running) {
                GlassCard(Modifier.fillMaxWidth()) {
                    LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
                }
            }
            state.resultName?.let {
                GlassCard(Modifier.fillMaxWidth(), strong = true) { Text(stringResource(R.string.convert_done, it)) }
            }
            state.error?.let {
                GlassCard(Modifier.fillMaxWidth()) { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        }
        Spacer(Modifier.size(120.dp))
    }
}
