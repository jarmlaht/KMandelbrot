package com.example.kmandelbrot

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource

/**
 * Asks for the file name of the image to save. The name starts as the current time in milliseconds and is
 * kept across rotation while the dialog is open. [canSave] is false while the image is still being
 * calculated, which disables Save. [onSave] gets the name to save under (from [pngFileName]).
 * Cancel, back and tapping outside the dialog call [onCancel].
 */
@Composable
fun SaveImageDialog(canSave: Boolean, onSave: (fileName: String) -> Unit, onCancel: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(System.currentTimeMillis().toString()) }
    val error = imageFileNameError(name)

    // Dark colours, like the info/settings view.
    MaterialTheme(colorScheme = darkColorScheme()) {
        AlertDialog(
            onDismissRequest = onCancel,
            title = { Text(stringResource(R.string.save_image)) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.file_name)) },
                    suffix = { Text(stringResource(R.string.png_extension)) },
                    isError = error != null,
                    supportingText = {
                        when (error) {
                            FileNameError.EMPTY -> Text(stringResource(R.string.file_name_empty))
                            FileNameError.INVALID_CHARACTER -> Text(stringResource(R.string.file_name_invalid))
                            null -> Unit
                        }
                    },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = { onSave(pngFileName(name)) }, enabled = canSave && error == null) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = onCancel) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}
