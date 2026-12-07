package com.rondaai.core

/**
 * Initial analysis utilities.
 * This deliberately does not choose a move yet: legal moves depend on the
 * exact rules and variant used by the target Ronda game.
 */
object RondaEngine {
    fun remainingCards(state: GameState): List<Card> =
        state.remainingCards()

    fun validate(state: GameState): Boolean =
        state.isConsistent()

    fun unseenCardsBySuit(state: GameState): Map<Suit, List<Card>> =
        state.remainingCards().groupBy(Card::suit)
}
