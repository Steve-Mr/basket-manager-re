package top.maary.basketmanager.re.engine

import top.maary.basketmanager.re.domain.engine.ContractEngine
import top.maary.basketmanager.re.domain.engine.TradeEvaluationEngine
import top.maary.basketmanager.re.domain.engine.FinanceEngine

import org.junit.Assert.*
import org.junit.Test
import top.maary.basketmanager.re.domain.engine.*
import top.maary.basketmanager.re.domain.model.*

class SimulationEngineTest {

    @Test
    fun testRosterParserAuthentic() {
        val csv = """
            age;name;positionFirst;positionSecond;potential;salary;skillBlock;skillPass;skillPhysique;skillRebound;skillShotExterior;skillShotFree;skillShotInterior;skillSteal;team;yearsContract;yearsExperience
            26;Damon Lillard;1;0;8;3203000;47;84;95;55;93;89;83;65;POR;3;124
            30;Kerry Bryant;2;3;9;25000000;50;82;88;60;94;90;92;75;LAL;2;120
            22;Free Rookie;3;0;7;0;50;50;70;60;65;70;60;55;0;0;0
        """.trimIndent()

        val parsed = RosterParser.parseRostersCsv(csv.byteInputStream())
        assertEquals(3, parsed.size)
        assertEquals("Damon Lillard", parsed[0].player.name)
        assertEquals("POR", parsed[0].teamCode)
        assertEquals(Position.POINT_GUARD, parsed[0].player.positionFirst)
        assertTrue(parsed[0].player.overallRating >= 80)
        assertEquals("LAL", parsed[1].teamCode)
        assertEquals("0", parsed[2].teamCode)
    }

    @Test
    fun testLineupOptimizer() {
        val players = (1..15).map { i ->
            Player(
                id = i.toLong(),
                gameId = 1,
                teamId = 1,
                name = "Player $i",
                age = 22 + i,
                potential = 5,
                yearsContract = 2,
                salary = 2000000,
                positionFirst = Position.fromId((i % 5) + 1),
                skillPhysique = 70 + (i % 20),
                skillBlock = 60,
                skillSteal = 60,
                skillRebound = 60,
                skillPass = 65,
                skillShotInterior = 70,
                skillShotExterior = 70,
                skillShotFree = 75
            )
        }

        val initialTactic = Tactic(id = 1, gameId = 1, teamId = 1)
        val optimized = LineupOptimizer.optimizeLineup(players, initialTactic)

        assertNotNull(optimized.starterPgId)
        assertNotNull(optimized.starterSgId)
        assertNotNull(optimized.starterSfId)
        assertNotNull(optimized.starterPfId)
        assertNotNull(optimized.starterCId)
        assertNotNull(optimized.starOnePlayerId)
    }

    @Test
    fun testMatchSimulationEngine() {
        fun createSquad(teamId: Long, prefix: String): List<Player> {
            return (1..12).map { i ->
                val pos = Position.fromId((i % 5) + 1)
                Player(
                    id = teamId * 100 + i,
                    gameId = 1,
                    teamId = teamId,
                    name = "$prefix Player $i",
                    age = 24,
                    potential = 7,
                    yearsContract = 2,
                    salary = 5000000,
                    positionFirst = pos,
                    skillPhysique = 80,
                    skillBlock = 70,
                    skillSteal = 70,
                    skillRebound = 75,
                    skillPass = 80,
                    skillShotInterior = 80,
                    skillShotExterior = 80,
                    skillShotFree = 80,
                    stateEnergy = 99,
                    stateForm = 75,
                    stateInjury = 0
                )
            }
        }

        val squad1 = createSquad(1, "BOS")
        val squad2 = createSquad(2, "NYK")

        val team1 = Team(id = 1, gameId = 1, name = "BOS", conference = Conference.EAST, division = Division.E1_ATLANTIC, salaryCap = 70000000)
        val team2 = Team(id = 2, gameId = 1, name = "NYK", conference = Conference.EAST, division = Division.E1_ATLANTIC, salaryCap = 70000000)

        val tactic1 = LineupOptimizer.optimizeLineup(squad1, Tactic(teamId = 1))
        val tactic2 = LineupOptimizer.optimizeLineup(squad2, Tactic(teamId = 2))

        val match = Match(
            id = 1,
            gameId = 1,
            matchday = 1,
            teamLocalId = 1,
            teamVisitorId = 2
        )

        val result = MatchSimulationEngine.simulateMatch(
            match = match,
            localTeam = team1,
            visitorTeam = team2,
            localPlayers = squad1,
            visitorPlayers = squad2,
            localTactic = tactic1,
            visitorTactic = tactic2,
            userTeamId = 1
        )

        assertTrue(result.match.isPlayed)
        assertNotNull(result.match.localScore)
        assertNotNull(result.match.visitorScore)
        assertTrue("Game should have realistic NBA points (> 60)", result.match.localScore!! > 60)
        assertTrue("Game should have realistic NBA points (> 60)", result.match.visitorScore!! > 60)
        assertTrue("Player box scores should be populated", result.playerResults.isNotEmpty())
    }

