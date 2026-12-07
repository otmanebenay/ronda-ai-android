package com.rondaai.vision

import com.rondaai.core.Card

/**
 * A detected card and its location in the captured frame.
 * Coordinates are normalized to the image size (0.0..1.0).
 */
data class NormalizedBounds(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    init {
        require(left in 0f..1f && top in 0f..1f)
        require(right in 0f..1f && bottom in 0f..1f)
        require(left <= right && top <= bottom)
    }
}

data class CardObservation(
    val card: Card,
    val confidence: Float,
    val bounds: NormalizedBounds
) {
    init {
        require(confidence in 0f..1f)
    }
}
