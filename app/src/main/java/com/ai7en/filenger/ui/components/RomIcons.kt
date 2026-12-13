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
            circle(14.4f, 17.6f, 1.05f)
            circle(16.9f, 16.2f, 1.05f)
        }
    }
    private val gba by lazy {
        vector("RomGameBoyAdvance") {
            rrect(1f, 6f, 22f, 12f, 3.2f)
            rrect(7f, 8f, 10f, 8f, 0.9f)
            plus(4f, 12f, 3.6f, 1.2f)
            circle(20f, 11f, 1.05f)
            circle(18.2f, 13.4f, 1.05f)
        }
    }
    private val nes by lazy {
        vector("RomNes") {
            rrect(1f, 7f, 22f, 10f, 2f)
            plus(5.8f, 12f, 5f, 1.6f)
            rrect(9.6f, 13.2f, 2.6f, 1.2f, 0.6f)
            rrect(12.8f, 13.2f, 2.6f, 1.2f, 0.6f)
            circle(17.6f, 12.6f, 1.45f)
            circle(20.4f, 12.6f, 1.45f)
        }
    }
    private val snes by lazy {
        vector("RomSnes") {
            rrect(1f, 7f, 22f, 10f, 5f)
            plus(6.6f, 12f, 5f, 1.6f)
            rrect(9.6f, 12.7f, 2.3f, 1.1f, 0.55f)
            rrect(12.3f, 12.7f, 2.3f, 1.1f, 0.55f)
            circle(18f, 9.9f, 1f)
            circle(18f, 14.1f, 1f)
            circle(15.9f, 12f, 1f)
            circle(20.1f, 12f, 1f)
        }
    }
    private val genesis by lazy {
        vector("RomGenesis") {
            rrect(1f, 6.5f, 22f, 11f, 5.5f)
            plus(6.6f, 12f, 5f, 1.6f)
            rrect(10.3f, 9f, 3.4f, 1.1f, 0.55f)
            circle(14.6f, 14.4f, 1.1f)
            circle(17.3f, 13f, 1.1f)
            circle(20f, 11.6f, 1.1f)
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