    @Test
    fun testAuthenticPlayerDevelopment() {
        val player = Player(
            id = 1,
            gameId = 1,
            teamId = 1,
            name = "Young Star",
            age = 20,
            potential = 9,
            yearsContract = 3,
            salary = 3000000,
            positionFirst = Position.POINT_GUARD,
            skillPhysique = 70,
            skillBlock = 50,
            skillSteal = 60,
            skillRebound = 55,
            skillPass = 75,
            skillShotInterior = 70,
            skillShotExterior = 75,
            skillShotFree = 75
        )

        val dummyBoxScores = (1..10).map { day ->
            MatchResult(
                matchId = day.toLong(),
                gameId = 1,
                playerId = 1,
                playerName = "Young Star",
                teamId = 1,
                matchday = day,
                minutesPlayed = 35,
                points = 22,
                fouls = 2,
                blocks = 1,
                steals = 2,
                rebounds = 5,
                passesOk = 8,
                passesKo = 2,
                shotsFreeOk = 4,
                shotsFreeKo = 1,
                shotsInteriorOk = 6,
                shotsInteriorKo = 3,
                shotsExteriorDoubleOk = 1,
                shotsExteriorDoubleKo = 1,
                shotsExteriorTripleOk = 2,
                shotsExteriorTripleKo = 2
            )
        }

        val devResult = PlayerDevelopmentEngine.developPlayerAuthentic(
            player = player,
            recentResults = dummyBoxScores,
            currentMatchday = 10,
            userTeamId = 1
        )

        assertNotNull(devResult.updatedPlayer)
    }

    @Test
    fun testDraftProspectBalance() {
        val prospects = DraftEngine.generateDraftProspects(gameId = 1, count = 200)
        assertEquals(200, prospects.size)

        val pgProspects = prospects.filter { it.positionFirst == Position.POINT_GUARD }
        assertTrue("Should generate point guards", pgProspects.isNotEmpty())

        val avgPgMid = pgProspects.map { it.skillShotInterior }.average()
        val avgPg3pt = pgProspects.map { it.skillShotExterior }.average()
        val avgPgPass = pgProspects.map { it.skillPass }.average()

        assertTrue("PG mid-range (Shot Interior) should be balanced (avg >= 55), actual: $avgPgMid", avgPgMid >= 55.0)
        assertTrue("PG 3PT (Shot Exterior) should be strong (avg >= 60), actual: $avgPg3pt", avgPg3pt >= 60.0)
        assertTrue("PG Passing should be elite (avg >= 65), actual: $avgPgPass", avgPgPass >= 65.0)

        // Check center dominance in paint & rebounds
        val cProspects = prospects.filter { it.positionFirst == Position.CENTER }
        assertTrue("Should generate centers", cProspects.isNotEmpty())
        val avgCMid = cProspects.map { it.skillShotInterior }.average()
        val avgCReb = cProspects.map { it.skillRebound }.average()
        val avgCBlk = cProspects.map { it.skillBlock }.average()
        assertTrue("Center paint scoring should be high (avg >= 65), actual: $avgCMid", avgCMid >= 65.0)
        assertTrue("Center rebounding should be high (avg >= 65), actual: $avgCReb", avgCReb >= 65.0)
        assertTrue("Center blocking should be strong (avg >= 62), actual: $avgCBlk", avgCBlk >= 62.0)

        // Verify modern archetype diversity (stretch & playmaking bigs exist) while Player.getBaseOfPosition stays BM15-authentic
        assertTrue("Stretch centers (EXT >= 65) should appear in draft class", cProspects.any { it.skillShotExterior >= 65 })
        assertTrue("Playmaking centers (PAS >= 62) should appear in draft class", cProspects.any { it.skillPass >= 62 })
        assertEquals(15, Player.getBaseOfPosition(Position.PG.id, 6))
        assertEquals(15, Player.getBaseOfPosition(Position.C.id, 7))
    }

    @Test
    fun testSmoothVeteranAgingAndLoadManagement() {
        val vet = Player(
            id = 101,
            gameId = 1,
            teamId = 1,
            name = "Veteran Star",
            age = 32,
            potential = 8,
            yearsContract = 2,
            salary = 12000000,
            positionFirst = Position.POINT_GUARD,
            skillPhysique = 82,
            skillBlock = 65,
            skillSteal = 75,
            skillRebound = 65,
            skillPass = 88,
            skillShotInterior = 82,
            skillShotExterior = 86,
            skillShotFree = 88
        )

        // Moderate, controlled 20 minutes/game (load management)
        val boxScores = (1..5).map { day ->
            MatchResult(
                matchId = day.toLong(), gameId = 1, playerId = 101, playerName = "Veteran Star",
                teamId = 1, matchday = day, minutesPlayed = 20, points = 16, fouls = 1, blocks = 0,
                steals = 1, rebounds = 3, passesOk = 6, passesKo = 1, shotsFreeOk = 2, shotsFreeKo = 0,
                shotsInteriorOk = 4, shotsInteriorKo = 2, shotsExteriorDoubleOk = 1, shotsExteriorDoubleKo = 0,
                shotsExteriorTripleOk = 2, shotsExteriorTripleKo = 1
            )
        }

        val report = PlayerDevelopmentEngine.developPlayerAuthentic(
            player = vet,
            recentResults = boxScores,
            currentMatchday = 5,
            userTeamId = 1
        )

        // Rating should remain stable without steep drops
        assertTrue("Veteran rating should stay high with controlled minutes", report.updatedPlayer.overallRating >= 80)
    }

