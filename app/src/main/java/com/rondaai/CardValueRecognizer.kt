package com.rondaai

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

/**
 * First-pass on-device OCR for the central card area.
 * It extracts only supported Ronda values and never uploads the image.
 */
class CardValueRecognizer {
    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    fun recognize(bitmap: Bitmap, onComplete: (List<String>, String?) -> Unit) {
        val left = (bitmap.width * 0.32f).toInt().coerceIn(0, bitmap.width - 1)
        val top = (bitmap.height * 0.20f).toInt().coerceIn(0, bitmap.height - 1)
        val right = (bitmap.width * 0.70f).toInt().coerceIn(left + 1, bitmap.width)
        val bottom = bitmap.height
        val crop = Bitmap.createBitmap(bitmap, left, top, right - left, bottom - top)
        val enlarged = Bitmap.createScaledBitmap(crop, crop.width * 2, crop.height * 2, true)
        val input = InputImage.fromBitmap(enlarged, 0)

        recognizer.process(input)
            .addOnSuccessListener { result ->
                val allowed = setOf("1", "2", "3", "4", "5", "6", "7", "10", "11", "12")
                val values = result.textBlocks
                    .flatMap { it.lines }
                    .flatMap { line -> line.text.split(Regex("[^0-9]+")) }
                    .map { it.trim() }
                    .filter { it in allowed }
                onComplete(values, null)
                enlarged.recycle()
                crop.recycle()
            }
            .addOnFailureListener { error ->
                onComplete(emptyList(), error.localizedMessage ?: "تعذرت قراءة الصورة")
                enlarged.recycle()
                crop.recycle()
            }
    }

    fun close() {
        recognizer.close()
    }
}
