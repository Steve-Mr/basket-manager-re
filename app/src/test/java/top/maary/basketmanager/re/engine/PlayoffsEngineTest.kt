package top.maary.basketmanager.re.engine

import org.junit.Assert.*
import org.junit.Test
import top.maary.basketmanager.re.domain.engine.PlayoffsEngine
import top.maary.basketmanager.re.domain.model.*

class PlayoffsEngineTest {

    @Test
    fun testPlayoffProgressionThroughAllRounds() {
        val gameId = 1L

        // 1. Create Standings for 8 East and 8 West teams
        val eastStandings = (1..8).map { seed ->
            StandingsItem(
                teamId = seed.toLong(),
                teamName = "East Team $seed",
                conference = Conference.EAST,
                division = Division.E1_ATLANTIC,
                gamesWon = 60 - seed * 2,
                gamesLost = 22 + seed * 2,
                pointsScored = 8000,
                pointsAllowed = 7500
            )
        }

        val westStandings = (9..16).map { seed ->
            val rank = seed - 8
            StandingsItem(
                teamId = seed.toLong(),
                teamName = "West Team $rank",
                conference = Conference.WEST,
                division = Division.W3_PACIFIC,
                gamesWon = 60 - rank * 2,
                gamesLost = 22 + rank * 2,
                pointsScored = 8000,
                pointsAllowed = 7500
            )
        }

        // 2. Round 1 Generation
        val round1Series = PlayoffsEngine.generatePlayoffFirstRound(gameId, eastStandings, westStandings)
        assertEquals(8, round1Series.size)
        assertEquals(4, round1Series.count { it.conference == Conference.EAST })
        assertEquals(4, round1Series.count { it.conference == Conference.WEST })

        // Check 1v8 matchup
        val east1v8 = round1Series.find { it.conference == Conference.EAST && it.seed1 == 1 && it.seed2 == 8 }
        assertNotNull(east1v8)
        assertEquals(1L, east1v8!!.team1Id)
        assertEquals(8L, east1v8.team2Id)

        // Simulate Round 1 winners (Higher seeds win 4-0)
        val finishedRound1 = round1Series.map { s ->
            s.copy(team1Wins = 4, team2Wins = 0, winnerTeamId = s.team1Id)
        }

        // 3. Conference Semifinals Generation
        val semis = PlayoffsEngine.generateConferenceSemifinals(gameId, finishedRound1)
        assertEquals(4, semis.size)
        assertEquals(2, semis.count { it.conference == Conference.EAST })
        assertEquals(2, semis.count { it.conference == Conference.WEST })

        // Simulate Semis winners (Higher seeds win 4-1)
        val finishedSemis = semis.map { s ->
            s.copy(team1Wins = 4, team2Wins = 1, winnerTeamId = s.team1Id)
        }

        // 4. Conference Finals Generation
        val confFinals = PlayoffsEngine.generateConferenceFinals(gameId, finishedSemis)
        assertEquals(2, confFinals.size)
        val eastFinal = confFinals.find { it.conference == Conference.EAST }
        val westFinal = confFinals.find { it.conference == Conference.WEST }
        assertNotNull(eastFinal)
        assertNotNull(westFinal)

        // Simulate Conference Champions
        val finishedEastFinal = eastFinal!!.copy(team1Wins = 4, team2Wins = 2, winnerTeamId = eastFinal.team1Id)
        val finishedWestFinal = westFinal!!.copy(team1Wins = 4, team2Wins = 3, winnerTeamId = westFinal.team1Id)

        // 5. NBA Finals Generation
        val nbaFinals = PlayoffsEngine.generateNbaFinals(gameId, listOf(finishedEastFinal, finishedWestFinal))
        assertNotNull(nbaFinals)
        assertEquals(4, nbaFinals!!.round)
        assertNull(nbaFinals.conference)
        assertEquals(finishedEastFinal.winnerTeamId, nbaFinals.team1Id)
        assertEquals(finishedWestFinal.winnerTeamId, nbaFinals.team2Id)

        // 6. Home/Away 2-2-1-1-1 distribution test
        val (h1, a1) = PlayoffsEngine.determinePlayoffHomeTeam(nbaFinals, 0) // Game 1
        assertEquals(nbaFinals.team1Id, h1)
        val (h3, a3) = PlayoffsEngine.determinePlayoffHomeTeam(nbaFinals, 2) // Game 3
        assertEquals(nbaFinals.team2Id, h3)
        val (h7, a7) = PlayoffsEngine.determinePlayoffHomeTeam(nbaFinals, 6) // Game 7
        assertEquals(nbaFinals.team1Id, h7)
    }

