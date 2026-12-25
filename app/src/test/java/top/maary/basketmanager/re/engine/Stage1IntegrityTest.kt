package top.maary.basketmanager.re.engine

import org.junit.Assert.*
import org.junit.Test
import top.maary.basketmanager.re.domain.engine.*
import top.maary.basketmanager.re.domain.model.*

class Stage1IntegrityTest {

    private fun buildSquad(teamId: Long, prefix: String): List<Player> {
        return (1..12).map { i ->
            val pos = Position.fromId(((i - 1) % 5) + 1)
            Player(
                id = teamId * 100L + i,
                gameId = 1L,
                teamId = teamId,
                name = "$prefix Player $i",
                age = 24 + (i % 6),
                potential = 7,
                yearsContract = 2,
                salary = 5_000_000,
                positionFirst = pos,
                skillPhysique = 78 + (i % 6),
                skillBlock = 68 + (i % 10),
                skillSteal = 68 + (i % 10),
                skillRebound = 72 + (i % 8),
                skillPass = 74 + (i % 8),
                skillShotInterior = 76 + (i % 8),
                skillShotExterior = 75 + (i % 8),
                skillShotFree = 78 + (i % 6),
                stateEnergy = 99,
                stateForm = 70,
                stateInjury = 0
            )
        }
    }

    @Test
    fun test1000GamesMinutesAndOvertimeConservation() {
        val localSquad = buildSquad(1L, "BOS")
        val visitorSquad = buildSquad(2L, "LAL")
        val localTeam = Team(
            id = 1L,
            gameId = 1L,
            name = "BOS",
            conference = Conference.EAST,
            division = Division.E1_ATLANTIC,
            salaryCap = 70_000_000
        )
        val visitorTeam = Team(
            id = 2L,
            gameId = 1L,
            name = "LAL",
            conference = Conference.WEST,
            division = Division.W3_PACIFIC,
            salaryCap = 70_000_000
        )
        val baseLocalTactic = LineupOptimizer.optimizeLineup(localSquad, Tactic(teamId = 1L))
        val baseVisitorTactic = LineupOptimizer.optimizeLineup(visitorSquad, Tactic(teamId = 2L))

        var non240RegTeamGames = 0
        var invalidOtMinutesTeamGames = 0
        var otGames = 0
        var otRegulationMismatchGames = 0
        var quarterSumMismatchGames = 0
        var playerScoreSumMismatchGames = 0
        var nonOtNonZeroOtScoreGames = 0
        var totalTeamPts = 0L

        for (i in 0 until 1000) {
            val benchImp = (i % 5) + 1
            val localTactic = baseLocalTactic.copy(benchImportance = benchImp)
            val visitorTactic = baseVisitorTactic.copy(benchImportance = benchImp)
            val match = Match(
                id = (i + 1).toLong(),
                gameId = 1L,
                matchday = 1,
                teamLocalId = 1L,
                teamVisitorId = 2L
            )

            val result = MatchSimulationEngine.simulateMatch(
                match = match,
                localTeam = localTeam,
                visitorTeam = visitorTeam,
                localPlayers = localSquad,
                visitorPlayers = visitorSquad,
                localTactic = localTactic,
                visitorTactic = visitorTactic,
                isPlayoffs = false,
                userTeamId = 1L
            )

            val m = result.match
            val lScore = m.localScore!!
            val vScore = m.visitorScore!!
            totalTeamPts += lScore + vScore

            val lReg = m.localQuarter1!! + m.localQuarter2!! + m.localQuarter3!! + m.localQuarter4!!
            val vReg = m.visitorQuarter1!! + m.visitorQuarter2!! + m.visitorQuarter3!! + m.visitorQuarter4!!
            val lOt = m.localOt ?: 0
            val vOt = m.visitorOt ?: 0

            val lMins = result.playerResults.filter { it.teamId == 1L }.sumOf { it.minutesPlayed }
            val vMins = result.playerResults.filter { it.teamId == 2L }.sumOf { it.minutesPlayed }
            val lPtsSum = result.playerResults.filter { it.teamId == 1L }.sumOf { it.points }
            val vPtsSum = result.playerResults.filter { it.teamId == 2L }.sumOf { it.points }

            if (lPtsSum != lScore || vPtsSum != vScore) {
                playerScoreSumMismatchGames++
            }
            if (lReg + lOt != lScore || vReg + vOt != vScore) {
                quarterSumMismatchGames++
            }

            val isOtGame = lOt > 0 || vOt > 0 || lMins > 240 || vMins > 240
            if (isOtGame) {
                otGames++
                if (lReg != vReg) {
                    otRegulationMismatchGames++
                }
                if (lMins < 265 || (lMins - 240) % 25 != 0 || lMins != vMins) {
                    invalidOtMinutesTeamGames++
                }
            } else {
                if (lMins != 240) non240RegTeamGames++
                if (vMins != 240) non240RegTeamGames++
                if (lOt != 0 || vOt != 0) nonOtNonZeroOtScoreGames++
            }
        }

        val avgTeamPoints = totalTeamPts.toDouble() / 2000.0
        println("Stage1 1000-game summary: otGames=$otGames, non240RegTeamGames=$non240RegTeamGames, invalidOtMinutesTeamGames=$invalidOtMinutesTeamGames, otRegulationMismatchGames=$otRegulationMismatchGames, quarterSumMismatchGames=$quarterSumMismatchGames, playerScoreSumMismatchGames=$playerScoreSumMismatchGames, avgTeamPoints=${"%.2f".format(avgTeamPoints)}")

        assertTrue("Expected at least 1 OT game in 1000 evenly matched games", otGames > 0)
        assertEquals("Regulation team minutes must always equal 240", 0, non240RegTeamGames)
        assertEquals("OT team minutes must equal 240 + 25 * otPeriods", 0, invalidOtMinutesTeamGames)
        assertEquals("OT games must be tied at end of regulation (Q1..Q4)", 0, otRegulationMismatchGames)
        assertEquals("Quarter + OT scores must equal total score", 0, quarterSumMismatchGames)
        assertEquals("Player points sum must equal team score", 0, playerScoreSumMismatchGames)
        assertEquals("Non-OT games must have 0 OT points", 0, nonOtNonZeroOtScoreGames)
    }

