# CLAUDE.md

Guidance for Claude Code when working in this repository.

## Project

KMandelbrot is an Android app, written in Kotlin, that draws the Mandelbrot fractal full screen.

Current state: the app renders the set full screen in both orientations, black inside the set and coloured outside it by escape iteration count on a gradient of two to four colours (red to yellow by default). The view can be zoomed with a pinch, a double-tap (in) or a triple-tap (out), and moved with a drag. A menu button opens a column with a cogwheel and a save icon. The cogwheel opens an info/settings view on top of the image, showing the image centre, magnification level and iteration limit and letting the user choose a fixed or scale-based iteration limit, the two to four colours of the gradient and whether the gradient repeats (cyclic palette) every N iterations. The save icon saves the image as a PNG to `Pictures/KMandelbrot`.

## Product requirements

- Full-screen graphical app: the fractal fills the whole display, with system bars hidden (immersive) and no action bar.
- Works in both portrait and landscape. Rotating must keep the same region of the fractal in view, without stretching it.
- The fractal must be zoomable (pinch to zoom, drag to pan).

### Milestones

1. **First version (done):** render a static black-and-white Mandelbrot set full screen, correct in both orientations.
2. **Colours (done):** points inside the set black; points outside coloured by escape iteration count on a 256-colour gradient from red (`#FF0000`, far from the set) to yellow (`#FFFF00`, at its edge).
3. **Zoom and pan (done):** pinch to zoom, drag to pan. The current image follows the fingers; the sharp image is recalculated when they lift. Zooming out stops when the whole set fits; the screen centre stays within the set's rectangle; the iteration limit grows with zoom depth.
4. **Info and settings view (done):** a menu button opens a view covering 90% of the screen with "Info", "Palette" and "Settings". Settings: fixed or scale-based iteration limit, fixed value 2 to 100,000.
5. **Palette editor (done):** the Palette view lets the user choose the two colours the gradient is built from (default red and yellow) with a hue bar and a brightness bar; the image is recalculated with them when the view closes.
6. **Save (done):** the menu button opens a cogwheel icon (the info/settings view) and a save icon. The save icon, enabled only when the image is fully calculated, opens a dialog for the file name (default: the current time in milliseconds) with Save and Cancel; the image is saved as a PNG at screen resolution to `Pictures/KMandelbrot`.
7. **Multi-stop palette (done):** two more colour boxes under the first two, empty by default; the gradient runs through the filled boxes in reading order, evenly spaced. Box 4 can be filled only after box 3; "Remove color" empties box 3 or 4.
8. **Cyclic palette (done):** a 'Cyclic palette' checkbox and a 'Cycle length' field (N, 2 to 10,000, default 64; disabled while the option is off) under the gradient preview in the Palette view. When on, the gradient repeats every N iterations, mirrored (first → last → first colour), instead of being stretched once over 1..limit. Off by default; Reset turns it off and sets N back to 64.
9. **Tap zoom (done):** a double-tap zooms in 2× and a triple-tap zooms out 2×, keeping the last tap's point under the finger. After the 2nd tap the app waits the double-tap timeout for a 3rd, so a triple-tap never zooms in first. Instant, with the scaled image as a preview; at a zoom limit where the view does not change, nothing happens.
10. Later: smooth colouring, deeper zoom.

Build only what the current task needs. Do not add settings screens, extra palettes or other extras before they are asked for.

## Build and test

Run from the project root (PowerShell on Windows; use `./gradlew` in Bash).

| Task | Command |
| --- | --- |
| Debug build | `.\gradlew.bat assembleDebug` |
| Install on a connected device/emulator | `.\gradlew.bat installDebug` |
| Unit tests (JVM) | `.\gradlew.bat testDebugUnitTest` |
| Single test class | `.\gradlew.bat testDebugUnitTest --tests "com.example.kmandelbrot.ViewportTest"` |
| Instrumented tests (needs a device) | `.\gradlew.bat connectedDebugAndroidTest` |
| Lint | `.\gradlew.bat lintDebug` |

## Tech stack