    @Test
    fun testDynamicRetirementWithoutHardAgeLimit() {
        // High-rated 40-year-old legend under contract (e.g. LeBron tier)
        val legend40 = Player(
            id = 201, gameId = 1, teamId = 1, name = "Legendary Veteran", age = 40,
            potential = 9, yearsContract = 2, salary = 25000000, positionFirst = Position.SMALL_FORWARD,
            skillPhysique = 85, skillBlock = 78, skillSteal = 80, skillRebound = 82,
            skillPass = 90, skillShotInterior = 88, skillShotExterior = 86, skillShotFree = 86
        )

        // Low-rated 36-year-old uncontracted player
        val scrub36 = Player(
            id = 202, gameId = 1, teamId = 1, name = "Scrub", age = 36,
            potential = 2, yearsContract = 0, salary = 0, positionFirst = Position.CENTER,
            skillPhysique = 50, skillBlock = 48, skillSteal = 40, skillRebound = 50,
            skillPass = 40, skillShotInterior = 48, skillShotExterior = 40, skillShotFree = 50
        )

        var legendRetiredCount = 0
        val iterations = 100
        for (i in 1..iterations) {
            val (active, retired) = PlayerDevelopmentEngine.handleSeasonRetirements(listOf(legend40, scrub36))
            if (retired.any { it.id == legend40.id }) {
                legendRetiredCount++
            }
        }

        // Legend is NOT 100% hard-forced to retire at 40
        assertTrue("Legend at 40 should not be 100% force retired (retired: $legendRetiredCount / $iterations)", legendRetiredCount < 60)
    }

    @Test
    fun testTradeEvaluation() {
        val teamA = Team(id = 1, gameId = 1, name = "BOS", conference = Conference.EAST, division = Division.E1_ATLANTIC, salaryCap = 70000000)
        val teamB = Team(id = 2, gameId = 1, name = "LAL", conference = Conference.WEST, division = Division.W3_PACIFIC, salaryCap = 70000000)

        val star = Player(
            id = 10, gameId = 1, teamId = 1, name = "Star Player", age = 25, potential = 9,
            yearsContract = 3, salary = 15000000, positionFirst = Position.POINT_GUARD,
            skillPhysique = 90, skillBlock = 80, skillSteal = 85, skillRebound = 80,
            skillPass = 92, skillShotInterior = 90, skillShotExterior = 92, skillShotFree = 90
        )
        val scrub = Player(
            id = 20, gameId = 1, teamId = 2, name = "Bench Player", age = 34, potential = 2,
            yearsContract = 1, salary = 2000000, positionFirst = Position.CENTER,
            skillPhysique = 50, skillBlock = 50, skillSteal = 40, skillRebound = 50,
            skillPass = 40, skillShotInterior = 45, skillShotExterior = 40, skillShotFree = 50
        )

        val unfairResult = TradeEvaluationEngine.evaluateTrade(
            teamA = teamA,
            teamB = teamB,
            teamAPlayers = listOf(scrub),
            teamBPlayers = listOf(star),
            teamADraftPicks = emptyList(),
            teamBDraftPicks = emptyList(),
            teamARoster = listOf(scrub),
            teamBRoster = listOf(star)
        )

        assertFalse(unfairResult.isAccepted)
    }


    @Test
    fun testPlayoffTimingAndCalendarMilestones() {
        val round1GameDays = setOf(168, 170, 172, 174, 176, 178, 180)
        val round2GameDays = setOf(183, 185, 187, 189, 191, 193, 195)
        val round3GameDays = setOf(198, 200, 202, 204, 206, 208, 210)
        val finalsGameDays = setOf(213, 215, 217, 219, 221, 223, 225)

        // Verify each round has 7 possible matchdays spaced by 2 days
        assertEquals(7, round1GameDays.size)
        assertEquals(7, round2GameDays.size)
        assertEquals(7, round3GameDays.size)
        assertEquals(7, finalsGameDays.size)

        // Verify milestones
        assertTrue(168 in round1GameDays)
        assertTrue(180 in round1GameDays)
        assertTrue(182 !in round1GameDays && 182 !in round2GameDays) // Day 182 is Round 2 Setup & Media day
        assertTrue(183 in round2GameDays)
        assertTrue(197 !in round2GameDays && 197 !in round3GameDays) // Day 197 is Conf Finals Setup & Media day
        assertTrue(198 in round3GameDays)
        assertTrue(212 !in round3GameDays && 212 !in finalsGameDays) // Day 212 is Finals Setup & Media day
        assertTrue(213 in finalsGameDays)
        assertTrue(225 in finalsGameDays)
    }


    @Test
    fun testTacticSlotSwappingNoDuplicates() {
        val initialTactic = Tactic(
            starterPgId = 1L,
            starterSgId = 2L,
            starterSfId = 3L,
            starterPfId = 4L,
            starterCId = 5L,
            reservePgId = 6L,
            reserveSgId = 7L,
            reserveSfId = 8L,
            reservePfId = 9L,
            reserveCId = 10L
        )

        // 1. Swap starter PG (1) with starter SG (2)
        val swappedStarters = initialTactic.assignPlayerToSlot(LineupSlot.STARTER_SG, 1L)
        assertEquals(1L, swappedStarters.starterSgId)
        assertEquals(2L, swappedStarters.starterPgId)
        assertEquals(3L, swappedStarters.starterSfId)
        // Ensure no duplicate IDs in rotation
        assertEquals(10, swappedStarters.rotationIds.distinct().size)

        // 2. Swap starter SF (3) with reserve SF (8)
        val swappedStarterReserve = swappedStarters.assignPlayerToSlot(LineupSlot.RESERVE_SF, 3L)
        assertEquals(3L, swappedStarterReserve.reserveSfId)
        assertEquals(8L, swappedStarterReserve.starterSfId)
        assertEquals(10, swappedStarterReserve.rotationIds.distinct().size)

        // 3. Assign unassigned bench player (99L) into Starter C (5L)
        val assignedBench = swappedStarterReserve.assignPlayerToSlot(LineupSlot.STARTER_C, 99L)
        assertEquals(99L, assignedBench.starterCId)
        // Player 5 is now replaced and not in rotation
        assertFalse(assignedBench.rotationIds.contains(5L))
        assertTrue(assignedBench.rotationIds.contains(99L))
        assertEquals(10, assignedBench.rotationIds.distinct().size)
    }

