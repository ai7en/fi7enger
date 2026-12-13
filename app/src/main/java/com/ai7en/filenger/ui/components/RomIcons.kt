package com.ai7en.filenger.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** Значки и цвета для образов игр старых консолей: силуэт консоли или геймпада, отверстия — экран и кнопки. */
object RomIcons {
    class Look(val icon: ImageVector, val tint: Color)

    private val gb by lazy {
        vector("RomGameBoy") {
            rrect(5f, 2f, 14f, 20f, 2.2f)
            rrect(7.2f, 4.2f, 9.6f, 7.6f, 0.9f)
            plus(9f, 16.7f, 4.4f, 1.4f)
            circle(13.8f, 17.8f, 1.05f)
            circle(16.2f, 15.6f, 1.05f)
        }
    }
    private val gba by lazy {
        vector("RomGameBoyAdvance") {
            rrect(1f, 7f, 22f, 10f, 4.6f)
            rrect(7.2f, 8.6f, 9.6f, 6.8f, 0.9f)
            plus(4.3f, 12f, 3.4f, 1.1f)
            circle(20.7f, 10.9f, 0.95f)
            circle(18.9f, 13.1f, 0.95f)
        }
    }
    private val nes by lazy {
        vector("RomNes") {
            rrect(1f, 7f, 22f, 10f, 2f)
            plus(5.8f, 12f, 5f, 1.6f)
            rrect(9.1f, 13.4f, 2.6f, 1.2f, 0.6f)
            rrect(12.3f, 13.4f, 2.6f, 1.2f, 0.6f)
            circle(16.8f, 12f, 1.45f)
            circle(19.6f, 12f, 1.45f)
        }
    }
    private val snes by lazy {
        vector("RomSnes") {
            rrect(1f, 7f, 22f, 10f, 5f)
            plus(6f, 12f, 5f, 1.6f)
            rrect(9.4f, 12.7f, 2.3f, 1.1f, 0.55f)
            rrect(12.3f, 12.7f, 2.3f, 1.1f, 0.55f)
            circle(18f, 9.9f, 1f)
            circle(18f, 14.1f, 1f)
            circle(15.9f, 12f, 1f)
            circle(20.1f, 12f, 1f)
        }
    }
    private val genesis by lazy {
        vector("RomGenesis") {
            // Трёхкнопочный геймпад Mega Drive: плоский верх, снизу две «ручки» и выемка посередине.
            moveTo(5f, 7f)
            lineTo(19f, 7f)
            quadTo(23f, 7f, 23f, 11f)
            lineTo(23f, 13f)
            quadTo(23f, 17.5f, 19.5f, 17.5f)
            quadTo(16.5f, 17.5f, 15f, 15.2f)
            lineTo(9f, 15.2f)
            quadTo(7.5f, 17.5f, 4.5f, 17.5f)
            quadTo(1f, 17.5f, 1f, 13f)
            lineTo(1f, 11f)
            quadTo(1f, 7f, 5f, 7f)
            close()
            plus(6f, 11.8f, 5f, 1.6f)
            rrect(10.8f, 9f, 2.4f, 1.1f, 0.55f)
            circle(14.2f, 12.9f, 1.1f)
            circle(17.2f, 11.9f, 1.1f)
            circle(20.2f, 10.9f, 1.1f)
        }
    }

    private val looks by lazy {
        mapOf(
            "gb" to Look(gb, Color(0xFFA3C95B)),
            "gbc" to Look(gb, Color(0xFFFF8AD8)),
            "gba" to Look(gba, Color(0xFF7C8CFF)),
            "nes" to Look(nes, Color(0xFFE85D4A)),
            "smc" to Look(snes, Color(0xFF9B7BE8)),
            "sfc" to Look(snes, Color(0xFF9B7BE8)),
            "gen" to Look(genesis, Color(0xFF45C4E8)),
            "md" to Look(genesis, Color(0xFF45C4E8)),
            "smd" to Look(genesis, Color(0xFF45C4E8)),
        )
    }

    fun forExtension(ext: String): Look? = looks[ext]

    private fun vector(name: String, build: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd, pathBuilder = build)
        }.build()

    private fun PathBuilder.rrect(x: Float, y: Float, w: Float, h: Float, r: Float) {
        moveTo(x + r, y)
        lineTo(x + w - r, y)
        arcTo(r, r, 0f, false, true, x + w, y + r)
        lineTo(x + w, y + h - r)
        arcTo(r, r, 0f, false, true, x + w - r, y + h)
        lineTo(x + r, y + h)
        arcTo(r, r, 0f, false, true, x, y + h - r)
        lineTo(x, y + r)
        arcTo(r, r, 0f, false, true, x + r, y)
        close()
    }

    private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
        moveTo(cx - r, cy)
        arcTo(r, r, 0f, true, true, cx + r, cy)
        arcTo(r, r, 0f, true, true, cx - r, cy)
        close()
    }

    /** Крестовина: [len] — общий размер, [arm] — толщина перекладины. */
    private fun PathBuilder.plus(cx: Float, cy: Float, len: Float, arm: Float) {
        val h = len / 2
        val t = arm / 2
        moveTo(cx - t, cy - h)
        lineTo(cx + t, cy - h)
        lineTo(cx + t, cy - t)
        lineTo(cx + h, cy - t)
        lineTo(cx + h, cy + t)
        lineTo(cx + t, cy + t)
        lineTo(cx + t, cy + h)
        lineTo(cx - t, cy + h)
        lineTo(cx - t, cy + t)
        lineTo(cx - h, cy + t)
        lineTo(cx - h, cy - t)
        lineTo(cx - t, cy - t)
        close()
    }
}