- Single module `app`, package and namespace `com.example.kmandelbrot`.
- AGP 9.5.3 with Gradle Kotlin DSL; `minSdk` 34, `targetSdk`/`compileSdk` 37, Java 11.
- AGP 9 has built-in Kotlin support. Do not add the `org.jetbrains.kotlin.android` plugin.
- The Compose compiler plugin version must equal the Kotlin version bundled with AGP (`kotlin` in the version catalog, currently 2.2.10; check with `.\gradlew.bat buildEnvironment`). Avoid libraries built against a newer Kotlin than that; this is why coroutines is pinned to 1.10.2 (1.11.0 is built against Kotlin 2.2.20).
- Dependencies are declared in the version catalog `gradle/libs.versions.toml`. Add new ones there and reference them as `libs.…`; never hard-code versions in `build.gradle.kts`. Ask before adding a dependency.
- UI is Jetpack Compose (Compose BOM; `ui`, `foundation` and `material3`), with `lifecycle-viewmodel-compose` and `lifecycle-viewmodel-savedstate` for the ViewModel. Material 3 is used for the info/settings view. There is no icons library: the menu, close, cogwheel and save icons are drawn with `drawLine` and `drawCircle`. AppCompat and the View-based Material library are not used.
- The activity theme is the platform `android:Theme.Material.NoActionBar`.

## Architecture

Keep the fractal maths separate from Android so it can be unit tested on the JVM.

- **`MainActivity`** – single `ComponentActivity`. Enables edge-to-edge, hides the system bars (shown briefly on an edge swipe) and hosts `MandelbrotScreen`. The image extends under the display cutout.
- **`MandelbrotScreen`** – composable with one full-screen `Canvas`, and on top of it either `MainMenu` or `InfoSettingsPanel`, plus `SaveImageDialog` when it is open. Which of them is shown is a `MenuState` (closed, icons, settings, save) kept with `rememberSaveable`. Taps on the canvas are detected with `detectMultiTapGestures`: the first tap closes the icon column at once; a double-tap calls `onTapZoom` with `TAP_ZOOM_IN` (2) and a triple-tap with `TAP_ZOOM_OUT` (0.5) at the last tap's position. A pinch or drag is not a tap and leaves the column open. Saving reports its result in a Toast, using the application context. Reports its pixel size to the ViewModel through `onSizeChanged` (this is what handles rotation, split-screen and unfolding). Reports pinch and drag steps from `detectTransformGestures` through `onTransform`, and all fingers lifting through `onGestureEnd` (a separate `pointerInput`, because `detectTransformGestures` has no end callback). Draws the ViewModel's image moved and scaled by `viewport.placementOf(imageViewport)`, so during a gesture the existing image follows the fingers.
- **`InfoSettingsPanel`** (`InfoSettingsPanel.kt`) – the info/settings view: a full-screen overlay whose outer area closes it when tapped, and a Material 3 `Surface` filling 90% of the width and height (black at 80% opacity, thin border, always the dark colour scheme) with a tab row ("Info", "Palette", "Settings") and an 'X'. Because it covers the whole screen, the canvas gets no touches while it is open. The selected tab and the unapplied edits are `rememberSaveable` state, so they survive rotation and process death and reset each time the view opens. On close it hands the iteration settings and palette colours to apply to `onClose`; an invalid "Maximum iteration" text keeps the previous value. System back is not handled. The constants shared with `MainMenu` (panel fraction, item spacing, icon size and stroke) are `internal`.
- **`detectMultiTapGestures`** (`TapGestures.kt`) – a pointer-input detector for single, double and triple taps. The first tap is reported at once; further taps count within the double-tap timeout and the platform's double-tap slop (`scaledDoubleTapSlop`) of the first tap, otherwise they start a new sequence. After the 2nd tap it waits the double-tap timeout for a 3rd, then reports a double- or triple-tap with the last tap's position. A press held past the long-press timeout or consumed by a drag or pinch cancels the sequence.
- **`MainMenu`** (`MainMenu.kt`) – the round menu button, placed where the info/settings view's 'X' appears, and when expanded a column below it with the cogwheel (settings) and save icons. The save icon is greyed and ignores taps unless the image is complete. All icons are drawn with `drawLine`/`drawCircle`. Only the buttons take touches.
- **`SaveImageDialog`** (`SaveImageDialog.kt`) – Material 3 `AlertDialog` (dark colours) with the file name field (`rememberSaveable`, starting as the current time in milliseconds; a fixed ".png" suffix), Save and Cancel. Save is disabled for an invalid name and while the image is not complete. Back and tapping outside cancel.
- **`PaletteView`** (`PaletteView.kt`) – the content of the Palette tab: a hue bar, a brightness bar (black, pure hue, white), four colour boxes in a 2×2 grid (reading order = gradient order, from far from the set to its edge; boxes 3 and 4 may be empty, shown black with a '+'), a preview of the gradient through the filled boxes (unchanged by the cyclic option), the 'Cyclic palette' checkbox (the whole row toggles it) with the 'Cycle length' field under it (disabled while unchecked; an invalid value keeps the previous one when the view closes), and "Remove color" and Reset buttons. One box is always selected, and the bars edit it; box 4 is dimmed and cannot be selected while box 3 is empty. Its state (the boxes as a `List<Int?>`, the selected box, the bar positions, the cyclic option and the cycle length text) lives in `InfoSettingsPanel` with the other unapplied edits. The colours change only when a bar is moved, a colour is removed or Reset is pressed; selecting a box only moves the bars to that box's colour (an empty box leaves them where they are). Reset returns to red and yellow with boxes 3 and 4 empty and box 1 selected, with the cyclic palette off and the cycle length 64.
- **`MandelbrotViewModel`** – owns the current `viewport` (what the user is looking at), the `Bitmap` with the `imageViewport` it was made for, and the render job, so all survive rotation. Centre and scale are also saved in `SavedStateHandle`, which restores the view after Android kills the process in the background; a fresh start after the app is swiped away shows the whole set.
  - `onSizeChanged`: the first call restores the saved view or fits the whole set; a new size keeps centre and scale (`resizedTo`).
  - `onTransform`: updates `viewport` and cancels a running render. `onGestureEnd`: starts a render if the view changed.
  - `onTapZoom`: zooms around a point with `transformedBy` and starts a render (cancelling a running one), unless the view is unchanged at a zoom limit.
  - `iterationSettings` holds the applied `IterationSettings`, also saved in `SavedStateHandle`; `imageIterationLimit` is the limit the image was calculated with. `paletteColors` holds the applied `PaletteColors`, saved the same way (the colours as one `IntArray`, plus the cyclic flag and cycle length). `onSettingsChanged` (called when the info/settings view closes) starts one render, and only if the limit for the current view or the image colours change (a new cycle length while the cyclic palette is off changes nothing).
  - `imageComplete` is true only when the last render finished; it becomes false when a render starts or the view moves. `saveImage` saves the complete bitmap with `savePngToPictures` in `viewModelScope` and reports the saved name, or null, on the main thread. Reading the bitmap off the main thread is safe because a complete bitmap is never written again.
  - `startRender`: takes the iteration limit from `iterationSettings`, creates a new bitmap, draws the previous image into it moved and scaled as a preview, then renders the sharp image over it. Each finished band is written into the bitmap on the main thread and bumps a `frame` counter that the canvas reads to redraw, so the preview is replaced band by band. Areas the preview does not cover are transparent, i.e. black.
