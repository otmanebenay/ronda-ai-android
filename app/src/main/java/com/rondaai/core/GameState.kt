package com.rondaai.core

/**
 * Neutral game-state model. Rule-specific capture/scoring behavior will be
 * added only after confirming the exact rules of the target Ronda app.
 */
data class GameState(
    val playerHand: List<Card> = emptyList(),
    val tableCards: List<Card> = emptyList(),
    val playedCards: Set<Card> = emptySet(),
    val capturedCards: List<Card> = emptyList()
) {
    fun knownCards(): Set<Card> =
        playerHand.toSet() + tableCards.toSet() + playedCards + capturedCards

    fun remainingCards(): List<Card> =
        Deck.cards.filterNot { it in knownCards() }

    fun isConsistent(): Boolean {
        val allCards = playerHand + tableCards + playedCards + capturedCards
        return allCards.size == allCards.toSet().size &&
            allCards.all { it in Deck.cards }
    }
}
