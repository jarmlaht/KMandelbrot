package com.example.kmandelbrot

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val MENU_BUTTON_BACKGROUND_ALPHA = 0.5f

/** Alpha of the save icon while it cannot be used. */
private const val DISABLED_CONTENT_ALPHA = 0.38f

private const val COGWHEEL_TEETH = 8

/** Cogwheel proportions, as fractions of the icon size. */
private const val COGWHEEL_RING_RADIUS = 0.27f
private const val COGWHEEL_RING_WIDTH = 0.14f
private const val COGWHEEL_TOOTH_OUTER_RADIUS = 0.44f
private const val COGWHEEL_TOOTH_WIDTH = 0.13f

/** Save icon proportions, as fractions of the icon size. */
private const val ARROW_TOP = 0.15f
private const val ARROW_TIP = 0.62f
private const val ARROW_HEAD_SIZE = 0.2f
private const val TRAY_TOP = 0.6f
private const val TRAY_BOTTOM = 0.8f

/**
 * The menu button at the top right, where the info/settings view's 'X' appears, and, when [expanded], a
 * column below it with the cogwheel (settings) and save icons. The save icon is greyed and ignores taps
 * unless [saveEnabled]. Only the buttons take touches; the rest of the screen reaches the image.
 */
@Composable
fun MainMenu(
    expanded: Boolean,
    saveEnabled: Boolean,
    onMenuClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onSaveClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(modifier = Modifier.fillMaxSize(PANEL_SCREEN_FRACTION), contentAlignment = Alignment.TopEnd) {
            Column(verticalArrangement = Arrangement.spacedBy(ITEM_SPACING)) {
                MenuIconButton(description = stringResource(R.string.open_menu), onClick = onMenuClick) {
                    MenuIcon()
                }
                if (expanded) {
                    MenuIconButton(description = stringResource(R.string.open_settings), onClick = onSettingsClick) {
                        CogwheelIcon()
                    }
                    MenuIconButton(
                        description = stringResource(R.string.save_image),
                        onClick = onSaveClick,
                        enabled = saveEnabled,
                    ) {
                        SaveIcon()
                    }
                }
            }
        }
    }
}

/** A round button with a translucent black background, readable on any part of the image. */
@Composable
private fun MenuIconButton(
    description: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    icon: @Composable () -> Unit,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.semantics { contentDescription = description },
        enabled = enabled,
        colors = menuIconButtonColors(),
    ) {
        icon()
    }
}

@Composable
private fun menuIconButtonColors(): IconButtonColors {
    val background = Color.Black.copy(alpha = MENU_BUTTON_BACKGROUND_ALPHA)
    return IconButtonDefaults.iconButtonColors(
        containerColor = background,
        contentColor = Color.White,
        disabledContainerColor = background,
        disabledContentColor = Color.White.copy(alpha = DISABLED_CONTENT_ALPHA),
    )
}

/** Three horizontal lines. */
@Composable
private fun MenuIcon() {
    val color = LocalContentColor.current
    Canvas(modifier = Modifier.size(ICON_SIZE)) {
        val inset = size.width * ICON_INSET_FRACTION
        val lineSpacing = (size.height - 2 * inset) / 2
        for (line in 0..2) {
            val y = inset + line * lineSpacing
            drawLine(
                color = color,
                start = Offset(inset, y),
                end = Offset(size.width - inset, y),
                strokeWidth = ICON_STROKE_WIDTH.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}

/** A ring with teeth around it; the inside of the ring is the hole. */
@Composable
private fun CogwheelIcon() {
    val color = LocalContentColor.current
    Canvas(modifier = Modifier.size(ICON_SIZE)) {
        val iconSize = size.width
        drawCircle(
            color = color,
            radius = iconSize * COGWHEEL_RING_RADIUS,
            style = Stroke(width = iconSize * COGWHEEL_RING_WIDTH),
        )
        for (tooth in 0 until COGWHEEL_TEETH) {
            val angle = 2 * PI * tooth / COGWHEEL_TEETH
            val directionX = cos(angle).toFloat()
            val directionY = sin(angle).toFloat()
            drawLine(
                color = color,
                start = center + Offset(directionX, directionY) * (iconSize * COGWHEEL_RING_RADIUS),
                end = center + Offset(directionX, directionY) * (iconSize * COGWHEEL_TOOTH_OUTER_RADIUS),
                strokeWidth = iconSize * COGWHEEL_TOOTH_WIDTH,
                cap = StrokeCap.Butt,
            )
        }
    }
}

/** A downward arrow into an open tray. */
@Composable
private fun SaveIcon() {
    val color = LocalContentColor.current
    Canvas(modifier = Modifier.size(ICON_SIZE)) {
        val iconSize = size.width
        val strokeWidth = ICON_STROKE_WIDTH.toPx()
        fun line(fromX: Float, fromY: Float, toX: Float, toY: Float) = drawLine(
            color = color,
            start = Offset(fromX * iconSize, fromY * iconSize),
            end = Offset(toX * iconSize, toY * iconSize),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )

        val middle = 0.5f
        val near = ICON_INSET_FRACTION
        val far = 1 - ICON_INSET_FRACTION
        // The arrow.
        line(middle, ARROW_TOP, middle, ARROW_TIP)
        line(middle - ARROW_HEAD_SIZE, ARROW_TIP - ARROW_HEAD_SIZE, middle, ARROW_TIP)
        line(middle + ARROW_HEAD_SIZE, ARROW_TIP - ARROW_HEAD_SIZE, middle, ARROW_TIP)
        // The tray.
        line(near, TRAY_TOP, near, TRAY_BOTTOM)
        line(near, TRAY_BOTTOM, far, TRAY_BOTTOM)
        line(far, TRAY_BOTTOM, far, TRAY_TOP)
    }
}
