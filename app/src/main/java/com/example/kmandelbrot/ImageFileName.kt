package com.example.kmandelbrot

/** Characters that file browsers and MediaStore do not accept in a file name. */
private const val INVALID_FILE_NAME_CHARACTERS = "/\\:*?\"<>|"

private const val PNG_EXTENSION = ".png"

/** Why a name cannot be used as an image file name. */
enum class FileNameError { EMPTY, INVALID_CHARACTER }

/** Checks the name typed in the save dialog: the reason it cannot be used, or null if it can. */
fun imageFileNameError(name: String): FileNameError? = when {
    name.isBlank() -> FileNameError.EMPTY
    name.any { it in INVALID_FILE_NAME_CHARACTERS } -> FileNameError.INVALID_CHARACTER
    else -> null
}

/**
 * The file name to save [name] under: trimmed, with ".png" added unless the user already typed it
 * (in any case). [name] must be valid, i.e. [imageFileNameError] returns null for it.
 */
fun pngFileName(name: String): String {
    require(imageFileNameError(name) == null) { "invalid file name: $name" }
    val trimmed = name.trim()
    return if (trimmed.endsWith(PNG_EXTENSION, ignoreCase = true)) trimmed else "$trimmed$PNG_EXTENSION"
}
