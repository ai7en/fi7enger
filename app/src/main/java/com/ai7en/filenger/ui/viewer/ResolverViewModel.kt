package com.ai7en.filenger.ui.viewer

import androidx.lifecycle.ViewModel
import com.ai7en.filenger.data.FileResolver
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import javax.inject.Inject

/** Даёт просмотрщикам (изображения, PDF, медиа) локальную копию файла из любой файловой системы. */
@HiltViewModel
class ResolverViewModel @Inject constructor(
    private val resolver: FileResolver,
) : ViewModel() {
    suspend fun local(path: String): File = resolver.local(path)
}