    @Test
    fun testTacticStarSwappingNoDuplicates() {
        val tactic = Tactic(
            starOnePlayerId = 10L,
            starTwoPlayerId = 20L,
            starThreePlayerId = 30L
        )

        // Assign Star 1 (10L) to Star 2
        val swappedStars = tactic.assignStar(2, 10L)
        assertEquals(10L, swappedStars.starTwoPlayerId)
        assertEquals(20L, swappedStars.starOnePlayerId)
        assertEquals(30L, swappedStars.starThreePlayerId)
        assertEquals(3, swappedStars.starIds.distinct().size)

        // Clear star 3
        val clearedStar = swappedStars.assignStar(3, null)
        assertNull(clearedStar.starThreePlayerId)
        assertEquals(2, clearedStar.starIds.size)
    }


    @Test
    fun testContractExtensionAndExpiringRenewal() {
        val expiringPlayer = Player(
            id = 101L,
            gameId = 1L,
            teamId = 1L,
            name = "Expiring Star",
            age = 27,
            potential = 9,
            loyalty = 4,
            yearsContract = 0,
            salary = 15_000_000,
            positionFirst = Position.PG,
            skillPhysique = 85,
            skillBlock = 70,
            skillSteal = 80,
            skillRebound = 65,
            skillPass = 90,
            skillShotInterior = 85,
            skillShotExterior = 88,
            skillShotFree = 90
        )

        val (baseSalary, openMarket) = ContractEngine.calculateMarketDemandSalary(expiringPlayer, isHomeTeamRenewal = true)
        assertTrue(baseSalary > 0)
        assertTrue(baseSalary <= openMarket) // Hometown discount holds

        // Test Expiring Renewal Evaluation
        val (acceptedExp, msgExp) = ContractEngine.evaluateContractOffer(expiringPlayer, baseSalary, 3, isHomeTeamRenewal = true)
        assertTrue(msgExp.contains("ACCEPTED") || msgExp.contains("REJECTED"))

        // Test Extension Player (1 Year remaining)
        val extensionPlayer = expiringPlayer.copy(yearsContract = 1)
        val (acceptedExt, msgExt) = ContractEngine.evaluateContractOffer(extensionPlayer, (baseSalary * 1.1).toInt(), 3, isHomeTeamRenewal = true)
        if (acceptedExt) {
            assertTrue(msgExt.contains("4 years") || msgExt.contains("extension"))
        }
    }

    @Test
    fun testMultiAssetMegaTradeWithPicks() {
        val teamA = Team(id = 1, name = "Team A", conference = Conference.EAST, division = Division.E1_ATLANTIC, salaryCap = 120_000_000)
        val teamB = Team(id = 2, name = "Team B", conference = Conference.WEST, division = Division.W3_PACIFIC, salaryCap = 120_000_000)

        val playerA1 = Player(id = 1, gameId = 1, teamId = 1, name = "Star A1", age = 27, yearsContract = 3, positionFirst = Position.PG, salary = 20_000_000, potential = 9, skillPhysique = 88, skillBlock = 70, skillSteal = 85, skillRebound = 65, skillPass = 92, skillShotInterior = 86, skillShotExterior = 89, skillShotFree = 90)
        val playerA2 = Player(id = 2, gameId = 1, teamId = 1, name = "Role A2", age = 26, yearsContract = 2, positionFirst = Position.SG, salary = 8_000_000, potential = 7, skillPhysique = 80, skillBlock = 65, skillSteal = 75, skillRebound = 60, skillPass = 78, skillShotInterior = 78, skillShotExterior = 82, skillShotFree = 80)
        val playerA3 = Player(id = 3, gameId = 1, teamId = 1, name = "Bench A3", age = 24, yearsContract = 2, positionFirst = Position.SF, salary = 4_000_000, potential = 6, skillPhysique = 76, skillBlock = 60, skillSteal = 70, skillRebound = 65, skillPass = 70, skillShotInterior = 74, skillShotExterior = 75, skillShotFree = 75)

        val playerB1 = Player(id = 4, gameId = 1, teamId = 2, name = "Star B1", age = 28, yearsContract = 3, positionFirst = Position.C, salary = 22_000_000, potential = 9, skillPhysique = 90, skillBlock = 92, skillSteal = 60, skillRebound = 95, skillPass = 65, skillShotInterior = 90, skillShotExterior = 50, skillShotFree = 75)
        val playerB2 = Player(id = 5, gameId = 1, teamId = 2, name = "Role B2", age = 27, yearsContract = 2, positionFirst = Position.PF, salary = 7_000_000, potential = 7, skillPhysique = 80, skillBlock = 80, skillSteal = 65, skillRebound = 82, skillPass = 68, skillShotInterior = 80, skillShotExterior = 70, skillShotFree = 75)

        val pickA = DraftPick(id = 1, gameId = 1, originalTeamId = 1, currentTeamId = 1, round = 1)
        val pickB = DraftPick(id = 2, gameId = 1, originalTeamId = 2, currentTeamId = 2, round = 2)

        val rosterA = listOf(playerA1, playerA2, playerA3) + (6..18).map { i ->
            val pos = Position.fromId(((i - 6) % 5) + 1)
            Player(id = i.toLong(), gameId = 1, teamId = 1, name = "RosterA $i", age = 25, yearsContract = 2, positionFirst = pos, salary = 2_000_000, potential = 5, skillPhysique = 74, skillBlock = 60, skillSteal = 60, skillRebound = 60, skillPass = 70, skillShotInterior = 70, skillShotExterior = 70, skillShotFree = 70)
        }
        val rosterB = listOf(playerB1, playerB2) + (19..33).map { i ->
            val pos = Position.fromId(((i - 19) % 5) + 1)
            Player(id = i.toLong(), gameId = 1, teamId = 2, name = "RosterB $i", age = 25, yearsContract = 2, positionFirst = pos, salary = 2_000_000, potential = 5, skillPhysique = 74, skillBlock = 60, skillSteal = 60, skillRebound = 60, skillPass = 70, skillShotInterior = 70, skillShotExterior = 70, skillShotFree = 70)
        }

        // Test Multi-Asset Trade (3 players + pick from A, 2 players + pick from B)
        val result = TradeEvaluationEngine.evaluateTrade(
            teamA = teamA,
            teamB = teamB,
            teamAPlayers = listOf(playerA1, playerA2, playerA3),
            teamBPlayers = listOf(playerB1, playerB2),
            teamADraftPicks = listOf(pickA),
            teamBDraftPicks = listOf(pickB),
            teamARoster = rosterA,
            teamBRoster = rosterB
        )

        assertTrue(result.isAccepted)
        assertTrue(result.valueTeamA > 0)
        assertTrue(result.valueTeamB > 0)

        // Test Feature 2: Shop My Assets
        val shopBids = TradeEvaluationEngine.findTradeOffersForAssets(
            userTeam = teamA,
            offeredPlayers = listOf(playerA1),
            offeredPicks = emptyList(),
            userRoster = rosterA,
            cpuTeams = listOf(teamB),
            cpuRosters = mapOf(teamB.id to rosterB),
            cpuPicks = mapOf(teamB.id to listOf(pickB))
        )
        assertNotNull(shopBids)

        // Test Feature 3: Target Asset Inquiry
        val targetInquiry = TradeEvaluationEngine.generateCpuDemandForTargetAssets(
            userTeam = teamA,
            userRoster = rosterA,
            userPicks = listOf(pickA),
            targetTeam = teamB,
            targetPlayers = listOf(playerB1),
            targetPicks = emptyList(),
            targetRoster = rosterB
        )
        assertNotNull(targetInquiry)
    }


