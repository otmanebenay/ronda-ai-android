package com.rondaai.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeckTest {
    @Test
    fun deckContainsExactlyFortyUniqueCards() {
        assertEquals(40, Deck.cards.size)
        assertEquals(40, Deck.cards.map(Card::id).distinct().size)
    }

    @Test
    fun deckExcludesRanksEightAndNine() {
        assertTrue(Deck.cards.none { it.rank == 8 || it.rank == 9 })
    }

    @Test
    fun everySuitHasTenCards() {
        Suit.values().forEach { suit ->
            assertEquals(10, Deck.cards.count { it.suit == suit })
        }
    }

    @Test
    fun allExpectedRanksArePresent() {
        val expected = setOf(1, 2, 3, 4, 5, 6, 7, 10, 11, 12)
        assertEquals(expected, Deck.cards.map(Card::rank).toSet())
        assertFalse(Deck.cards.any { it.rank !in expected })
    }
}
