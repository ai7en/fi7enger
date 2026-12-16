package com.ai7en.filenger.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.core.content.FileProvider
import com.ai7en.filenger.R
import java.io.File

/** «Поделиться»: отправка одного или нескольких локальных файлов в другое приложение. */
fun shareFiles(context: Context, files: List<File>) {
    if (files.isEmpty()) return
    val map = MimeTypeMap.getSingleton()
    val mimes = files.map { map.getMimeTypeFromExtension(it.extension.lowercase()) ?: "*/*" }
    val mime = when {
        mimes.distinct().size == 1 -> mimes[0]
        mimes.map { it.substringBefore('/') }.distinct().size == 1 -> mimes[0].substringBefore('/') + "/*"
        else -> "*/*"
    }
    val uris = ArrayList(files.map { FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", it) })
    val send = if (uris.size == 1) {
        Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris[0])
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
    }
    send.setType(mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    try {
        context.startActivity(Intent.createChooser(send, context.getString(R.string.share_chooser)))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, R.string.open_with_none, Toast.LENGTH_SHORT).show()
    }
}

/** «Открыть с помощью»: системный выбор приложения для локального файла. */
fun openWith(context: Context, file: File) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase()) ?: "*/*"
    val view = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, mime)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    try {
        context.startActivity(Intent.createChooser(view, context.getString(R.string.open_with_chooser)))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, R.string.open_with_none, Toast.LENGTH_SHORT).show()
    }
}

/** Приложения, которые согласны открыть этот файл (кроме самого Filenger): кандидаты в эмуляторы. */
fun viewers(context: Context, file: File): List<android.content.pm.ResolveInfo> {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase()) ?: "application/octet-stream"
    val view = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime)
    return context.packageManager.queryIntentActivities(view, 0)
        .filter { it.activityInfo.packageName != context.packageName }
        .distinctBy { it.activityInfo.packageName }
}

/** Открывает файл именно в указанном приложении; false, если оно не смогло его принять. */
fun openInPackage(context: Context, file: File, pkg: String): Boolean {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase()) ?: "application/octet-stream"
    val view = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, mime)
        .setPackage(pkg)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    return try {
        context.startActivity(view)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}