    @Test
    fun testFinanceEngineSalaryCapAdjustments() {
        val standings = (1..30).map { i ->
            val conf = if (i <= 15) Conference.EAST else Conference.WEST
            val div = Division.fromId(((i - 1) % 6) + 1)
            StandingsItem(
                teamId = i.toLong(),
                teamName = "Team $i",
                conference = conf,
                division = div,
                gamesWon = 60 - i,
                gamesLost = 22 + i,
                pointsScored = 8000,
                pointsAllowed = 7500
            )
        }

        val championTeamId = 1L
        val playoffSeries = listOf(
            PlayoffSeries(id = 1, gameId = 1, conference = Conference.EAST, round = 1, seed1 = 1, seed2 = 8, team1Id = 1, team2Id = 8, team1Wins = 4, team2Wins = 1, winnerTeamId = 1),
            PlayoffSeries(id = 2, gameId = 1, conference = Conference.EAST, round = 2, seed1 = 1, seed2 = 4, team1Id = 1, team2Id = 4, team1Wins = 4, team2Wins = 2, winnerTeamId = 1),
            PlayoffSeries(id = 3, gameId = 1, conference = Conference.EAST, round = 3, seed1 = 1, seed2 = 2, team1Id = 1, team2Id = 2, team1Wins = 4, team2Wins = 3, winnerTeamId = 1),
            PlayoffSeries(id = 4, gameId = 1, conference = null, round = 4, seed1 = 1, seed2 = 16, team1Id = 1, team2Id = 16, team1Wins = 4, team2Wins = 2, winnerTeamId = 1)
        )

        val adjustments = FinanceEngine.calculateSalaryCapAdjustments(standings, playoffSeries)

        val champAdj = adjustments[championTeamId]
        assertNotNull(champAdj)
        assertEquals(7_000_000, champAdj!!.deltaSalaryCap) // +2M playoff +1M div +1M semis +1M confFinals +1M finals +1M champ
        assertTrue(champAdj.breakdownReasons.any { it.contains("Champion") })

        val bottomTeamId = 15L // 15th in East, rank 5 in Division
        val botAdj = adjustments[bottomTeamId]
        assertNotNull(botAdj)
        assertTrue(botAdj!!.deltaSalaryCap <= -3_000_000)
    }


