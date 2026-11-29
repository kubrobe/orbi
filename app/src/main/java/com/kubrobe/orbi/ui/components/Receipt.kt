package com.kubrobe.orbi.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kubrobe.orbi.R

/** Loads a stored receipt photo off the main thread and draws it. [description] is read by TalkBack. */
@Composable
fun ReceiptImage(name: String, load: suspend (String) -> Bitmap?, description: String, modifier: Modifier = Modifier, fit: Boolean = false) {
    val image by produceState<ImageBitmap?>(initialValue = null, name) { value = load(name)?.asImageBitmap() }
    Box(modifier, contentAlignment = Alignment.Center) {
        val bitmap = image
        if (bitmap == null) {
            CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
        } else {
            Image(
                bitmap,
                contentDescription = description,
                contentScale = if (fit) ContentScale.Fit else ContentScale.Crop,
                modifier = if (fit) Modifier.fillMaxWidth().heightIn(max = 480.dp) else Modifier.matchParentSize(),
            )
        }
    }
}

@Composable
fun ReceiptViewerDialog(name: String, load: suspend (String) -> Bitmap?, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { ReceiptImage(name, load, stringResource(R.string.receipt_photo), Modifier.fillMaxWidth(), fit = true) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } },
    )
}
