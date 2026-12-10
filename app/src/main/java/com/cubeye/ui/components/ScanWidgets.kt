package com.cubeye.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cubeye.scan.ColorMath
import com.cubeye.scan.Lab
import com.cubeye.ui.CubeMuted
import kotlin.math.min

/** The 3x3 capture square drawn over the camera preview. */
@Composable
fun ScanGuideOverlay(accent: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val side = min(size.width, size.height) * 0.62f
        val left = (size.width - side) / 2f
        val top = (size.height - side) / 2f
        drawRect(
            Color.Black.copy(alpha = 0.18f),
            Offset(left, top),
            Size(side, side),
        )
        drawRect(accent.copy(alpha = 0.75f), Offset(left, top), Size(side, side), style = Stroke(3f))
        val cell = side / 3f
        for (i in 1..2) {
            drawLine(
                accent.copy(alpha = 0.35f),
                Offset(left + i * cell, top),
                Offset(left + i * cell, top + side),
                strokeWidth = 1.5f,
            )
            drawLine(
                accent.copy(alpha = 0.35f),
                Offset(left, top + i * cell),
                Offset(left + side, top + i * cell),
                strokeWidth = 1.5f,
            )
        }
        // Corner brackets.
        val b = side * 0.12f
        val w = 5f
        drawLine(accent, Offset(left, top), Offset(left + b, top), w)
        drawLine(accent, Offset(left, top), Offset(left, top + b), w)
        drawLine(accent, Offset(left + side, top), Offset(left + side - b, top), w)
        drawLine(accent, Offset(left + side, top), Offset(left + side, top + b), w)
        drawLine(accent, Offset(left, top + side), Offset(left + b, top + side), w)
        drawLine(accent, Offset(left, top + side), Offset(left, top + side - b), w)
        drawLine(accent, Offset(left + side, top + side), Offset(left + side - b, top + side), w)
        drawLine(accent, Offset(left + side, top + side), Offset(left + side, top + side - b), w)
    }
}

/** A small 3x3 preview of the nine sampled colours (or the face letter). */
@Composable
fun SampledFaceThumb(
    samples: Array<Lab>?,
    accent: Color,
    label: String,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        Box(
            Modifier
                .size(size)
                .background(Color(0xFF0A1020), RoundedCornerShape(8.dp))
                .padding(3.dp)
        ) {
            if (samples == null) {
                Text(
                    label,
                    color = accent.copy(alpha = 0.65f),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.Center),
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    for (r in 0..2) {
                        Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                            for (c in 0..2) {
                                val (rr, gg, bb) = ColorMath.labToRgb(samples[r * 3 + c])
                                Box(
                                    Modifier
                                        .size((size - 8.dp) / 3f)
                                        .background(Color(rr, gg, bb), RoundedCornerShape(2.dp))
                                )
                            }
                        }
                    }
                }
            }
        }
        Text(label, color = CubeMuted, fontSize = 9.sp)
    }
}