- **`renderMandelbrot`** (`MandelbrotRenderer.kt`) – plain Kotlin + coroutines, no Android imports. Calculates the image for a viewport, an iteration limit and the palette colours in bands of rows, in parallel, one worker per CPU core on `Dispatchers.Default`, and hands each band to a callback. Each pixel's colour is looked up from the `iterationColors` table by its escape iteration count.
- **`Viewport`** – plain Kotlin class holding the centre of the view in the complex plane and a scale (complex units per pixel). Converts pixel coordinates to complex coordinates. Using centre + a single scale keeps the image undistorted. `Viewport.fitWholeSet` gives the view that shows the whole set with a margin for any image size. `transformedBy` applies one pinch/drag step, keeping the point under the fingers fixed; `resizedTo` keeps centre and scale for a new image size; `clamped` enforces the limits; `placementOf` says where an image made for another viewport must be drawn to line up with this one; `magnification` is the `fitWholeSet` scale for its size divided by its scale, so it is 1 for the whole set and unchanged by rotation.
- **`escapeIterations`** (`Mandelbrot.kt`) – plain Kotlin: iterate `z = z² + c` up to an iteration limit and return the iteration on which the point escapes (`|z| > 2`), or `NOT_ESCAPED` (0) for a point treated as inside the set. Points in the main cardioid or the period-2 bulb are recognised by formula and return `NOT_ESCAPED` without iterating; this changes no result, only the time taken.
- **`iterationLimitForScale`** (`Mandelbrot.kt`) – the iteration limit for a scale: `BASE_ITERATION_LIMIT` (256) at a scale of 0.0025 and above, plus 940 for every tenfold magnification, capped at `ITERATION_LIMIT_CAP` (10,000), which is reached just before the deepest zoom. It depends on the scale only, not on the screen size.
- **`IterationSettings`** (`IterationSettings.kt`) – plain Kotlin: the iteration mode (`SCALE_BASED`, the default, or `FIXED`) and the fixed limit (default 256, allowed 2 to 100,000). `limitFor(scale)` gives the limit for an image: `iterationLimitForScale` or the fixed limit. `parseFixedIterationLimit` validates the text of the "Maximum iteration" field.
- **`formatCoordinate`** (`CoordinateFormat.kt`) – plain Kotlin: a coordinate as plain decimal text with 16 decimals, for the Info view.
- **`formatMagnification`** (`MagnificationFormat.kt`) – plain Kotlin: the magnification as text for the Info view, with one decimal below 10 (a trailing `.0` dropped) and as a whole number with thousands separators from 10 up.
- **`ImageFileName.kt`** – plain Kotlin: `imageFileNameError` rejects an empty name or one containing `/ \ : * ? " < > |`; `pngFileName` trims the name and adds ".png" unless it is already there.
- **`savePngToPictures`** (`ImageSaver.kt`) – writes a bitmap as a PNG to `IMAGE_FOLDER` (`Pictures/KMandelbrot`) through MediaStore on `Dispatchers.IO` (pending until written; no storage permission needed), and returns the name MediaStore used (it numbers a name that is taken, `name (1).png`) or null on failure.
- **`Palette.kt`** – plain Kotlin: `PaletteColors` holds the `MIN_PALETTE_COLORS` (2) to `MAX_PALETTE_COLORS` (4) colours of the palette, from far from the set to its edge (default red, yellow), whether it is `cyclic` (default off) and its `cycleLength` (`MIN_CYCLE_LENGTH` 2 to `MAX_CYCLE_LENGTH` 10,000, default 64; kept while not cyclic). `parseCycleLength` validates the text of the "Cycle length" field. `colorGradient` builds the 256 gradient colours through the stops, evenly spaced, as a straight RGB blend between neighbours (integer arithmetic, so stops fall exactly on an index where they can and the two-colour gradient is the same as before), and `iterationColors` builds the lookup table from the result of `escapeIterations` to an ARGB colour. Entry 0 is black (inside the set, not editable); entry n is the gradient colour at position ln(n) / ln(limit), so the colours come in stepped bands and the gradient always spans 1 iteration (first colour) to the current limit (last colour). A given iteration count therefore gets a colour slightly nearer the first colour as the limit grows with zoom. With a cyclic palette, entry n is instead the colour at position ((n − 1) mod N) / N of a mirrored cycle (linear from the first colour to the last halfway through the cycle and back), independent of the limit.
- **`PaletteBoxes.kt`** – plain Kotlin: the rules for the four colour boxes of the Palette view (`List<Int?>`, null = empty): `paletteBoxes`/`paletteOf` convert from/to `PaletteColors`, `canSelectBox` (box 4 only after box 3), `withBoxColor`, `canRemoveColor` (boxes 3 and 4 when filled) and `withColorRemoved` (later colours move back, so there are no gaps).
- **`PickerColor.kt`** – plain Kotlin: `pickerColor` turns a position of the colour picker (hue 0..360, tone 0 = black, 0.5 = pure hue, 1 = white; the HSL model at full saturation) into an ARGB colour, and `pickerPositionOf` does the reverse.
- The canvas and window backgrounds are black, and a new bitmap starts transparent, so the area that is not yet calculated is black.

