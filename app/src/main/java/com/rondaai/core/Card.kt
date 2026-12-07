package com.rondaai.core

/**
 * A card from the 40-card Spanish deck used by Ronda.
 * Valid ranks are 1..7 and 10..12.
 */
enum class Suit {
    OROS, COPAS, ESPADAS, BASTOS
}

data class Card(
    val suit: Suit,
    val rank: Int
) {
    init {
        require(rank in 1..7 || rank in 10..12) {
            "A Ronda card rank must be 1..7 or 10..12"
        }
    }

    val id: String
        get() = "${suit.name.lowercase()}_$rank"

    val displayName: String
        get() = when (rank) {
            10 -> "Sota"
            11 -> "Caballo"
            12 -> "Rey"
            else -> rank.toString()
        }
}
