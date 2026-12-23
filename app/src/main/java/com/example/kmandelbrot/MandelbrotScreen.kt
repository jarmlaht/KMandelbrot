package com.example.kmandelbrot

import android.view.ViewConfiguration
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel

/** What is shown on top of the image. */
private enum class MenuState { CLOSED, ICONS, SETTINGS, SAVE }

/** A double-tap magnifies the view by this factor around the tap; a triple-tap by its inverse. */
private const val TAP_ZOOM_IN = 2.0
private const val TAP_ZOOM_OUT = 1 / TAP_ZOOM_IN

@Composable
fun MandelbrotScreen(
    viewModel: MandelbrotViewModel = viewModel { MandelbrotViewModel(createSavedStateHandle()) },
) {
    var menuState by rememberSaveable { mutableStateOf(MenuState.CLOSED) }
    // The activity context reads the display density; the Toast uses the application context, so a Toast
    // shown after a rotation does not hold on to the old activity.
    val activityContext = LocalContext.current
    val context = activityContext.applicationContext
    val doubleTapSlop = remember(activityContext) {
        ViewConfiguration.get(activityContext).scaledDoubleTapSlop.toFloat()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .onSizeChanged { viewModel.onSizeChanged(it.width, it.height) }
                .pointerInput(doubleTapSlop) {
                    // A pinch or drag is not a tap: it moves the image and leaves the icon column open.
                    detectMultiTapGestures(
                        doubleTapSlop = doubleTapSlop,
                        onTap = { if (menuState == MenuState.ICONS) menuState = MenuState.CLOSED },
                        onDoubleTap = { viewModel.onTapZoom(it.x, it.y, TAP_ZOOM_IN) },
                        onTripleTap = { viewModel.onTapZoom(it.x, it.y, TAP_ZOOM_OUT) },
                    )
                }
                .pointerInput(Unit) {
                    detectTransformGestures { centroid, pan, zoom, _ ->
                        viewModel.onTransform(centroid.x, centroid.y, pan.x, pan.y, zoom)
                    }
                }
                .pointerInput(Unit) {
                    // detectTransformGestures has no end callback, so watch for all fingers lifting.
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        try {
                            do {
                                val event = awaitPointerEvent(PointerEventPass.Final)
                            } while (event.changes.any { it.pressed })
                        } finally {
                            // Also runs when the system takes the gesture over (e.g. an edge swipe),
                            // so a view moved by a cancelled gesture is still recalculated.
                            viewModel.onGestureEnd()
                        }
                    }
                }
        ) {
            viewModel.frame // read so each new band redraws the canvas
            val image = viewModel.image
            val imageViewport = viewModel.imageViewport
            val viewport = viewModel.viewport
            if (image != null && imageViewport != null && viewport != null) {
                // During a gesture the image was made for another viewport: move and scale it to line up.
                val placement = viewport.placementOf(imageViewport)
                val scaleFactor = placement.scaleFactor.toFloat()
                withTransform({
                    translate(placement.left.toFloat(), placement.top.toFloat())
                    scale(scaleFactor, scaleFactor, Offset.Zero)
                }) {
                    drawImage(image)
                }
            }
        }
        when (menuState) {
            // While the save dialog is open, the menu button stays visible under it.
            MenuState.CLOSED, MenuState.ICONS, MenuState.SAVE -> MainMenu(
                expanded = menuState == MenuState.ICONS,
                saveEnabled = viewModel.imageComplete,
                onMenuClick = {
                    menuState = if (menuState == MenuState.ICONS) MenuState.CLOSED else MenuState.ICONS
                },
                onSettingsClick = { menuState = MenuState.SETTINGS },
                onSaveClick = { menuState = MenuState.SAVE },
            )
            // The open view covers the whole screen, so the canvas receives no touches while it is open.
            MenuState.SETTINGS -> InfoSettingsPanel(
                centerRe = viewModel.imageViewport?.centerRe,
                centerIm = viewModel.imageViewport?.centerIm,
                magnification = viewModel.imageViewport?.magnification(),
                iterationLimit = viewModel.imageIterationLimit,
                settings = viewModel.iterationSettings,
                palette = viewModel.paletteColors,
                onClose = { settings, palette ->
                    menuState = MenuState.CLOSED
                    viewModel.onSettingsChanged(settings, palette)
                },
            )
        }
        if (menuState == MenuState.SAVE) {
            SaveImageDialog(
                canSave = viewModel.imageComplete,
                onSave = { fileName ->
                    menuState = MenuState.CLOSED
                    viewModel.saveImage(context.contentResolver, fileName) { savedName ->
                        val text = if (savedName != null) {
                            context.getString(R.string.image_saved, "$IMAGE_FOLDER/$savedName")
                        } else {
                            context.getString(R.string.image_not_saved)
                        }
                        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
                    }
                },
                onCancel = { menuState = MenuState.CLOSED },
            )
        }
    }
}