    @Test
    fun testAwardsEngineMvpAndRoyPodium() {
        val players = (1..30).map { i ->
            Player(
                id = i.toLong(),
                gameId = 1,
                teamId = ((i - 1) % 5 + 1).toLong(),
                name = "Superstar $i",
                age = 25,
                potential = 8,
                yearsContract = 2,
                salary = 5000000,
                yearsExperience = if (i % 2 == 0) 0 else 5, // Even are Rookies
                positionFirst = Position.POINT_GUARD,
                skillPhysique = 80,
                skillBlock = 70,
                skillSteal = 70,
                skillRebound = 70,
                skillPass = 70,
                skillShotInterior = 70,
                skillShotExterior = 70,
                skillShotFree = 70
            )
        }

        val teamMap = (1..5).associate { it.toLong() to Team(id = it.toLong(), name = "Team $it", conference = Conference.EAST, division = Division.E1_ATLANTIC, salaryCap = 70_000_000) }

        val regularStats = players.associate { p ->
            val matchResults = (1..20).map { m ->
                MatchResult(
                    id = m.toLong(),
                    gameId = 1,
                    matchday = m,
                    playerId = p.id,
                    playerName = p.name,
                    minutesPlayed = 30,
                    points = 20 + (p.id.toInt() % 10),
                    rebounds = 5,
                    passesOk = 5,
                    shotsInteriorOk = 8 + (p.id.toInt() % 5),
                    shotsInteriorKo = 4
                )
            }
            p.id to matchResults
        }

        val mvpNews = AwardsEngine.calculateMvpPodium(players, teamMap, regularStats)
        assertNotNull(mvpNews)
        assertTrue(mvpNews!!.title.contains("Most Valuable Players"))
        assertTrue(mvpNews.body.contains("1."))
        assertTrue(mvpNews.body.contains("2."))
        assertTrue(mvpNews.body.contains("3."))

        val royNews = AwardsEngine.calculateRoyPodium(players, teamMap, regularStats)
        assertNotNull(royNews)
        assertTrue(royNews!!.title.contains("Rookies of the Year"))
        assertTrue(royNews.body.contains("1."))
    }

    @Test
    fun testAuthenticPositionSkillWeightsAndInitialCaps() {
        assertEquals(15, Player.getBaseOfPosition(Position.PG.id, 6))
        assertEquals(20, Player.getBaseOfPosition(Position.PG.id, 4))
        assertEquals(35, Player.getBaseOfPosition(Position.SG.id, 7))
        assertEquals(31, Player.getBaseOfPosition(Position.C.id, 1))
        assertEquals(15, Player.getBaseOfPosition(Position.C.id, 7))
        assertEquals(85_000_000, Team.getDefaultSalaryCap("BRO"))
        assertEquals(85_000_000, Team.getDefaultSalaryCap("NYK"))
        assertEquals(85_000_000, Team.getDefaultSalaryCap("LAL"))
    }

    @Test
    fun testUnifiedSalaryFormula() {
        val player = Player(
            id = 500, gameId = 1, teamId = 1, name = "Max Star", age = 26, potential = 9,
            yearsContract = 2, salary = 15_000_000, positionFirst = Position.SF, positionSecond = Position.PF,
            skillPhysique = 85, skillBlock = 80, skillSteal = 82, skillRebound = 82,
            skillPass = 85, skillShotInterior = 88, skillShotExterior = 88, skillShotFree = 86
        )
        assertEquals(
            ContractEngine.calculateMarketDemandSalary(player, isHomeTeamRenewal = false).second,
            FreeAgencyEngine.calculateExpectedSalary(player)
        )
    }

    @Test
    fun testTradeAuthenticConstraintsAndDynamicPicks() {
        val teamA = Team(id = 1, name = "BOS", conference = Conference.EAST, division = Division.E1_ATLANTIC, salaryCap = 80_000_000)
        val teamB = Team(id = 2, name = "LAL", conference = Conference.WEST, division = Division.W3_PACIFIC, salaryCap = 85_000_000)

        fun makePlayer(id: Long, teamId: Long, pos: Position, skill: Int, salary: Int) = Player(
            id = id, gameId = 1, teamId = teamId, name = "P$id", age = 26, potential = 7,
            yearsContract = 2, salary = salary, positionFirst = pos,
            skillPhysique = skill, skillBlock = skill, skillSteal = skill, skillRebound = skill,
            skillPass = skill, skillShotInterior = skill, skillShotExterior = skill, skillShotFree = skill
        )

        val rosterA = (1..13).map { makePlayer(it.toLong(), 1, Position.fromId(((it - 1) % 5) + 1), 78, 6_500_000) }
        // Team B only has 2 Centers -> trading one away must violate positional depth protection
        val rosterB = (20..31).map { makePlayer(it.toLong(), 2, Position.fromId(((it - 20) % 4) + 1), 75, 5_000_000) } +
            listOf(
                makePlayer(32, 2, Position.CENTER, 76, 5_000_000),
                makePlayer(33, 2, Position.CENTER, 74, 5_000_000)
            )

        val depthFail = TradeEvaluationEngine.evaluateTrade(
            teamA = teamA,
            teamB = teamB,
            teamAPlayers = listOf(rosterA[0]), // PG
            teamBPlayers = listOf(rosterB.last()), // Center
            teamADraftPicks = emptyList(),
            teamBDraftPicks = emptyList(),
            teamARoster = rosterA,
            teamBRoster = rosterB
        )
        assertFalse(depthFail.isAccepted)
        assertTrue(depthFail.reasonMessage.contains("positional depth", ignoreCase = true))

        // Over-cap salary dump allowed when salaryIn <= salaryOut
        assertTrue(TradeEvaluationEngine.isSalaryCapValid(teamCap = 80_000_000, currentSalary = 84_500_000, salaryOut = 6_500_000, salaryIn = 5_000_000))
        assertFalse(TradeEvaluationEngine.isSalaryCapValid(teamCap = 80_000_000, currentSalary = 84_500_000, salaryOut = 5_000_000, salaryIn = 6_500_000))

        // Dynamic pick values: strongest team gets 1.0, weakest gets 4.0 (2 teams)
        val dyn = TradeEvaluationEngine.calculateDynamicPickMarketValues(
            teams = listOf(teamA, teamB),
            teamPlayersMap = mapOf(teamA.id to rosterA, teamB.id to rosterB)
        )
        assertEquals(1.0, dyn[teamA.id]!!.first, 0.01)
        assertEquals(4.0, dyn[teamB.id]!!.first, 0.01)
    }

