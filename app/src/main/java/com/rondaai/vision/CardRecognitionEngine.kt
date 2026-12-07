package com.rondaai.vision

import android.graphics.Bitmap

/**
 * Contract for the future on-device card detector.
 *
 * The first implementation will be added after collecting varied screenshots
 * from the target game and training/validating a model for its card artwork.
 */
interface CardRecognitionEngine {
    fun recognize(frame: Bitmap): List<CardObservation>
}