    @Test
    fun testUpdateSeriesAfterMatch() {
        val series = PlayoffSeries(
            id = 1,
            gameId = 1,
            conference = Conference.EAST,
            round = 1,
            seed1 = 1,
            seed2 = 8,
            team1Id = 100,
            team2Id = 200,
            team1Wins = 3,
            team2Wins = 2,
            winnerTeamId = null
        )

        // Team 1 wins game 6 -> reaches 4 wins -> clinched series
        val updated = PlayoffsEngine.updateSeriesAfterMatch(series, winnerTeamId = 100)
        assertEquals(4, updated.team1Wins)
        assertEquals(2, updated.team2Wins)
        assertEquals(100L, updated.winnerTeamId)
    }

    @Test
    fun testUpsetEightSeedDoesNotInheritOneSeedHomeCourt() {
        val standings = listOf(
            StandingsItem(teamId = 1L, teamName = "E1", conference = Conference.EAST, division = Division.E1_ATLANTIC, gamesWon = 62, gamesLost = 20, pointsScored = 8500, pointsAllowed = 7800),
            StandingsItem(teamId = 2L, teamName = "E2", conference = Conference.EAST, division = Division.E1_ATLANTIC, gamesWon = 56, gamesLost = 26, pointsScored = 8300, pointsAllowed = 7900),
            StandingsItem(teamId = 3L, teamName = "E3", conference = Conference.EAST, division = Division.E1_ATLANTIC, gamesWon = 54, gamesLost = 28, pointsScored = 8200, pointsAllowed = 7900),
            StandingsItem(teamId = 4L, teamName = "E4", conference = Conference.EAST, division = Division.E1_ATLANTIC, gamesWon = 50, gamesLost = 32, pointsScored = 8100, pointsAllowed = 7950),
            StandingsItem(teamId = 5L, teamName = "E5", conference = Conference.EAST, division = Division.E1_ATLANTIC, gamesWon = 48, gamesLost = 34, pointsScored = 8050, pointsAllowed = 8000),
            StandingsItem(teamId = 6L, teamName = "E6", conference = Conference.EAST, division = Division.E1_ATLANTIC, gamesWon = 46, gamesLost = 36, pointsScored = 8000, pointsAllowed = 8050),
            StandingsItem(teamId = 7L, teamName = "E7", conference = Conference.EAST, division = Division.E1_ATLANTIC, gamesWon = 44, gamesLost = 38, pointsScored = 7950, pointsAllowed = 8100),
            StandingsItem(teamId = 8L, teamName = "E8", conference = Conference.EAST, division = Division.E1_ATLANTIC, gamesWon = 42, gamesLost = 40, pointsScored = 7900, pointsAllowed = 8150)
        )
        val westStandings = (9..16).map { idx ->
            StandingsItem(teamId = idx.toLong(), teamName = "W${idx - 8}", conference = Conference.WEST, division = Division.W3_PACIFIC, gamesWon = 62 - (idx - 9) * 2, gamesLost = 20 + (idx - 9) * 2, pointsScored = 8200, pointsAllowed = 7900)
        }

        val r1 = PlayoffsEngine.generatePlayoffFirstRound(1L, standings, westStandings).map { s ->
            // East 8-seed upsets 1-seed!
            val winner = if (s.conference == Conference.EAST && s.seed1 == 1 && s.seed2 == 8) s.team2Id else s.team1Id
            s.copy(winnerTeamId = winner, team1Wins = if (winner == s.team1Id) 4 else 2, team2Wins = if (winner == s.team2Id) 4 else 2)
        }

        val semis = PlayoffsEngine.generateConferenceSemifinals(1L, r1, standings + westStandings)
        val eastSemi1 = semis.first { it.conference == Conference.EAST && setOf(it.team1Id, it.team2Id) == setOf(4L, 8L) }
        assertEquals("4-seed (50W) must have home-court over 8-seed (42W)", 4L, eastSemi1.team1Id)
        assertEquals(8L, eastSemi1.team2Id)
        assertEquals(4, eastSemi1.seed1)
        assertEquals(8, eastSemi1.seed2)
        assertEquals(4L, PlayoffsEngine.determinePlayoffHomeTeam(eastSemi1, 0).first)
        assertEquals(4L, PlayoffsEngine.determinePlayoffHomeTeam(eastSemi1, 1).first)
        assertEquals(8L, PlayoffsEngine.determinePlayoffHomeTeam(eastSemi1, 2).first)
        assertEquals(4L, PlayoffsEngine.determinePlayoffHomeTeam(eastSemi1, 6).first)
    }

