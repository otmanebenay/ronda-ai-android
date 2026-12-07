package com.rondaai.core

object Deck {
    val cards: List<Card> = Suit.values().flatMap { suit ->
        (1..7).map { rank -> Card(suit, rank) } +
            listOf(10, 11, 12).map { rank -> Card(suit, rank) }
    }

    init {
        check(cards.size == 40) { "The Spanish Ronda deck must contain 40 cards" }
        check(cards.map(Card::id).distinct().size == 40) {
            "Every card in the deck must have a unique id"
        }
    }

    fun shuffled(): List<Card> = cards.shuffled()
}
