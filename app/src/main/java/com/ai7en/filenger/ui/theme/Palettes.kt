package com.ai7en.filenger.ui.theme

import androidx.compose.ui.graphics.Color
import com.ai7en.filenger.data.PaletteId

/** Цветовая гамма: акценты и цвета размытых пятен фона для светлой и тёмной тем. */
data class PaletteSpec(
    val primaryDark: Color,
    val primaryLight: Color,
    val secondaryDark: Color,
    val secondaryLight: Color,
    val blobsDark: List<Color>,
    val blobsLight: List<Color>,
    val bgDark: Color,
    val bgLight: Color,
)

object Palettes {
    private val Aurora = PaletteSpec(
        primaryDark = Color(0xFF8AB4FF), primaryLight = Color(0xFF2F6BFF),
        secondaryDark = Color(0xFFB9A7FF), secondaryLight = Color(0xFF7A5BFF),
        blobsDark = listOf(Color(0xFF4C6FFF), Color(0xFF9A6BFF), Color(0xFF22D3C5)),
        blobsLight = listOf(Color(0xFF7FA2FF), Color(0xFFC4A8FF), Color(0xFF8FE8DD)),
        bgDark = Color(0xFF0B1020), bgLight = Color(0xFFEAF1FF),
    )
    private val Sunset = PaletteSpec(
        primaryDark = Color(0xFFFFA26B), primaryLight = Color(0xFFE8590C),
        secondaryDark = Color(0xFFFF7BAC), secondaryLight = Color(0xFFC2255C),
        blobsDark = listOf(Color(0xFFFF7A45), Color(0xFFFF4D8D), Color(0xFFB44CFF)),
        blobsLight = listOf(Color(0xFFFFB38A), Color(0xFFFF9CC0), Color(0xFFD2A8FF)),
        bgDark = Color(0xFF1A0E14), bgLight = Color(0xFFFFF1EA),
    )
    private val Mint = PaletteSpec(
        primaryDark = Color(0xFF6EE7B7), primaryLight = Color(0xFF0E9F6E),
        secondaryDark = Color(0xFF5EEAD4), secondaryLight = Color(0xFF0D9488),
        blobsDark = listOf(Color(0xFF10B981), Color(0xFF06B6D4), Color(0xFF3B82F6)),
        blobsLight = listOf(Color(0xFF86EFAC), Color(0xFF7DD3FC), Color(0xFFA5B4FC)),
        bgDark = Color(0xFF08161A), bgLight = Color(0xFFE9FBF4),
    )
    private val Rose = PaletteSpec(
        primaryDark = Color(0xFFFF9EC4), primaryLight = Color(0xFFD6336C),
        secondaryDark = Color(0xFFE0A3FF), secondaryLight = Color(0xFF9C36B5),
        blobsDark = listOf(Color(0xFFFF4D8D), Color(0xFFC04CFF), Color(0xFFFF9A62)),
        blobsLight = listOf(Color(0xFFFFB3D1), Color(0xFFE3B5FF), Color(0xFFFFD0A8)),
        bgDark = Color(0xFF1A0B17), bgLight = Color(0xFFFFEEF5),
    )
    private val Mono = PaletteSpec(
        primaryDark = Color(0xFFE0E0E0), primaryLight = Color(0xFF2B2B2B),
        secondaryDark = Color(0xFFB0B0B0), secondaryLight = Color(0xFF555555),
        blobsDark = listOf(Color(0xFF6B6B6B), Color(0xFF9A9A9A), Color(0xFF454545)),
        blobsLight = listOf(Color(0xFFBDBDBD), Color(0xFFE0E0E0), Color(0xFF9E9E9E)),
        bgDark = Color(0xFF0E0E0E), bgLight = Color(0xFFF1F1F1),
    )

    /** Для [PaletteId.Dynamic] возвращает Aurora — реальные цвета берутся из Material You в теме. */
    fun spec(id: PaletteId): PaletteSpec = when (id) {
        PaletteId.Aurora, PaletteId.Dynamic, PaletteId.Custom -> Aurora
        PaletteId.Sunset -> Sunset
        PaletteId.Mint -> Mint
        PaletteId.Rose -> Rose
        PaletteId.Mono -> Mono
    }

    fun preview(id: PaletteId, dark: Boolean): List<Color> =
        spec(id).let { if (dark) it.blobsDark else it.blobsLight }
}
