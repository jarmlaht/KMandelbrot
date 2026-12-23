package com.example.kmandelbrot

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputScope
import kotlinx.coroutines.withTimeoutOrNull

/** Taps in a sequence: the third tap ends it, and a fourth starts a new one. */
private const val MAX_TAP_COUNT = 3

private const val DOUBLE_TAP_COUNT = 2

/**
 * Detects single, double and triple taps. [onTap] is called at once when the first tap of a sequence
 * lifts. A further tap counts when it goes down within the double-tap timeout of the previous one and
 * within [doubleTapSlop] (pixels) of the sequence's first tap; one that lands farther away starts a new
 * sequence. A press held longer than the long-press timeout, or one that a drag or pinch consumes, cancels
 * the sequence. After the 2nd tap the detector waits the double-tap timeout for a 3rd tap: without one,
 * [onDoubleTap] is called, with one, [onTripleTap]; both get the last tap's position. A 4th tap starts
 * a new sequence.
 */
internal suspend fun PointerInputScope.detectMultiTapGestures(
    doubleTapSlop: Float,
    onTap: () -> Unit,
    onDoubleTap: (Offset) -> Unit,
    onTripleTap: (Offset) -> Unit,
) {
    awaitEachGesture {
        var firstTapPosition = awaitFirstDown().position
        var tapCount = 0
        var lastTapPosition = firstTapPosition
        while (true) {
            // Null when the press is held too long, or a drag or pinch consumes it: no zoom.
            val up = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) { waitForUpOrCancellation() }
                ?: return@awaitEachGesture
            up.consume()
            tapCount++
            lastTapPosition = up.position
            if (tapCount == 1) onTap()
            if (tapCount == MAX_TAP_COUNT) break
            val next = withTimeoutOrNull(viewConfiguration.doubleTapTimeoutMillis) { awaitFirstDown() } ?: break
            if ((next.position - firstTapPosition).getDistance() > doubleTapSlop) {
                // Too far from the earlier taps: this press starts a new sequence.
                tapCount = 0
                firstTapPosition = next.position
            }
        }
        when (tapCount) {
            DOUBLE_TAP_COUNT -> onDoubleTap(lastTapPosition)
            MAX_TAP_COUNT -> onTripleTap(lastTapPosition)
        }
    }
}
