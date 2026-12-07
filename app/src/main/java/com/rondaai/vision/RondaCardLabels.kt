package com.rondaai.vision

import com.rondaai.core.Card
import com.rondaai.core.Deck
import com.rondaai.core.Suit

/**
 * Stable labels for model training and evaluation.
 * Ronda uses ranks 1..7 and 10..12; 8 and 9 are intentionally absent.
 */
object RondaCardLabels {
    val allCards: List<Card> = Deck.cards

    fun labelOf(card: Card): String = "${card.suit.name.lowercase()}_${card.rank}"

    fun cardForLabel(label: String): Card? =
        allCards.firstOrNull { labelOf(it) == label.lowercase() }

    fun cardsForSuit(suit: Suit): List<Card> =
        allCards.filter { it.suit == suit }
}
