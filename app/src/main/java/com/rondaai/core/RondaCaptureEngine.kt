package com.rondaai.core

/**
 * Capture behavior confirmed with the user for the example:
 * table [5, 6, 7] + played rank 5 => capture all three cards.
 *
 * The table list must be supplied in its visual/game order.
 * This implementation captures the matching card and immediately
 * following cards whose ranks increase by exactly one.
 */
data class CaptureResult(
    val capturedCards: List<Card>,
    val remainingTable: List<Card>
)

object RondaCaptureEngine {

    fun capture(playedCard: Card, tableCards: List<Card>): CaptureResult {
        val matchIndex = tableCards.indexOfFirst { it.rank == playedCard.rank }

        if (matchIndex < 0) {
            return CaptureResult(
                capturedCards = emptyList(),
                remainingTable = tableCards + playedCard
            )
        }

        var endIndex = matchIndex
        var expectedRank = playedCard.rank + 1

        while (endIndex + 1 < tableCards.size) {
            val nextCard = tableCards[endIndex + 1]
            if (nextCard.rank != expectedRank) break
            endIndex++
            expectedRank++
        }

        val captured = tableCards.subList(matchIndex, endIndex + 1)
        val remaining = tableCards.filterIndexed { index, _ ->
            index !in matchIndex..endIndex
        }

        return CaptureResult(
            capturedCards = captured,
            remainingTable = remaining
        )
    }
}
