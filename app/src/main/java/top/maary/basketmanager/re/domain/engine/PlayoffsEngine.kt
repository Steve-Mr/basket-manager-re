package top.maary.basketmanager.re.domain.engine

import top.maary.basketmanager.re.domain.model.*

object PlayoffsEngine {

    fun generatePlayoffFirstRound(gameId: Long, eastStandings: List<StandingsItem>, westStandings: List<StandingsItem>): List<PlayoffSeries> {
        val series = mutableListOf<PlayoffSeries>()
        if (eastStandings.size < 8 || westStandings.size < 8) return series

        // Eastern Conference Round 1 (1v8, 4v5, 2v7, 3v6)
        series.add(createSeries(gameId, Conference.EAST, 1, 1, 8, eastStandings[0].teamId, eastStandings[7].teamId))
        series.add(createSeries(gameId, Conference.EAST, 1, 4, 5, eastStandings[3].teamId, eastStandings[4].teamId))
        series.add(createSeries(gameId, Conference.EAST, 1, 2, 7, eastStandings[1].teamId, eastStandings[6].teamId))
        series.add(createSeries(gameId, Conference.EAST, 1, 3, 6, eastStandings[2].teamId, eastStandings[5].teamId))

        // Western Conference Round 1 (1v8, 4v5, 2v7, 3v6)
        series.add(createSeries(gameId, Conference.WEST, 1, 1, 8, westStandings[0].teamId, westStandings[7].teamId))
        series.add(createSeries(gameId, Conference.WEST, 1, 4, 5, westStandings[3].teamId, westStandings[4].teamId))
        series.add(createSeries(gameId, Conference.WEST, 1, 2, 7, westStandings[1].teamId, westStandings[6].teamId))
        series.add(createSeries(gameId, Conference.WEST, 1, 3, 6, westStandings[2].teamId, westStandings[5].teamId))

        return series
    }

    fun generateConferenceSemifinals(
        gameId: Long,
        round1Series: List<PlayoffSeries>,
        standings: List<StandingsItem> = emptyList()
    ): List<PlayoffSeries> {
        val nextRound = mutableListOf<PlayoffSeries>()
        val eastRound1 = round1Series.filter { it.conference == Conference.EAST }
        val westRound1 = round1Series.filter { it.conference == Conference.WEST }
        val standingsMap = standings.associateBy { it.teamId }

        if (eastRound1.size >= 4 && eastRound1.all { it.winnerTeamId != null }) {
            val w1 = winnerWithSeed(eastRound1[0])!!
            val w4 = winnerWithSeed(eastRound1[1])!!
            val w2 = winnerWithSeed(eastRound1[2])!!
            val w3 = winnerWithSeed(eastRound1[3])!!

            val (s1a, s1b) = orderMatchupByRecord(w1, w4, standingsMap)
            val (s2a, s2b) = orderMatchupByRecord(w2, w3, standingsMap)
            nextRound.add(createSeries(gameId, Conference.EAST, 2, s1a.second, s1b.second, s1a.first, s1b.first))
            nextRound.add(createSeries(gameId, Conference.EAST, 2, s2a.second, s2b.second, s2a.first, s2b.first))
        }

        if (westRound1.size >= 4 && westRound1.all { it.winnerTeamId != null }) {
            val w1 = winnerWithSeed(westRound1[0])!!
            val w4 = winnerWithSeed(westRound1[1])!!
            val w2 = winnerWithSeed(westRound1[2])!!
            val w3 = winnerWithSeed(westRound1[3])!!

            val (s1a, s1b) = orderMatchupByRecord(w1, w4, standingsMap)
            val (s2a, s2b) = orderMatchupByRecord(w2, w3, standingsMap)
            nextRound.add(createSeries(gameId, Conference.WEST, 2, s1a.second, s1b.second, s1a.first, s1b.first))
            nextRound.add(createSeries(gameId, Conference.WEST, 2, s2a.second, s2b.second, s2a.first, s2b.first))
        }

        return nextRound
    }

    fun generateConferenceFinals(
        gameId: Long,
        round2Series: List<PlayoffSeries>,
        standings: List<StandingsItem> = emptyList()
    ): List<PlayoffSeries> {
        val nextRound = mutableListOf<PlayoffSeries>()
        val eastRound2 = round2Series.filter { it.conference == Conference.EAST }
        val westRound2 = round2Series.filter { it.conference == Conference.WEST }
        val standingsMap = standings.associateBy { it.teamId }

        if (eastRound2.size >= 2 && eastRound2.all { it.winnerTeamId != null }) {
            val w1 = winnerWithSeed(eastRound2[0])!!
            val w2 = winnerWithSeed(eastRound2[1])!!
            val (fa, fb) = orderMatchupByRecord(w1, w2, standingsMap)
            nextRound.add(createSeries(gameId, Conference.EAST, 3, fa.second, fb.second, fa.first, fb.first))
        }

        if (westRound2.size >= 2 && westRound2.all { it.winnerTeamId != null }) {
            val w1 = winnerWithSeed(westRound2[0])!!
            val w2 = winnerWithSeed(westRound2[1])!!
            val (fa, fb) = orderMatchupByRecord(w1, w2, standingsMap)
            nextRound.add(createSeries(gameId, Conference.WEST, 3, fa.second, fb.second, fa.first, fb.first))
        }

        return nextRound
    }

