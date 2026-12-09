package com.ai7en.filenger.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.core.content.FileProvider
import com.ai7en.filenger.R
import java.io.File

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