    @Test
    fun testRuleteExcludesInGameInjuredAndFouledOutPlayers() {
        val localSquad = buildSquad(1L, "BOS")
        val visitorSquad = buildSquad(2L, "LAL")
        val localTeam = Team(id = 1L, gameId = 1L, name = "BOS", conference = Conference.EAST, division = Division.E1_ATLANTIC, salaryCap = 70_000_000)
        val visitorTeam = Team(id = 2L, gameId = 1L, name = "LAL", conference = Conference.WEST, division = Division.W3_PACIFIC, salaryCap = 70_000_000)
        val localTactic = LineupOptimizer.optimizeLineup(localSquad, Tactic(teamId = 1L))
        val visitorTactic = LineupOptimizer.optimizeLineup(visitorSquad, Tactic(teamId = 2L))

        val starters = localTactic.starterIds.mapNotNull { id -> localSquad.find { it.id == id } }
        val reserves = localTactic.reserveIds.mapNotNull { id -> localSquad.find { it.id == id } }
        val boxScores = (starters + reserves).associate { p ->
            p.id to MatchResultBuilder(1L, 1L, p.id, p.name, 1L, 1, minutesPlayed = 24)
        }
        val mods = (starters + reserves).associate { it.id to 0 }

        // 1. Player injured in-game via injuryMap (pre-match stateInjury == 0)
        val injuredStarter = starters[0]
        val injuryMap = mutableMapOf(injuredStarter.id to 5)
        // 2. Player fouled out
        val fouledOutStarter = starters[1]
        boxScores[fouledOutStarter.id]!!.fouls = 6

        val ruleteSingle = RuleteEngine(
            localTeam, visitorTeam,
            starters, reserves,
            starters, reserves,
            localTactic, visitorTactic,
            mods, mods, mods, mods,
            boxScores,
            injuryMap = injuryMap
        )

        var injuredPicked = 0
        var fouledOutPicked = 0
        repeat(500) {
            val picked = ruleteSingle.getRulete(6, 1L)
            if (picked?.id == injuredStarter.id) injuredPicked++
            if (picked?.id == fouledOutStarter.id) fouledOutPicked++
        }
        assertEquals("In-game injured player must never be selected", 0, injuredPicked)
        assertEquals("Fouled-out player must never be selected", 0, fouledOutPicked)

        // 3. All 5 starters injured or fouled out -> must fall back to healthy reserves
        val allOutInjuryMap = mutableMapOf(
            starters[0].id to 4,
            starters[1].id to 3
        )
        val allOutBoxScores = (starters + reserves).associate { p ->
            p.id to MatchResultBuilder(1L, 1L, p.id, p.name, 1L, 1, minutesPlayed = 24)
        }
        allOutBoxScores[starters[2].id]!!.fouls = 6
        allOutBoxScores[starters[3].id]!!.fouls = 6
        allOutBoxScores[starters[4].id]!!.fouls = 6

        val ruleteFallback = RuleteEngine(
            localTeam, visitorTeam,
            starters, reserves,
            starters, reserves,
            localTactic, visitorTactic,
            mods, mods, mods, mods,
            allOutBoxScores,
            injuryMap = allOutInjuryMap
        )

        val starterIdSet = starters.map { it.id }.toSet()
        var unavailableStarterPicked = 0
        repeat(500) {
            val picked = ruleteFallback.getRulete(6, 1L)
            if (picked != null && picked.id in starterIdSet) unavailableStarterPicked++
        }
        assertEquals("Unavailable starters must never be picked when healthy reserves remain", 0, unavailableStarterPicked)
    }

