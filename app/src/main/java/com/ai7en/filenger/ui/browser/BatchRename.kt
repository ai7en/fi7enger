package com.ai7en.filenger.ui.browser

import android.content.Context
import android.content.ContextWrapper
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.ai7en.filenger.R
import com.ai7en.filenger.core.fs.VFile
import com.ai7en.filenger.core.fs.extension
import com.ai7en.filenger.data.OperationJournal
import com.ai7en.filenger.ui.components.GlassButton
import com.ai7en.filenger.ui.components.GlassCard
import com.ai7en.filenger.ui.components.GlassDialog
import com.ai7en.filenger.ui.components.GlassTextButton
import com.ai7en.filenger.ui.components.GlassTextField
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class RenamePlan(val file: VFile, val newName: String, val conflict: Boolean)

/**
 * Строит план переименования. Шаблон: {name}, {ext}, {n} (номер с ведущими нулями), {date}.
 * Сначала в имени без расширения применяется «найти → заменить».
 */
fun planRename(files: List<VFile>, find: String, replace: String, pattern: String, existing: Set<String>): List<RenamePlan> {
    val width = files.size.toString().length
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val names = files.mapIndexed { i, f ->
        val ext = if (f.isDir) "" else f.extension()
        val stem = if (ext.isEmpty()) f.name else f.name.removeSuffix(".$ext")
        val replaced = if (find.isEmpty()) stem else stem.replace(find, replace)
        var out = pattern
            .replace("{name}", replaced)
            .replace("{ext}", ext)
            .replace("{n}", (i + 1).toString().padStart(width, '0'))
            .replace("{date}", if (f.modified > 0) fmt.format(Date(f.modified)) else "")
        if (ext.isEmpty()) out = out.trimEnd('.')
        out
    }
    val selectedOld = files.map { it.name }.toSet()
    val dupCount = names.groupingBy { it }.eachCount()
    return files.mapIndexed { i, f ->
        val n = names[i]
        val bad = n.isBlank() || '/' in n || n == "." || n == ".." ||
            (dupCount[n] ?: 0) > 1 ||
            (n != f.name && n in existing && n !in selectedOld)
        RenamePlan(f, n, bad)
    }
}

@Composable
fun BatchRenameDialog(files: List<VFile>, existing: Set<String>, onApply: (List<Pair<VFile, String>>) -> Unit, onDismiss: () -> Unit) {
    var pattern by remember { mutableStateOf("{name}.{ext}") }
    var find by remember { mutableStateOf("") }
    var replace by remember { mutableStateOf("") }
    val plan = remember(files, pattern, find, replace, existing) { planRename(files, find, replace, pattern, existing) }
    val hasConflict = plan.any { it.conflict }
    GlassDialog(onDismiss) {
        Column(Modifier.padding(vertical = 12.dp)) {
            Text(stringResource(R.string.batch_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassTextField(pattern, { pattern = it }, Modifier.fillMaxWidth(), label = stringResource(R.string.batch_pattern))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassTextField(find, { find = it }, Modifier.weight(1f), label = stringResource(R.string.batch_find))
                    GlassTextField(replace, { replace = it }, Modifier.weight(1f), label = stringResource(R.string.batch_replace))
                }
                Text(stringResource(R.string.batch_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            LazyColumn(Modifier.heightIn(max = 260.dp).padding(top = 8.dp)) {
                items(plan, key = { it.file.path }) { p ->
                    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)) {
                        Text(p.file.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "→ " + p.newName,
                            color = if (p.conflict) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (hasConflict) Text(stringResource(R.string.batch_conflict), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                GlassTextButton(onDismiss) { Text(stringResource(R.string.action_cancel)) }
                Spacer(Modifier.size(8.dp))
                GlassButton({ onApply(plan.map { it.file to it.newName }); onDismiss() }, enabled = !hasConflict) { Text(stringResource(R.string.batch_apply)) }
            }
        }
    }
}

@Composable
fun JournalDialog(entries: List<OperationJournal.Entry>, onUndo: (Long) -> Unit, onDismiss: () -> Unit) {
    GlassDialog(onDismiss) {
        Column(Modifier.padding(vertical = 12.dp)) {
            Text(stringResource(R.string.journal_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            if (entries.isEmpty()) {
                Text(stringResource(R.string.journal_empty), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
            } else {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(entries, key = { it.id }) { e ->
                        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(e.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(e.time)),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (e.undone) Text(stringResource(R.string.journal_undone), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            else GlassTextButton({ onUndo(e.id) }) { Text(stringResource(R.string.journal_undo)) }
                        }
                    }
                }
            }
        }
    }
}

/** Плашка «Отменить» после операции; исчезает через несколько секунд. */
@Composable
fun UndoBar(entry: OperationJournal.Entry, onUndo: () -> Unit, onTimeout: () -> Unit, modifier: Modifier = Modifier) {
    LaunchedEffect(entry.id) {
        delay(7000)
        onTimeout()
    }
    GlassCard(modifier, strong = true, contentPadding = 6.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(entry.title, Modifier.padding(start = 12.dp, end = 8.dp))
            GlassTextButton(onUndo) { Text(stringResource(R.string.journal_undo)) }
        }
    }
}

private tailrec fun Context.findActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private const val AUTH = BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL

fun canAuthenticate(ctx: Context): Boolean =
    BiometricManager.from(ctx).canAuthenticate(AUTH) == BiometricManager.BIOMETRIC_SUCCESS

/** Запрос биометрии или кода экрана. [onSuccess] вызывается только после подтверждения. */
fun authenticate(ctx: Context, title: String, onSuccess: () -> Unit) {
    val activity = ctx.findActivity() ?: return
    val prompt = BiometricPrompt(
        activity,
        ContextCompat.getMainExecutor(activity),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
        },
    )
    prompt.authenticate(
        BiometricPrompt.PromptInfo.Builder().setTitle(title).setAllowedAuthenticators(AUTH).build(),
    )
}