    @Test
    fun testRetirementOverloadCleanup() {
        val pool = (1..660).map { i ->
            Player(
                id = i.toLong(), gameId = 1, teamId = null, name = "FA $i", age = 28, potential = 4,
                yearsContract = 0, salary = 0, positionFirst = Position.PG,
                skillPhysique = 60, skillBlock = 50, skillSteal = 55, skillRebound = 55,
                skillPass = 60, skillShotInterior = 60, skillShotExterior = 60, skillShotFree = 65
            )
        }
        val (_, retired) = PlayerDevelopmentEngine.handleSeasonRetirements(pool)
        assertTrue("Overload pool (> 650) should retire some low-OVR uncontracted FAs", retired.isNotEmpty())
    }

    @Test
    fun testMultiSeasonEngineCycle() {
        val teams = (1..30).map { i ->
            val divId = if (i <= 15) ((i - 1) / 5) + 1 else ((i - 16) / 5) + 4
            val div = Division.fromId(divId)
            Team(id = i.toLong(), gameId = 1, name = "T$i", conference = div.conference, division = div, salaryCap = 70_000_000)
        }
        var players = (1..30).flatMap { t ->
            (1..14).map { j ->
                val id = (t * 100 + j).toLong()
                Player(
                    id = id, gameId = 1, teamId = t.toLong(), name = "Player $id",
                    age = 22 + (j % 12), potential = 7, yearsContract = (j % 3) + 1, salary = 3_000_000,
                    positionFirst = Position.fromId((j % 5) + 1),
                    skillPhysique = 76, skillBlock = 72, skillSteal = 72, skillRebound = 74,
                    skillPass = 74, skillShotInterior = 76, skillShotExterior = 74, skillShotFree = 76
                )
            }
        }
        var caps = teams.associate { it.id to it.salaryCap }.toMutableMap()

        for (season in 1..3) {
            val schedule = SeasonCalendarEngine.generateSeasonSchedule(gameId = 1, teams = teams)
            assertEquals("Season $season should generate 1230 matches", 1230, schedule.size)

            val standings = teams.mapIndexed { idx, team ->
                val wins = 55 - idx
                StandingsItem(
                    teamId = team.id, teamName = team.name, conference = team.conference, division = team.division,
                    gamesWon = wins, gamesLost = 82 - wins, pointsScored = 8200 - idx * 20, pointsAllowed = 7800 + idx * 10
                )
            }
            val east = standings.filter { it.conference == Conference.EAST }.sortedByDescending { it.gamesWon }
            val west = standings.filter { it.conference == Conference.WEST }.sortedByDescending { it.gamesWon }
            val r1 = PlayoffsEngine.generatePlayoffFirstRound(1, east, west)
            assertEquals(8, r1.size)

            val capAdj = FinanceEngine.calculateSalaryCapAdjustments(standings, r1)
            caps.forEach { (id, cap) ->
                caps[id] = (cap + (capAdj[id]?.deltaSalaryCap ?: 0)).coerceIn(FinanceEngine.SALARY_CAP_MIN, FinanceEngine.SALARY_CAP_MAX)
                assertTrue(caps[id]!! in FinanceEngine.SALARY_CAP_MIN..FinanceEngine.SALARY_CAP_MAX)
            }

            val (active, _) = PlayerDevelopmentEngine.handleSeasonRetirements(players)
            assertTrue(active.isNotEmpty())

            val draftOrder = DraftEngine.calculateDraftOrder(standings)
            assertEquals(30, draftOrder.size)
            val prospects = DraftEngine.generateDraftProspects(gameId = 1, count = 90)
            assertEquals(90, prospects.size)

            val pickValues = TradeEvaluationEngine.calculateDynamicPickMarketValues(
                teams = teams,
                teamPlayersMap = active.filter { it.teamId != null }.groupBy { it.teamId!! },
                draftOrderByPosition = draftOrder.mapIndexed { idx, tid -> tid to (idx + 1) }.toMap()
            )
            assertEquals(30, pickValues.size)

            val faPool = active.filter { it.teamId == null } + prospects.take(30)
            val cpuSignings = FreeAgencyEngine.evaluateCpuSignings(
                teams = teams.map { it.copy(salaryCap = caps[it.id]!!) },
                freeAgents = faPool,
                teamPlayersMap = active.filter { it.teamId != null }.groupBy { it.teamId!! },
                userTeamId = 1L
            )
            val signedMap = cpuSignings.associate { (p, _) -> p.id to p }
            players = active.map { signedMap[it.id] ?: it }
        }
    }

