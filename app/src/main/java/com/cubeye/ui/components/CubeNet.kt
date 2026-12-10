package com.cubeye.ui.components

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import com.cubeye.cube.Face
import com.cubeye.cube.FaceletCube
import com.cubeye.ui.CubeOutline
import com.cubeye.ui.FaceColors
import kotlin.math.min

private data class NetSlot(val face: Face, val col: Int, val row: Int)

private val slots = listOf(
    NetSlot(Face.U, 1, 0),
    NetSlot(Face.L, 0, 1),
    NetSlot(Face.F, 1, 1),
    NetSlot(Face.R, 2, 1),
    NetSlot(Face.B, 3, 1),
    NetSlot(Face.D, 1, 2),
)

/**
 * Standard cube net (U above F, L F R B in the middle, D below F).
 * When [editable] is true, tapping a sticker calls [onCellTap] with
 * (face index, row, col).
 */
@Composable
fun CubeNet(
    cube: FaceletCube,
    modifier: Modifier = Modifier,
    editable: Boolean = false,
    onCellTap: ((Int, Int, Int) -> Unit)? = null,
) {
    Canvas(
        modifier = modifier.pointerInput(editable) {
            if (!editable) return@pointerInput
            detectTapGestures { offset ->
                val w = size.width.toFloat()
                val h = size.height.toFloat()
                val cell = min(w / 4f, h / 3f)
                val ox = (w - cell * 4f) / 2f
                val oy = (h - cell * 3f) / 2f
                val col = ((offset.x - ox) / cell).toInt()
                val row = ((offset.y - oy) / cell).toInt()
                val slot = slots.firstOrNull { it.col == col && it.row == row } ?: return@detectTapGestures
                val localX = offset.x - (ox + col * cell)
                val localY = offset.y - (oy + row * cell)
                val c = (localX / (cell / 3f)).toInt().coerceIn(0, 2)
                val r = (localY / (cell / 3f)).toInt().coerceIn(0, 2)
                onCellTap?.invoke(slot.face.index, r, c)
            }
        }
    ) {
        val w = size.width
        val h = size.height
        val cell = min(w / 4f, h / 3f)
        val ox = (w - cell * 4f) / 2f
        val oy = (h - cell * 3f) / 2f
        val label = Paint().apply {
            color = android.graphics.Color.argb(170, 148, 163, 184)
            textSize = cell * 0.10f
            isAntiAlias = true
        }
        for (slot in slots) {
            val x = ox + slot.col * cell
            val y = oy + slot.row * cell
            // Face background / border.
            drawRect(Color(0xFF0F1628), Offset(x, y), Size(cell, cell))
            drawRect(CubeOutline, Offset(x, y), Size(cell, cell), style = Stroke(2f))
            for (r in 0..2) {
                for (c in 0..2) {
                    val px = x + c * cell / 3f
                    val py = y + r * cell / 3f
                    val color = FaceColors[cube.sticker(slot.face, r, c)]
                    drawRect(
                        color,
                        Offset(px + 1.5f, py + 1.5f),
                        Size(cell / 3f - 3f, cell / 3f - 3f),
                    )
                }
            }
            drawContext.canvas.nativeCanvas.drawText(
                slot.face.letter.toString(),
                x + cell * 0.04f,
                y + cell * 0.92f,
                label,
            )
        }
    }
}