### Rules that are easy to get wrong

- Never compute the fractal on the main thread or inside a draw lambda. Render off the main thread, and cancel a render that is in progress when a new one starts.
- Only modify the bitmap on the main thread, so it is never changed while it is being drawn.
- Write pixels in bulk (`IntArray` + `Bitmap.setPixels`), not one `setPixel` call at a time.
- The viewport (centre and scale) must be preserved across rotation and process death: keep it in the ViewModel and in `SavedStateHandle`, never re-derive it from the image size except on a fresh start.
- Every new viewport goes through `clamped`: scale between `Viewport.MIN_SCALE` (1e-13, the `Double` precision limit) and the `fitWholeSet` scale, centre inside the set's rectangle.
- Do not recycle the previous bitmap when replacing it; a frame that is still being drawn may reference it.
- Use `Double` for complex-plane coordinates. Zoom depth is limited by `Double` precision (`Viewport.MIN_SCALE`); that is acceptable for now.
- Do not lock the orientation in the manifest.

## Conventions

- Kotlin code follows `.claude/rules/kotlin-coding-standards.md` and the official Kotlin code style (`kotlin.code.style=official`).
- Kotlin sources live under `app/src/main/java/com/example/kmandelbrot/`, with tests mirroring them in `app/src/test/` (JVM) and `app/src/androidTest/` (device).
- Unit test the viewport mapping, the escape-time calculation, the palette, the palette boxes, the picker colours, the iteration settings, the coordinate format, the magnification format and the image file name; they are pure Kotlin.
- User-visible strings go in `res/values/strings.xml`.

## Git

- The default branch is `main`, tracking `origin/main` on GitHub.
- Commit or push only when asked.
- Commit messages, branch names and pull requests follow `.claude/rules/git-standards.md`.
- `tmp/` holds working files for the task skills (analysis, plans) and is not committed.
