package com.example.kmandelbrot

/**
 * The colour boxes of the Palette view for [palette]: [MAX_PALETTE_COLORS] entries in reading order, null
 * for an empty box. The first [MIN_PALETTE_COLORS] boxes are never empty, and filled boxes always come
 * before empty ones.
 */
fun paletteBoxes(palette: PaletteColors): List<Int?> = List(MAX_PALETTE_COLORS) { palette.colors.getOrNull(it) }

/** The palette made of the filled boxes, in order. */
fun paletteOf(boxes: List<Int?>): PaletteColors = PaletteColors(boxes.filterNotNull())

/** A box can be selected if it is one of the first two or the box before it has a colour. */
fun canSelectBox(boxes: List<Int?>, index: Int): Boolean = index < MIN_PALETTE_COLORS || boxes[index - 1] != null

/** The boxes with [color] in box [index], which must be selectable. */
fun withBoxColor(boxes: List<Int?>, index: Int, color: Int): List<Int?> {
    require(canSelectBox(boxes, index)) { "box $index cannot be selected" }
    return boxes.mapIndexed { i, boxColor -> if (i == index) color else boxColor }
}

/** Only the optional boxes can be emptied, and only when they have a colour. */
fun canRemoveColor(boxes: List<Int?>, index: Int): Boolean = index >= MIN_PALETTE_COLORS && boxes[index] != null

/** The boxes with box [index] emptied; the colours after it move one box back, so there are no gaps. */
fun withColorRemoved(boxes: List<Int?>, index: Int): List<Int?> {
    require(canRemoveColor(boxes, index)) { "box $index cannot be emptied" }
    return boxes.filterIndexed { i, _ -> i != index } + null
}
