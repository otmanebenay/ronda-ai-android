package com.rondaai.core

/**
 * Scoring rules confirmed from the user's description of the target app.
 *
 * Base round points: each captured card beyond the first 20 scores one point.
 * Mesa and other verified bonuses are added separately.
 *
 * Golpe and Tringla are intentionally not inferred here until their exact
 * conditions and values are confirmed.
 */
object ScoreCalculator {
    const val CARDS_WITHOUT_POINTS = 20
    const val MATCH_TARGET = 41

    fun cardPoints(capturedCardCount: Int): Int {
        require(capturedCardCount >= 0) { "Captured card count cannot be negative" }
        return (capturedCardCount - CARDS_WITHOUT_POINTS).coerceAtLeast(0)
    }

    fun roundPoints(
        capturedCardCount: Int,
        mesaCount: Int = 0,
        verifiedSpecialPoints: Int = 0
    ): Int {
        require(mesaCount >= 0) { "Mesa count cannot be negative" }
        require(verifiedSpecialPoints >= 0) { "Special points cannot be negative" }
        return cardPoints(capturedCardCount) + mesaCount + verifiedSpecialPoints
    }

    fun hasWon(matchPoints: Int): Boolean {
        require(matchPoints >= 0) { "Match points cannot be negative" }
        return matchPoints >= MATCH_TARGET
    }
}

data class MatchScore(
    val teamOne: Int = 0,
    val teamTwo: Int = 0
) {
    init {
        require(teamOne >= 0 && teamTwo >= 0)
    }

    fun addRound(teamOneRoundPoints: Int, teamTwoRoundPoints: Int): MatchScore {
        require(teamOneRoundPoints >= 0 && teamTwoRoundPoints >= 0)
        return copy(
            teamOne = teamOne + teamOneRoundPoints,
            teamTwo = teamTwo + teamTwoRoundPoints
        )
    }

    fun winner(): Team? = when {
        ScoreCalculator.hasWon(teamOne) && teamOne > teamTwo -> Team.ONE
        ScoreCalculator.hasWon(teamTwo) && teamTwo > teamOne -> Team.TWO
        else -> null
    }
}

enum class Team {
    ONE, TWO
}
