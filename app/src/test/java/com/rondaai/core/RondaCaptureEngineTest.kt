package com.rondaai.core

import org.junit.Assert.assertEquals
import org.junit.Test

class RondaCaptureEngineTest {

    @Test
    fun matchingFiveCapturesFiveSixAndSeven() {
        val table = listOf(
            Card(Suit.OROS, 5),
            Card(Suit.COPAS, 6),
            Card(Suit.BASTOS, 7)
        )

        val result = RondaCaptureEngine.capture(Card(Suit.ESPADAS, 5), table)

        assertEquals(table, result.capturedCards)
        assertEquals(emptyList<Card>(), result.remainingTable)
    }

    @Test
    fun noMatchLeavesPlayedCardOnTable() {
        val table = listOf(Card(Suit.OROS, 2), Card(Suit.COPAS, 4))
        val played = Card(Suit.BASTOS, 5)

        val result = RondaCaptureEngine.capture(played, table)

        assertEquals(emptyList<Card>(), result.capturedCards)
        assertEquals(table + played, result.remainingTable)
    }

    @Test
    fun sequenceStopsWhenNextRankIsMissing() {
        val table = listOf(
            Card(Suit.OROS, 5),
            Card(Suit.COPAS, 6),
            Card(Suit.BASTOS, 7),
            Card(Suit.ESPADAS, 10)
        )

        val result = RondaCaptureEngine.capture(Card(Suit.OROS, 5), table)

        assertEquals(table.take(3), result.capturedCards)
        assertEquals(listOf(table.last()), result.remainingTable)
    }
}
