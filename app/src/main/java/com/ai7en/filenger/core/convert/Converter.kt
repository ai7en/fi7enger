package com.ai7en.filenger.core.convert

import android.content.Context
import androidx.annotation.StringRes
import com.ai7en.filenger.R
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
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

private fun chdError(context: Context, code: Int): Exception = when (code) {
    ChdNative.ERR_CANCELLED -> CancellationException()
    ChdNative.ERR_FORMAT -> IllegalArgumentException(context.getString(R.string.chd_err_format))
    ChdNative.ERR_UNSUPPORTED -> IllegalArgumentException(context.getString(R.string.chd_err_unsupported))
    ChdNative.ERR_CORRUPT -> IllegalStateException(context.getString(R.string.chd_err_corrupt))
    ChdNative.ERR_IO -> java.io.IOException(context.getString(R.string.chd_err_io))
    else -> IllegalStateException(context.getString(R.string.chd_err_other, code))
}

private suspend fun progressListener(onProgress: (Float) -> Unit): ChdProgress {
    val job = currentCoroutineContext()[Job]
    return ChdProgress { done, total ->
        if (total > 0) onProgress((done.toDouble() / total).toFloat().coerceIn(0f, 1f))
        job?.isActive != false
    }
}

/** ISO → CHD (DVD/UMD, кодек zlib). */
class IsoToChdConverter @Inject constructor(@ApplicationContext private val context: Context) : Converter {
    override val id = "iso2chd"
    override val labelRes = R.string.conv_iso_to_chd
    override val inputExtensions = setOf("iso")
    override val outputExtension = "chd"

    override suspend fun convert(input: File, output: File, onProgress: (Float) -> Unit) =
        withContext(Dispatchers.IO) {
            val rc = ChdNative.createDvd(input.absolutePath, output.absolutePath, progressListener(onProgress))
            if (rc != ChdNative.OK) throw chdError(context, rc)
        }
}

/** CUE + BIN → CHD (CD, кодек cdzl). Секторы по 2352 байта: MODE1/2352, MODE2/2352, AUDIO. */
class CueToChdConverter @Inject constructor(@ApplicationContext private val context: Context) : Converter {
    override val id = "cue2chd"
    override val labelRes = R.string.conv_cue_to_chd
    override val inputExtensions = setOf("cue")
    override val outputExtension = "chd"

    override suspend fun convert(input: File, output: File, onProgress: (Float) -> Unit) =
        withContext(Dispatchers.IO) {
            val dir = input.absoluteFile.parentFile
            fun resolve(name: String): File {
                val plain = File(dir, name.replace('\\', '/'))
                if (plain.isFile) return plain
                // Регистр имён в CUE часто не совпадает с реальным.
                val base = plain.name
                return dir.listFiles()?.firstOrNull { it.isFile && it.name.equals(base, ignoreCase = true) }
                    ?: throw java.io.FileNotFoundException(context.getString(R.string.chd_err_missing, base))
            }
            val tracks = try {
                CueSheet.parse(input.readText()) { name ->
                    val f = resolve(name)
                    if (f.length() % 2352L != 0L) throw CueException(context.getString(R.string.chd_err_sector, f.name))
                    (f.length() / 2352).toInt()
                }
            } catch (e: CueException) {
                throw IllegalArgumentException(
                    if (e.message?.startsWith("Unsupported") == true) context.getString(R.string.chd_err_mode, e.message) else e.message,
                )
            }
            val rc = ChdNative.createCd(
                paths = tracks.map { resolve(it.fileName).absolutePath }.toTypedArray(),
                types = tracks.map { it.type }.toIntArray(),
                offsets = tracks.map { it.offsetFrames }.toIntArray(),
                counts = tracks.map { it.frameCount }.toIntArray(),
                chd = output.absolutePath,
                listener = progressListener(onProgress),
            )
            if (rc != ChdNative.OK) throw chdError(context, rc)
        }
}

/** CHD → ISO (DVD/UMD) или BIN + CUE (CD). Результат кладётся рядом с исходным файлом. */
class ChdToImageConverter @Inject constructor(@ApplicationContext private val context: Context) : Converter {
    override val id = "chd2img"
    override val labelRes = R.string.conv_chd_to_image
    override val inputExtensions = setOf("chd")
    override val outputExtension = "iso"

    override suspend fun convert(input: File, output: File, onProgress: (Float) -> Unit) =
        withContext(Dispatchers.IO) {
            // Расширение выберет сам распаковщик (iso или bin+cue), поэтому проверяем занятость всех трёх имён.
            val dir = output.parentFile
            val stem = output.nameWithoutExtension
            var base = File(dir, stem)
            var n = 1
            fun busy(b: File) = listOf("iso", "bin", "cue").any { File(b.path + "." + it).exists() }
            while (busy(base)) base = File(dir, "$stem ($n)").also { n++ }
            val kind = IntArray(1)
            val rc = ChdNative.extract(input.absolutePath, base.absolutePath, kind, progressListener(onProgress))
            if (rc != ChdNative.OK) throw chdError(context, rc)
        }
}

@Singleton
class ConverterRegistry @Inject constructor(
    isoToCso: IsoToCsoConverter,
    csoToIso: CsoToIsoConverter,
    isoToChd: IsoToChdConverter,
    cueToChd: CueToChdConverter,
    chdToImage: ChdToImageConverter,
) {
    val all: List<Converter> = listOf(isoToCso, csoToIso, isoToChd, cueToChd, chdToImage)

    fun forExtension(ext: String): List<Converter> = all.filter { ext.lowercase() in it.inputExtensions }
}