    @Test
    fun testFinalsHomeCourtFollowsRegularSeasonRecordAndTiebreakers() {
        val eastConfFinal = PlayoffSeries(1, 1L, Conference.EAST, 3, 1, 2, team1Id = 10L, team2Id = 11L, team1Wins = 4, team2Wins = 2, winnerTeamId = 10L)
        val westConfFinal = PlayoffSeries(2, 1L, Conference.WEST, 3, 1, 2, team1Id = 20L, team2Id = 21L, team1Wins = 4, team2Wins = 1, winnerTeamId = 20L)

        // Case 1: West has more wins (60 vs 52)
        val standingsWins = listOf(
            StandingsItem(teamId = 10L, teamName = "EAST", conference = Conference.EAST, division = Division.E1_ATLANTIC, gamesWon = 52, gamesLost = 30, pointsScored = 8200, pointsAllowed = 7900),
            StandingsItem(teamId = 20L, teamName = "WEST", conference = Conference.WEST, division = Division.W3_PACIFIC, gamesWon = 60, gamesLost = 22, pointsScored = 8100, pointsAllowed = 7800)
        )
        val finalsWins = PlayoffsEngine.generateNbaFinals(1L, listOf(eastConfFinal, westConfFinal), standingsWins)!!
        assertEquals(20L, finalsWins.team1Id)
        assertEquals(10L, finalsWins.team2Id)

        // Case 2: Tied wins (55 vs 55), West has higher pointDiff (+400 vs +200)
        val standingsDiff = listOf(
            StandingsItem(teamId = 10L, teamName = "EAST", conference = Conference.EAST, division = Division.E1_ATLANTIC, gamesWon = 55, gamesLost = 27, pointsScored = 8200, pointsAllowed = 8000),
            StandingsItem(teamId = 20L, teamName = "WEST", conference = Conference.WEST, division = Division.W3_PACIFIC, gamesWon = 55, gamesLost = 27, pointsScored = 8400, pointsAllowed = 8000)
        )
        val finalsDiff = PlayoffsEngine.generateNbaFinals(1L, listOf(eastConfFinal, westConfFinal), standingsDiff)!!
        assertEquals(20L, finalsDiff.team1Id)

        // Case 3: Tied wins and pointDiff (+200), West has higher pointsScored (8500 vs 8200)
        val standingsScored = listOf(
            StandingsItem(teamId = 10L, teamName = "EAST", conference = Conference.EAST, division = Division.E1_ATLANTIC, gamesWon = 55, gamesLost = 27, pointsScored = 8200, pointsAllowed = 8000),
            StandingsItem(teamId = 20L, teamName = "WEST", conference = Conference.WEST, division = Division.W3_PACIFIC, gamesWon = 55, gamesLost = 27, pointsScored = 8500, pointsAllowed = 8300)
        )
        val finalsScored = PlayoffsEngine.generateNbaFinals(1L, listOf(eastConfFinal, westConfFinal), standingsScored)!!
        assertEquals(20L, finalsScored.team1Id)
    }

    @Test
    fun testPreScheduledInitialMatchesAndGame5To7Creation() {
        val series = PlayoffSeries(1L, 1L, Conference.EAST, 1, 1, 8, team1Id = 100L, team2Id = 200L, team1Wins = 0, team2Wins = 0, winnerTeamId = null)
        val initial = PlayoffsEngine.buildInitialSeriesMatches(series)
        assertEquals(4, initial.size)
        assertEquals(listOf(168, 170, 172, 174), initial.map { it.matchday })
        assertEquals(listOf(100L, 100L, 200L, 200L), initial.map { it.teamLocalId })
        assertEquals(listOf(200L, 200L, 100L, 100L), initial.map { it.teamVisitorId })

        val g5 = PlayoffsEngine.buildPlayoffMatchForGameIndex(series, 4)!!
        val g6 = PlayoffsEngine.buildPlayoffMatchForGameIndex(series, 5)!!
        val g7 = PlayoffsEngine.buildPlayoffMatchForGameIndex(series, 6)!!
        assertEquals(listOf(176, 178, 180), listOf(g5.matchday, g6.matchday, g7.matchday))
        assertEquals(listOf(100L, 200L, 100L), listOf(g5.teamLocalId, g6.teamLocalId, g7.teamLocalId))
    }
}
