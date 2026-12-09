package com.ai7en.filenger.core.convert

import androidx.annotation.StringRes
import com.ai7en.filenger.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** Конвертер образов. Новые форматы добавляются реализацией этого интерфейса и регистрацией в [ConverterRegistry]. */
interface Converter {
    val id: String

    @get:StringRes
    val labelRes: Int
    val inputExtensions: Set<String>
    val outputExtension: String
    val available: Boolean get() = true

    suspend fun convert(input: File, output: File, onProgress: (Float) -> Unit)
}

class IsoToCsoConverter @Inject constructor() : Converter {
    override val id = "iso2cso"
    override val labelRes = R.string.conv_iso_to_cso
    override val inputExtensions = setOf("iso")
    override val outputExtension = "cso"

    override suspend fun convert(input: File, output: File, onProgress: (Float) -> Unit) =
        withContext(Dispatchers.IO) {
            CsoCodec.compress(input, output, onProgress = {
                ensureActive()
                onProgress(it)
            })
        }
}

class CsoToIsoConverter @Inject constructor() : Converter {
    override val id = "cso2iso"
    override val labelRes = R.string.conv_cso_to_iso
    override val inputExtensions = setOf("cso")
    override val outputExtension = "iso"

    override suspend fun convert(input: File, output: File, onProgress: (Float) -> Unit) =
        withContext(Dispatchers.IO) {
            CsoCodec.decompress(input, output) {
                ensureActive()
                onProgress(it)
            }
        }
}

/**
 * CHD требует нативной библиотеки (libchdr через NDK) — подключим отдельным модулем.
 * Пока заглушка, чтобы формат был виден в интерфейсе.
 */
class ChdConverter @Inject constructor() : Converter {
    override val id = "chd"
    override val labelRes = R.string.conv_chd
    override val inputExtensions = setOf("iso", "cue", "gdi", "chd")
    override val outputExtension = "chd"
    override val available = false

    override suspend fun convert(input: File, output: File, onProgress: (Float) -> Unit) {
        throw UnsupportedOperationException("CHD support is not implemented yet")
    }
}

@Singleton
class ConverterRegistry @Inject constructor(
    isoToCso: IsoToCsoConverter,
    csoToIso: CsoToIsoConverter,
    chd: ChdConverter,
) {
    val all: List<Converter> = listOf(isoToCso, csoToIso, chd)

    fun forExtension(ext: String): List<Converter> = all.filter { ext.lowercase() in it.inputExtensions }
}