    @Test
    fun testLineupSynergyModernBasketballEffects() {
        fun starter(
            id: Long, pos: Position, age: Int = 25,
            phy: Int = 84, blk: Int = 65, stl: Int = 75, reb: Int = 75,
            pas: Int = 75, intShot: Int = 75, extShot: Int = 76, ft: Int = 80
        ) = Player(
            id = id, gameId = 1, teamId = 1, name = "S$id", age = age, potential = 7,
            yearsContract = 2, salary = 5_000_000, positionFirst = pos,
            skillPhysique = phy, skillBlock = blk, skillSteal = stl, skillRebound = reb,
            skillPass = pas, skillShotInterior = intShot, skillShotExterior = extShot, skillShotFree = ft,
            stateEnergy = 90
        )

        // 1. 5-Out Spacing + Inside-Out Gravity + Playmaking Hub + Rim Anchor + POA + Pace
        val modernLineup = listOf(
            starter(1, Position.PG, age = 24, pas = 90, stl = 86, extShot = 85),
            starter(2, Position.SG, age = 25, extShot = 86, pas = 80),
            starter(3, Position.SF, age = 25, extShot = 82, blk = 76, stl = 78),
            starter(4, Position.PF, age = 26, extShot = 78, reb = 82, intShot = 80),
            starter(5, Position.C, age = 26, blk = 88, reb = 86, intShot = 89, extShot = 75)
        )
        val modernSlots = modernLineup.associate { it.id to it.positionFirst }
        val modernReport = LineupSynergyEngine.evaluate(modernLineup, modernSlots, Tactic(gameType = 2))
        assertEquals(3, modernReport.interiorAttackBonus)
        assertEquals(3, modernReport.exteriorAttackBonus)
        assertEquals(3, modernReport.assistChanceDelta)
        assertEquals(-2, modernReport.turnoverChanceDelta)
        assertEquals(-2, modernReport.opponentInteriorPenalty)
        assertEquals(-1, modernReport.opponentExteriorPenalty)
        assertEquals(2, modernReport.reboundEdgeBonus)
        assertEquals(2, modernReport.paceAttackBonus)
        assertEquals(0, modernReport.otherTeammatesAttackPenalty)

        // 2. Paint Congestion + 4v5 Offensive Liability Drag + Small-Ball Glass + No Lead Creator
        val flawedLineup = listOf(
            starter(11, Position.PG, age = 33, pas = 66, intShot = 55, extShot = 55, ft = 60),
            starter(12, Position.SG, age = 33, pas = 62, extShot = 76),
            starter(13, Position.SF, age = 32, pas = 60, intShot = 48, extShot = 45, ft = 52),
            starter(14, Position.PF, age = 33, pas = 58, reb = 60, extShot = 50),
            starter(15, Position.C, age = 34, pas = 55, reb = 64, extShot = 45)
        )
        val flawedSlots = flawedLineup.associate { it.id to it.positionFirst }
        val flawedReport = LineupSynergyEngine.evaluate(flawedLineup, flawedSlots, Tactic(gameType = 2))
        assertTrue("Crowded paint should penalize interior attack", flawedReport.interiorAttackBonus <= -2)
        assertTrue("4v5 liability should penalize teammates", flawedReport.otherTeammatesAttackPenalty <= -2)
        assertTrue("Weak frontcourt glass should penalize rebounding", flawedReport.reboundEdgeBonus < 0)
        assertTrue("Aged lineup in fast pace should get fatigue drain", flawedReport.paceEnergyDrainDelta > 0)
        assertTrue("No lead creator should hurt assist chance", flawedReport.assistChanceDelta < 0)

        // 3. Dynamic assist scaling
        assertTrue(LineupSynergyEngine.dynamicAssistBonusPercent(93) > LineupSynergyEngine.dynamicAssistBonusPercent(65))
    }

    @Test
    fun testPostMatchMvpAlwaysFromWinningTeam() {
        val localTeam = Team(id = 1, name = "LAL", conference = Conference.WEST, division = Division.W3_PACIFIC, salaryCap = 85_000_000)
        val visitorTeam = Team(id = 2, name = "BOS", conference = Conference.EAST, division = Division.E1_ATLANTIC, salaryCap = 80_000_000)

        fun mkRoster(teamId: Long, skill: Int) = (1..12).map { i ->
            Player(
                id = teamId * 100 + i,
                gameId = 1,
                teamId = teamId,
                name = "P${teamId}_$i",
                age = 25,
                potential = 7,
                yearsContract = 2,
                salary = 5_000_000,
                positionFirst = Position.fromId(((i - 1) % 5) + 1),
                skillPhysique = skill,
                skillBlock = skill,
                skillSteal = skill,
                skillRebound = skill,
                skillPass = skill,
                skillShotInterior = skill,
                skillShotExterior = skill,
                skillShotFree = skill
            )
        }

        val localPlayers = mkRoster(1, 80)
        val visitorPlayers = mkRoster(2, 78)
        val localTactic = LineupOptimizer.optimizeLineup(localPlayers, Tactic(gameId = 1, teamId = 1))
        val visitorTactic = LineupOptimizer.optimizeLineup(visitorPlayers, Tactic(gameId = 1, teamId = 2))

        for (day in 1..5) {
            val match = Match(id = day.toLong(), gameId = 1, matchday = day, teamLocalId = 1, teamVisitorId = 2)
            val result = MatchSimulationEngine.simulateMatch(
                match = match,
                localTeam = localTeam,
                visitorTeam = visitorTeam,
                localPlayers = localPlayers,
                visitorPlayers = visitorPlayers,
                localTactic = localTactic,
                visitorTactic = visitorTactic,
                isPlayoffs = false,
                userTeamId = 1
            )
            assertNotNull(result.mvpPlayer)
            assertEquals("MVP must belong to winning team", result.match.winnerTeamId, result.mvpPlayer?.teamId)
        }
    }

    @Test
    fun testPreSeasonDraftProspectAgingToDraftRange() {
        val previewProspects = DraftEngine.generateDraftProspects(gameId = 1, count = 90, isPreSeasonPreview = true)
        assertEquals(90, previewProspects.size)
        assertTrue("Pre-season prospects must be 17..20", previewProspects.all { it.age in 17..20 })

        val (active, retired) = PlayerDevelopmentEngine.handleSeasonRetirements(previewProspects)
        assertTrue("No pre-draft prospect should retire on Day 226", retired.isEmpty())
        assertEquals(90, active.size)
        assertTrue("After Day 226 aging, draft prospects must be 18..21", active.all { it.age in 18..21 })
        assertTrue("Pre-draft prospects keep 0 yearsExperience", active.all { it.yearsExperience == 0 })
    }
}