    fun generateNbaFinals(
        gameId: Long,
        round3Series: List<PlayoffSeries>,
        standings: List<StandingsItem> = emptyList()
    ): PlayoffSeries? {
        val eastConfFinal = round3Series.find { it.conference == Conference.EAST }
        val westConfFinal = round3Series.find { it.conference == Conference.WEST }
        val eastWinner = eastConfFinal?.let { winnerWithSeed(it) }
        val westWinner = westConfFinal?.let { winnerWithSeed(it) }

        if (eastWinner != null && westWinner != null) {
            val standingsMap = standings.associateBy { it.teamId }
            val (homeChamp, awayChamp) = orderMatchupByRecord(eastWinner, westWinner, standingsMap)
            return PlayoffSeries(
                id = 0,
                gameId = gameId,
                conference = null,
                round = 4,
                seed1 = homeChamp.second,
                seed2 = awayChamp.second,
                team1Id = homeChamp.first,
                team2Id = awayChamp.first,
                team1Wins = 0,
                team2Wins = 0,
                winnerTeamId = null
            )
        }
        return null
    }

    fun getRoundGameDays(round: Int): List<Int> {
        return when (round) {
            1 -> listOf(168, 170, 172, 174, 176, 178, 180)
            2 -> listOf(183, 185, 187, 189, 191, 193, 195)
            3 -> listOf(198, 200, 202, 204, 206, 208, 210)
            4 -> listOf(213, 215, 217, 219, 221, 223, 225)
            else -> emptyList()
        }
    }

    fun hasBetterRegularSeasonRecord(
        teamAId: Long,
        teamBId: Long,
        standingsMap: Map<Long, StandingsItem>,
        fallbackSeedA: Int = 99,
        fallbackSeedB: Int = 99
    ): Boolean {
        val a = standingsMap[teamAId]
        val b = standingsMap[teamBId]
        if (a != null && b != null) {
            if (a.gamesWon != b.gamesWon) return a.gamesWon > b.gamesWon
            if (a.pointDiff != b.pointDiff) return a.pointDiff > b.pointDiff
            if (a.pointsScored != b.pointsScored) return a.pointsScored > b.pointsScored
        }
        return fallbackSeedA <= fallbackSeedB
    }

    fun buildPlayoffMatchForGameIndex(series: PlayoffSeries, gameIndex: Int): Match? {
        val gameDays = getRoundGameDays(series.round)
        val matchday = gameDays.getOrNull(gameIndex) ?: return null
        val (homeId, awayId) = determinePlayoffHomeTeam(series, gameIndex)
        val name = when (series.round) {
            1 -> "Playoffs R1 G${gameIndex + 1}"
            2 -> "Playoffs Semis G${gameIndex + 1}"
            3 -> "Conf Finals G${gameIndex + 1}"
            else -> "World Finals G${gameIndex + 1}"
        }
        return Match(
            id = 0,
            gameId = series.gameId,
            matchday = matchday,
            teamLocalId = homeId,
            teamVisitorId = awayId,
            name = name,
            isPlayed = false
        )
    }

    fun buildInitialSeriesMatches(series: PlayoffSeries): List<Match> {
        return (0 until 4).mapNotNull { gameIndex ->
            buildPlayoffMatchForGameIndex(series, gameIndex)
        }
    }

    private fun winnerWithSeed(series: PlayoffSeries): Pair<Long, Int>? {
        val winnerId = series.winnerTeamId ?: return null
        val winnerSeed = if (winnerId == series.team1Id) series.seed1 else series.seed2
        return winnerId to winnerSeed
    }

    private fun orderMatchupByRecord(
        a: Pair<Long, Int>,
        b: Pair<Long, Int>,
        standingsMap: Map<Long, StandingsItem>
    ): Pair<Pair<Long, Int>, Pair<Long, Int>> {
        return if (hasBetterRegularSeasonRecord(a.first, b.first, standingsMap, a.second, b.second)) {
            a to b
        } else {
            b to a
        }
    }

    fun determinePlayoffHomeTeam(series: PlayoffSeries, gameIndexInSeries: Int): Pair<Long, Long> {
        // 2-2-1-1-1 NBA Playoff format
        val isTeam1Home = when (gameIndexInSeries) {
            0, 1, 4, 6 -> true
            else -> false
        }
        return if (isTeam1Home) series.team1Id to series.team2Id else series.team2Id to series.team1Id
    }

    fun updateSeriesAfterMatch(series: PlayoffSeries, winnerTeamId: Long): PlayoffSeries {
        val t1Wins = if (winnerTeamId == series.team1Id) series.team1Wins + 1 else series.team1Wins
        val t2Wins = if (winnerTeamId == series.team2Id) series.team2Wins + 1 else series.team2Wins
        val seriesWinner = when {
            t1Wins >= 4 -> series.team1Id
            t2Wins >= 4 -> series.team2Id
            else -> null
        }
        return series.copy(
            team1Wins = t1Wins,
            team2Wins = t2Wins,
            winnerTeamId = seriesWinner
        )
    }

    private fun createSeries(
        gameId: Long,
        conference: Conference,
        round: Int,
        seed1: Int,
        seed2: Int,
        team1Id: Long,
        team2Id: Long
    ): PlayoffSeries {
        return PlayoffSeries(
            id = 0,
            gameId = gameId,
            conference = conference,
            round = round,
            seed1 = seed1,
            seed2 = seed2,
            team1Id = team1Id,
            team2Id = team2Id,
            team1Wins = 0,
            team2Wins = 0,
            winnerTeamId = null
        )
    }
}
