package com.example.kmandelbrot

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.applyCanvas
import androidx.core.graphics.createBitmap
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MandelbrotViewModel(private val savedState: SavedStateHandle) : ViewModel() {

    /** The bitmap on screen. Null until the first size is known. */
    var image: ImageBitmap? by mutableStateOf(null)
        private set

    /** The viewport [image]'s content was made for. */
    var imageViewport: Viewport? by mutableStateOf(null)
        private set

    /** The view the user is looking at. Follows the fingers during a gesture. */
    var viewport: Viewport? by mutableStateOf(null)
        private set

    /** The iteration settings in use. Changed only when the info/settings view closes. */
    var iterationSettings: IterationSettings by mutableStateOf(restoredIterationSettings())
        private set

    /** The palette colours in use. Changed only when the info/settings view closes. */
    var paletteColors: PaletteColors by mutableStateOf(restoredPaletteColors())
        private set

    /** The iteration limit [image] was calculated with. Null until the first render starts. */
    var imageIterationLimit: Int? by mutableStateOf(null)
        private set

    /** True when [image] is fully calculated for [imageViewport] and the view has not moved since. */
    var imageComplete: Boolean by mutableStateOf(false)
        private set

    /** Incremented each time a band is written into [image], to trigger a redraw. */
    var frame: Int by mutableIntStateOf(0)
        private set

    private var bitmap: Bitmap? = null
    private var renderJob: Job? = null

    /** True when [viewport] has changed since the last render was started. */
    private var renderNeeded = false

    private val previewPaint = Paint(Paint.FILTER_BITMAP_FLAG)

    /**
     * Called with the canvas size in pixels. The first call restores the saved view, or fits the whole set.
     * A later call with a new size keeps the centre and scale. Does nothing if the size is unchanged
     * (so a configuration change that keeps the size does not re-render).
     */
    fun onSizeChanged(width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        val current = viewport
        if (current != null && current.width == width && current.height == height) return

        viewport = current?.resizedTo(width, height)
            ?: restoredViewport(width, height)
            ?: Viewport.fitWholeSet(width, height)
        startRender()
    }

    /** One step of a pinch/drag gesture, in pixels. Updates [viewport]; stops a running render if the view changed. */
    fun onTransform(focusX: Float, focusY: Float, panX: Float, panY: Float, zoom: Float) {
        val current = viewport ?: return
        if (!(zoom > 0f)) return
        val transformed = current.transformedBy(
            focusX = focusX.toDouble(),
            focusY = focusY.toDouble(),
            panX = panX.toDouble(),
            panY = panY.toDouble(),
            zoom = zoom.toDouble(),
        )
        if (transformed == current) return

        renderJob?.cancel()
        renderNeeded = true
        imageComplete = false
        viewport = transformed
    }

    /**
     * A double- or triple-tap at ([focusX], [focusY]) in pixels: magnifies the view by [zoom] around that
     * point and renders it. Does nothing if the view does not change (at a zoom limit).
     */
    fun onTapZoom(focusX: Float, focusY: Float, zoom: Double) {
        val current = viewport ?: return
        val zoomed = current.transformedBy(
            focusX = focusX.toDouble(),
            focusY = focusY.toDouble(),
            panX = 0.0,
            panY = 0.0,
            zoom = zoom,
        )
        if (zoomed == current) return
        viewport = zoomed
        // Cancels a running render, and draws the previous image scaled as the preview.
        startRender()
    }

    /** All fingers lifted: recalculate the image if the view changed during the gesture. */
    fun onGestureEnd() {
        if (renderNeeded) startRender()
    }

    /**
     * Called when the info/settings view closes. Recalculates the image only if its iteration limit or its
     * colours change.
     */
    fun onSettingsChanged(iterationSettings: IterationSettings, paletteColors: PaletteColors) {
        if (iterationSettings == this.iterationSettings && paletteColors == this.paletteColors) return
        val coloursChanged = changesImageColours(this.paletteColors, paletteColors)
        this.iterationSettings = iterationSettings
        this.paletteColors = paletteColors
        saveIterationSettings(iterationSettings)
        savePaletteColors(paletteColors)
        val current = viewport ?: return
        if (coloursChanged || iterationSettings.limitFor(current.scale) != imageIterationLimit) startRender()
    }

    /**
     * Saves the image on screen as [fileName] (from [pngFileName]) to [IMAGE_FOLDER], off the main thread.
     * Does nothing unless [imageComplete]. [onResult] is called on the main thread with the name the file
     * was saved under, or null if saving failed. Runs in viewModelScope, so a rotation does not stop it.
     */
    fun saveImage(contentResolver: ContentResolver, fileName: String, onResult: (savedName: String?) -> Unit) {
        // A complete bitmap is never written again: each render draws into a new one. So reading it off the
        // main thread is safe.
        val completeBitmap = bitmap?.takeIf { imageComplete } ?: return
        viewModelScope.launch { onResult(savePngToPictures(contentResolver, completeBitmap, fileName)) }
    }

    /**
     * Replaces [image] with a preview of [viewport] made from the previous image, then renders the sharp
     * image into it band by band.
     */
    private fun startRender() {
        val target = viewport ?: return
        renderJob?.cancel()
        renderNeeded = false
        imageComplete = false

        val newBitmap = createBitmap(target.width, target.height)
        val previousBitmap = bitmap
        val previousViewport = imageViewport
        if (previousBitmap != null && previousViewport != null) {
            val placement = target.placementOf(previousViewport)
            val scaleFactor = placement.scaleFactor.toFloat()
            newBitmap.applyCanvas {
                translate(placement.left.toFloat(), placement.top.toFloat())
                scale(scaleFactor, scaleFactor)
                drawBitmap(previousBitmap, 0f, 0f, previewPaint)
            }
        }
        bitmap = newBitmap
        image = newBitmap.asImageBitmap()
        imageViewport = target
        saveViewport(target)

        val iterationLimit = iterationSettings.limitFor(target.scale)
        imageIterationLimit = iterationLimit
        val palette = paletteColors
        val width = target.width
        renderJob = viewModelScope.launch {
            renderMandelbrot(target, iterationLimit, palette) { firstRow, pixels ->
                // Write on the main thread so the bitmap is never modified while it is being drawn.
                withContext(Dispatchers.Main) {
                    newBitmap.setPixels(pixels, 0, width, 0, firstRow, width, pixels.size / width)
                    frame++
                }
            }
            // Not reached when the render is cancelled, as cancellation throws.
            imageComplete = true
        }
    }

    private fun saveViewport(viewport: Viewport) {
        savedState[KEY_CENTER_RE] = viewport.centerRe
        savedState[KEY_CENTER_IM] = viewport.centerIm
        savedState[KEY_SCALE] = viewport.scale
    }

    private fun restoredViewport(width: Int, height: Int): Viewport? {
        val centerRe = savedState.get<Double>(KEY_CENTER_RE) ?: return null
        val centerIm = savedState.get<Double>(KEY_CENTER_IM) ?: return null
        val scale = savedState.get<Double>(KEY_SCALE) ?: return null
        return Viewport(centerRe, centerIm, scale, width, height).clamped()
    }

    private fun saveIterationSettings(settings: IterationSettings) {
        savedState[KEY_ITERATION_MODE] = settings.mode.name
        savedState[KEY_FIXED_ITERATION_LIMIT] = settings.fixedLimit
    }

    /** The saved settings; a missing or invalid saved value falls back to its default. */
    private fun restoredIterationSettings(): IterationSettings {
        val defaults = IterationSettings()
        val savedMode = savedState.get<String>(KEY_ITERATION_MODE)
        val savedLimit = savedState.get<Int>(KEY_FIXED_ITERATION_LIMIT)
        return IterationSettings(
            mode = IterationMode.entries.firstOrNull { it.name == savedMode } ?: defaults.mode,
            fixedLimit = savedLimit
                ?.takeIf { it in MIN_FIXED_ITERATION_LIMIT..MAX_FIXED_ITERATION_LIMIT }
                ?: defaults.fixedLimit,
        )
    }

    /** False when only the cycle length of a non-cyclic palette changes, which does not change the image. */
    private fun changesImageColours(old: PaletteColors, new: PaletteColors): Boolean =
        old.colors != new.colors ||
            old.cyclic != new.cyclic ||
            (new.cyclic && old.cycleLength != new.cycleLength)

    private fun savePaletteColors(palette: PaletteColors) {
        savedState[KEY_PALETTE_COLORS] = palette.colors.toIntArray()
        savedState[KEY_CYCLIC_PALETTE] = palette.cyclic
        savedState[KEY_CYCLE_LENGTH] = palette.cycleLength
    }

    /** The saved palette; a missing or invalid saved value falls back to its default. */
    private fun restoredPaletteColors(): PaletteColors {
        val defaults = PaletteColors()
        return PaletteColors(
            colors = savedState.get<IntArray>(KEY_PALETTE_COLORS)
                ?.takeIf { it.size in MIN_PALETTE_COLORS..MAX_PALETTE_COLORS }
                ?.toList()
                ?: defaults.colors,
            cyclic = savedState.get<Boolean>(KEY_CYCLIC_PALETTE) ?: defaults.cyclic,
            cycleLength = savedState.get<Int>(KEY_CYCLE_LENGTH)
                ?.takeIf { it in MIN_CYCLE_LENGTH..MAX_CYCLE_LENGTH }
                ?: defaults.cycleLength,
        )
    }

    private companion object {
        const val KEY_PALETTE_COLORS = "paletteColors"
        const val KEY_CYCLIC_PALETTE = "cyclicPalette"
        const val KEY_CYCLE_LENGTH = "cycleLength"
        const val KEY_CENTER_RE = "centerRe"
        const val KEY_CENTER_IM = "centerIm"
        const val KEY_SCALE = "scale"
        const val KEY_ITERATION_MODE = "iterationMode"
        const val KEY_FIXED_ITERATION_LIMIT = "fixedIterationLimit"
    }
}