    @Test
    fun testDailyStateEvolutionPreservedAcrossDevelopmentTick() {
        val player = Player(
            id = 13L,
            gameId = 1L,
            teamId = 1L,
            name = "Recovering Guard",
            age = 22,
            potential = 8,
            yearsContract = 2,
            salary = 4_000_000,
            positionFirst = Position.POINT_GUARD,
            skillPhysique = 75,
            skillBlock = 50,
            skillSteal = 65,
            skillRebound = 55,
            skillPass = 76,
            skillShotInterior = 72,
            skillShotExterior = 74,
            skillShotFree = 78,
            stateEnergy = 88,
            stateForm = 60,
            stateInjury = 1
        )
        val currentDay = 3 // id % 10 == currentDay % 10 == 3
        assertEquals(player.id % 10, currentDay.toLong() % 10)

        val evo = PlayerDevelopmentEngine.evolveDailyPlayerState(player)
        assertTrue("Player with 1 day injury remaining should recover", evo.recoveredFromInjury)
        assertEquals(0, evo.updatedPlayer.stateInjury)

        val recentStats = (1..5).map { d ->
            MatchResult(
                matchId = d.toLong(),
                gameId = 1L,
                playerId = player.id,
                playerName = player.name,
                teamId = 1L,
                matchday = d,
                minutesPlayed = 28,
                points = 18,
                rebounds = 4,
                passesOk = 6
            )
        }
        val devReport = PlayerDevelopmentEngine.developPlayerAuthentic(
            player = evo.updatedPlayer,
            recentResults = recentStats,
            currentMatchday = currentDay,
            userTeamId = 1L
        )
        assertEquals("Development must not roll back injury recovery", 0, devReport.updatedPlayer.stateInjury)
        assertEquals("Development must preserve evolved form", evo.updatedPlayer.stateForm, devReport.updatedPlayer.stateForm)
        assertEquals("Development must preserve evolved energy", evo.updatedPlayer.stateEnergy, devReport.updatedPlayer.stateEnergy)
    }

    @Test
    fun testRenewalBirdRights120PercentCapEnforcement() {
        fun capTestPlayer(id: Long, name: String, yearsContract: Int, salary: Int, pos: Position) = Player(
            id = id,
            gameId = 1L,
            teamId = 1L,
            name = name,
            age = 26,
            potential = 7,
            yearsContract = yearsContract,
            salary = salary,
            positionFirst = pos,
            skillPhysique = 75,
            skillBlock = 65,
            skillSteal = 65,
            skillRebound = 65,
            skillPass = 70,
            skillShotInterior = 72,
            skillShotExterior = 72,
            skillShotFree = 75
        )

        val salaryCap = 70_000_000 // 120% Bird cap = 84_000_000
        val activeOthers = listOf(
            capTestPlayer(1L, "Star A", 3, 30_000_000, Position.SMALL_FORWARD),
            capTestPlayer(2L, "Star B", 2, 28_000_000, Position.POWER_FORWARD),
            capTestPlayer(3L, "Guard C", 1, 22_000_000, Position.POINT_GUARD)
        )
        val expiringTarget = capTestPlayer(4L, "Expiring D", 0, 0, Position.CENTER)
        val extendingTarget = capTestPlayer(5L, "Extending E", 1, 12_000_000, Position.SHOOTING_GUARD)

        val rosterForExpiring = activeOthers + expiringTarget
        val expiringRoom = ContractEngine.calculateRenewalCapAvailable(salaryCap, rosterForExpiring, expiringTarget.id)
        assertEquals(4_000_000, expiringRoom)

        val rosterForExtending = activeOthers + extendingTarget
        val extendingRoom = ContractEngine.calculateRenewalCapAvailable(salaryCap, rosterForExtending, extendingTarget.id)
        assertEquals("Target player's own existing salary must be excluded", 4_000_000, extendingRoom)

        assertTrue("Exact boundary 4M must be allowed", ContractEngine.canAffordRenewal(4_000_000, expiringRoom))
        assertFalse("5M exceeding 4M room must be rejected", ContractEngine.canAffordRenewal(5_000_000, expiringRoom))
        assertTrue("Minimum contract 950K must be allowed within room", ContractEngine.canAffordRenewal(950_000, expiringRoom))
        assertTrue("Minimum contract 950K must be allowed even over cap", ContractEngine.canAffordRenewal(950_000, -5_000_000))

        // After renewing expiringTarget at 4M for 1 year, next renewal sees 0 room
        val rosterAfterRenew = activeOthers + expiringTarget.copy(yearsContract = 1, salary = 4_000_000) + extendingTarget
        val nextRoom = ContractEngine.calculateRenewalCapAvailable(salaryCap, rosterAfterRenew, extendingTarget.id)
        assertEquals(0, nextRoom)
        assertFalse(ContractEngine.canAffordRenewal(1_000_000, nextRoom))
        assertTrue(ContractEngine.canAffordRenewal(950_000, nextRoom))
    }
}
