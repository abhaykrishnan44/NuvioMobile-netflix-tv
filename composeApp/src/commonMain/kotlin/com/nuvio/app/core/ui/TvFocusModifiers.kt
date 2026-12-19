package com.nuvio.app.core.ui

import androidx.compose.foundation.border
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Lightweight Android TV D-pad focus ring + subtle scale highlight.
 * Zero blur shaders or heavy animations so it stays fast on 2 GB RAM devices.
 */
fun Modifier.tvFocusRing(
    shape: Shape,
    borderWidth: Dp = 2.5.dp,
    borderColor: Color = Color.White,
    focusedScale: Float = 1.06f,
): Modifier = composed {
    var isFocused by remember { mutableStateOf(false) }
    this
        .onFocusChanged { isFocused = it.isFocused || it.hasFocus }
        .graphicsLayer {
            if (isFocused && focusedScale != 1f) {
                scaleX = focusedScale
                scaleY = focusedScale
            }
        }
        .then(
            if (isFocused) {
                Modifier.border(width = borderWidth, color = borderColor, shape = shape)
            } else {
                Modifier
            },
        )
}
