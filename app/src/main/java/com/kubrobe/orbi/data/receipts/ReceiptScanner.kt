package com.kubrobe.orbi.data.receipts

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.kubrobe.orbi.domain.CurrencyCode
import com.kubrobe.orbi.domain.ReceiptParser
import com.kubrobe.orbi.domain.ReceiptScan
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Reads a receipt photo with Google's on-device text recognition. The picture never leaves the phone.
 * The bundled model reads Latin letters and digits, so the total is found reliably even on Cyrillic
 * receipts, while a Cyrillic shop name may not be.
 */
class ReceiptScanner {
    /** Returns null when the text could not be read at all. */
    suspend fun scan(bitmap: Bitmap, currency: CurrencyCode): ReceiptScan? {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        return try {
            val lines = suspendCancellableCoroutine<List<String>?> { cont ->
                recognizer.process(InputImage.fromBitmap(bitmap, 0))
                    .addOnSuccessListener { text ->
                        cont.resume(text.textBlocks.flatMap { block -> block.lines.map { it.text } })
                    }
                    .addOnFailureListener { cont.resume(null) }
            }
            lines?.let { ReceiptParser.parse(it, currency) }
        } finally {
            recognizer.close()
        }
    }
}
