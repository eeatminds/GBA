package com.swordfish.lemuroid.app.mobile.feature.gamemenu

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object SpeedSliderColors {
    // The app's brand purple (the icon's background).
    val active = Color(0xFF6446E4)
    val track = Color(0xFFD9D9D9)
    val thumb = Color.White
}

/**
 * A slider that snaps to each of [speeds] (1x, 2x, 4x...): a purple filled track up to the
 * handle, grey after it, and a white handle with a purple ring. The speed under the finger shows
 * while sliding; [onSpeedPicked] runs when the finger lifts (or on a tap).
 */
@Composable
fun SpeedSlider(
    speed: Int,
    speeds: List<Int>,
    onSpeedPicked: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    label: (Int) -> String = { "$it×" },
) {
    var dragging by remember { mutableStateOf<Int?>(null) }
    val shown = dragging ?: speeds.indexOf(speed).coerceAtLeast(0)
    val picked by rememberUpdatedState(onSpeedPicked)
    val alpha = if (enabled) 1f else 0.4f
    val thumbSize = 26.dp

    Column(modifier = modifier.fillMaxWidth().semantics { contentDescription = label(speeds[shown]) }) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth().height(36.dp)) {
            val widthPx = constraints.maxWidth.toFloat()
            val thumbPx = with(androidx.compose.ui.platform.LocalDensity.current) { thumbSize.toPx() }
            val usable = widthPx - thumbPx

            fun indexAt(x: Float): Int {
                if (speeds.size < 2 || usable <= 0f) return 0
                val fraction = ((x - thumbPx / 2) / usable).coerceIn(0f, 1f)
                return Math.round(fraction * (speeds.size - 1))
            }

            val gestures =
                if (!enabled) {
                    Modifier
                } else {
                    Modifier
                        .pointerInput(speeds) {
                            detectTapGestures { offset -> picked(speeds[indexAt(offset.x)]) }
                        }.pointerInput(speeds) {
                            detectHorizontalDragGestures(
                                onDragStart = { offset -> dragging = indexAt(offset.x) },
                                onDragEnd = {
                                    dragging?.let { picked(speeds[it]) }
                                    dragging = null
                                },
                                onDragCancel = { dragging = null },
                                onHorizontalDrag = { change, _ -> dragging = indexAt(change.position.x) },
                            )
                        }
                }

            Canvas(modifier = Modifier.fillMaxWidth().height(36.dp).then(gestures)) {
                val y = size.height / 2
                val start = thumbPx / 2
                val end = size.width - thumbPx / 2
                val x = if (speeds.size < 2) start else start + (end - start) * shown / (speeds.size - 1)
                val trackWidth = 6.dp.toPx()
                drawLine(SpeedSliderColors.track.copy(alpha = alpha), Offset(start, y), Offset(end, y), trackWidth, StrokeCap.Round)
                // A small dot at each stop still ahead of the handle.
                speeds.indices.forEach { i ->
                    val stop = if (speeds.size < 2) start else start + (end - start) * i / (speeds.size - 1)
                    if (i > shown) drawCircle(Color(0xFFB5B5B5).copy(alpha = alpha), radius = 2.5.dp.toPx(), center = Offset(stop, y))
                }
                drawLine(SpeedSliderColors.active.copy(alpha = alpha), Offset(start, y), Offset(x, y), trackWidth, StrokeCap.Round)
                val r = thumbPx / 2
                drawCircle(SpeedSliderColors.thumb, radius = r, center = Offset(x, y))
                drawCircle(SpeedSliderColors.active.copy(alpha = alpha), radius = r - 2.5.dp.toPx(), center = Offset(x, y), style = Stroke(width = 5.dp.toPx()))
            }
        }
        // The speeds under their stops.
        BoxWithConstraints(modifier = Modifier.fillMaxWidth().height(22.dp)) {
            val labelWidth = 44.dp
            val usable = maxWidth - thumbSize
            speeds.forEachIndexed { i, value ->
                val center = thumbSize / 2 + if (speeds.size < 2) 0.dp else usable * i / (speeds.size - 1)
                Box(
                    modifier = Modifier.width(labelWidth).offset(x = center - labelWidth / 2),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label(value),
                        textAlign = TextAlign.Center,
                        fontSize = 13.sp,
                        fontWeight = if (i == shown) FontWeight.Bold else FontWeight.Normal,
                        color =
                            if (i == shown) {
                                SpeedSliderColors.active.copy(alpha = alpha)
                            } else {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f * alpha)
                            },
                    )
                }
            }
        }
    }
}
