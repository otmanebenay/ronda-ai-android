package com.rondaai.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoreCalculatorTest {
    @Test
    fun cardsBeyondTwentyScoreOnePointEach() {
        assertEquals(0, ScoreCalculator.cardPoints(20))
        assertEquals(1, ScoreCalculator.cardPoints(21))
        assertEquals(2, ScoreCalculator.cardPoints(22))
        assertEquals(3, ScoreCalculator.cardPoints(23))
        assertEquals(4, ScoreCalculator.cardPoints(24))
    }

    @Test
    fun mesaAndVerifiedBonusesAreAddedSeparately() {
        assertEquals(3, ScoreCalculator.roundPoints(
            capturedCardCount = 22,
            mesaCount = 1
        ))
        assertEquals(5, ScoreCalculator.roundPoints(
            capturedCardCount = 22,
            mesaCount = 1,
            verifiedSpecialPoints = 2
        ))
    }

    @Test
    fun matchTargetIsFortyOnePoints() {
        assertFalse(ScoreCalculator.hasWon(40))
        assertTrue(ScoreCalculator.hasWon(41))
        assertTrue(ScoreCalculator.hasWon(42))
    }

    @Test
    fun matchScoreAddsRoundPointsAndDetectsWinner() {
        val score = MatchScore(teamOne = 39, teamTwo = 30)
            .addRound(teamOneRoundPoints = 2, teamTwoRoundPoints = 1)

        assertEquals(41, score.teamOne)
        assertEquals(31, score.teamTwo)
        assertEquals(Team.ONE, score.winner())
    }
}
