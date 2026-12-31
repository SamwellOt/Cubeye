package com.cubeye.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import com.cubeye.cube.CubeGeometry
import com.cubeye.cube.Face
import com.cubeye.cube.FaceletCube
import com.cubeye.cube.Mat3
import com.cubeye.cube.Notation
import com.cubeye.ui.FaceColors
import kotlin.math.min

/** Matrix that turns the whole cube [yaw] quarter turns, like `y` moves. */
private fun yawMatrix(yaw: Int): Mat3 = Mat3.rotation(1, -yaw)

internal fun yawedCube(cube: FaceletCube, yaw: Int): FaceletCube =
    if (yaw % 4 == 0) cube else Notation.rotate(cube, yawMatrix(yaw))

/** Position that [face] of the original cube takes once the view is yawed. */
internal fun yawedFace(face: Face, yaw: Int): Face {
    fun normal(f: Face) = CubeGeometry.stickers[CubeGeometry.index(f, 1, 1)].normal
    val target = yawMatrix(yaw).apply(normal(face))
    return Face.entries.first { normal(it) == target }
}

/**
 * A dependency-free isometric cube. It draws the three faces that meet at the
 * front-top-right corner and can be yawed in 90° steps. Good enough to read a
 * state at a glance and to animate solution steps.
 */
@Composable
fun Cube3DView(
    cube: FaceletCube,
    modifier: Modifier = Modifier,
    yaw: Int = 0,
    highlight: Face? = null,
) {
    val shown = remember(cube, yaw) { yawedCube(cube, yaw) }
    val shownHighlight = remember(highlight, yaw) { highlight?.let { yawedFace(it, yaw) } }
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val s = min(w, h) * 0.72f
        val cx = w / 2f
        val cy = h / 2f + s * 0.06f

        val top = Offset(cx, cy - s * 0.55f)
        val rightTop = Offset(cx + s * 0.50f, cy - s * 0.30f)
        val center = Offset(cx, cy - s * 0.06f)
        val leftTop = Offset(cx - s * 0.50f, cy - s * 0.30f)
        val leftBottom = Offset(cx - s * 0.50f, cy + s * 0.28f)
        val centerBottom = Offset(cx, cy + s * 0.52f)
        val rightBottom = Offset(cx + s * 0.50f, cy + s * 0.28f)

        // Soft ground shadow.
        drawOval(
            brush = Brush.radialGradient(
                listOf(Color.Black.copy(alpha = 0.35f), Color.Transparent),
                center = Offset(cx, cy + s * 0.62f),
                radius = s * 0.55f,
            ),
            topLeft = Offset(cx - s * 0.5f, cy + s * 0.40f),
            size = androidx.compose.ui.geometry.Size(s, s * 0.36f),
        )

        fun p(u: Float, v: Float, a: Offset, b: Offset, c: Offset, d: Offset): Offset {
            val topP = Offset(a.x * (1 - u) + b.x * u, a.y * (1 - u) + b.y * u)
            val botP = Offset(c.x * (1 - u) + d.x * u, c.y * (1 - u) + d.y * u)
            return Offset(topP.x * (1 - v) + botP.x * v, topP.y * (1 - v) + botP.y * v)
        }

        fun drawFace(
            face: Face,
            a: Offset,
            b: Offset,
            c: Offset,
            d: Offset,
            shade: Float,
        ) {
            for (r in 0..2) {
                for (col in 0..2) {
                    val u0 = col / 3f
                    val u1 = (col + 1) / 3f
                    val v0 = r / 3f
                    val v1 = (r + 1) / 3f
                    val p00 = p(u0, v0, a, b, c, d)
                    val p10 = p(u1, v0, a, b, c, d)
                    val p11 = p(u1, v1, a, b, c, d)
                    val p01 = p(u0, v1, a, b, c, d)
                    val color = FaceColors[shown.sticker(face, r, col)]
                    val shaded = blend(color, if (shade > 0) Color.White else Color.Black, kotlin.math.abs(shade))
                    val path = Path().apply {
                        moveTo(p00.x, p00.y)
                        lineTo(p10.x, p10.y)
                        lineTo(p11.x, p11.y)
                        lineTo(p01.x, p01.y)
                        close()
                    }
                    drawPath(path, shaded)
                    drawPath(path, Color.Black.copy(alpha = 0.35f), style = Stroke(width = 1.5f))
                }
            }
            if (shownHighlight == face) {
                val path = Path().apply {
                    moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(d.x, d.y); lineTo(c.x, c.y); close()
                }
                drawPath(path, Color.White.copy(alpha = 0.18f))
                drawPath(path, Color.White.copy(alpha = 0.55f), style = Stroke(width = 4f))
            }
        }

        drawFace(Face.U, top, rightTop, leftTop, center, 0.06f)
        drawFace(Face.F, leftTop, center, leftBottom, centerBottom, 0.0f)
        drawFace(Face.R, center, rightTop, centerBottom, rightBottom, -0.10f)
    }
}

private fun blend(a: Color, b: Color, t: Float): Color {
    val f = t.coerceIn(0f, 1f)
    return Color(
        red = a.red * (1 - f) + b.red * f,
        green = a.green * (1 - f) + b.green * f,
        blue = a.blue * (1 - f) + b.blue * f,
        alpha = 1f,
    )
}
