package top.maary.basketmanager.re.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import top.maary.basketmanager.re.domain.engine.TradeEvaluationEngine
import top.maary.basketmanager.re.domain.model.Conference
import top.maary.basketmanager.re.domain.model.Division
import top.maary.basketmanager.re.domain.model.DraftPick
import top.maary.basketmanager.re.domain.model.Player
import top.maary.basketmanager.re.domain.model.Position
import top.maary.basketmanager.re.domain.model.Team
import top.maary.basketmanager.re.domain.model.TradeOrigin
import kotlin.random.Random

class TradeEvaluationEngineTest {

    private fun makeTeam(id: Long, name: String, cap: Int = 90_000_000) = Team(
        id = id,
        gameId = 1,
        name = name,
        conference = Conference.EAST,
        division = Division.E1_ATLANTIC,
        salaryCap = cap
    )

    private fun makePlayer(
        id: Long,
        teamId: Long,
        pos: Position,
        skill: Int,
        salary: Int = 2_000_000,
        age: Int = 25,
        potential: Int = 5
    ) = Player(
        id = id,
        gameId = 1,
        teamId = teamId,
        name = "Player $id",
        age = age,
        potential = potential,
        yearsContract = 2,
        salary = salary,
        positionFirst = pos,
        skillPhysique = skill,
        skillBlock = skill,
        skillSteal = skill,
        skillRebound = skill,
        skillPass = skill,
        skillShotInterior = skill,
        skillShotExterior = skill,
        skillShotFree = skill
    )

    private fun makeBalancedRoster(startId: Long, teamId: Long, count: Int, skill: Int = 72, salary: Int = 2_000_000): List<Player> {
        return (0 until count).map { idx ->
            val pos = Position.fromId((idx % 5) + 1)
            makePlayer(startId + idx, teamId, pos, skill, salary)
        }
    }

    @Test
    fun testPlayerValueAndMarketValueMatchesBm15Precision() {
        // Player with exact overallRatingExact = 79.2 -> overallRating == 79, but > 79.0 triggers +(potential + 10)
        // For PG (pos=1): attack weights sum = 125, defense weights sum = 85.
        // Using uniform skill 74 -> overallRatingExact = (74*2)/1.5 - 19 = 79.666...
        // Let's craft exact 79.2: (attackAvg + defenseAvg) / 1.5 - 19 = 79.2 -> sum = 98.2 * 1.5 = 147.3
        // If all defense skills = 73 (defenseAvg = 73.0), attack skills = 74, except pass/shotExterior adjusted:
        // Or simpler: all skills = 73 gives (73+73)/1.5 - 19 = 78.333;
        // Let's use skillPass=75, skillShotInterior=75, skillShotExterior=75, skillShotFree=75 (attackAvg=75.0)
        // and defense skills all 72 (defenseAvg=72.0): sum = 147.0 -> 147/1.5 - 19 = 79.0
        // Bump skillBlock (weight 10/85 at PG) by +2 -> defenseAvg = 72 + 20/85 = 72.23529 -> overallExact = 79.15686 (< 79.5, rounds to 79!)
        val edgePlayer = Player(
            id = 1,
            gameId = 1,
            teamId = 1,
            name = "Edge Star",
            age = 25,
            potential = 6,
            yearsContract = 2,
            salary = 3_900_000, // integer div 2_500_000 == 1
            positionFirst = Position.POINT_GUARD,
            skillPhysique = 72,
            skillBlock = 74,
            skillSteal = 72,
            skillRebound = 72,
            skillPass = 75,
            skillShotInterior = 75,
            skillShotExterior = 75,
            skillShotFree = 75
        )
        assertEquals(79, edgePlayer.overallRating)
        assertTrue(edgePlayer.overallRatingExact > 79.0 && edgePlayer.overallRatingExact < 79.5)

        // value = overallRatingExact + 12.0 - (25 / 2) = overallRatingExact + 12.0 - 12.0 = overallRatingExact
        assertEquals(edgePlayer.overallRatingExact, edgePlayer.value, 1e-6)

        val valDiff = edgePlayer.value - 70.0
        val expectedMv = ((valDiff * valDiff) / 4.0) - (1 + ((7 * 7) / 15)).toDouble() + 10.0 + (6 + 10).toDouble()
        assertEquals(expectedMv, edgePlayer.marketValue, 1e-6)
    }

    @Test
    fun testMinRosterSizeOnlyDay230AllowsSeven() {
        val teamA = makeTeam(1, "BOS")
        val teamB = makeTeam(2, "LAL")
        val rosterA = makeBalancedRoster(1, 1, 7, skill = 76)
        val rosterB = makeBalancedRoster(20, 2, 7, skill = 74)

        val day230Ok = TradeEvaluationEngine.evaluateTrade(
            teamA = teamA,
            teamB = teamB,
            teamAPlayers = listOf(rosterA[0]),
            teamBPlayers = listOf(rosterB[0]),
            teamADraftPicks = emptyList(),
            teamBDraftPicks = emptyList(),
            teamARoster = rosterA,
            teamBRoster = rosterB,
            currentMatchday = 230,
            origin = TradeOrigin.TARGET_INQUIRY
        )
        assertTrue(day230Ok.isAccepted)

        // Day 231 must require 13 players, so 7-player rosters are rejected
        val day231Fail = TradeEvaluationEngine.evaluateTrade(
            teamA = teamA,
            teamB = teamB,
            teamAPlayers = listOf(rosterA[0]),
            teamBPlayers = listOf(rosterB[0]),
            teamADraftPicks = emptyList(),
            teamBDraftPicks = emptyList(),
            teamARoster = rosterA,
            teamBRoster = rosterB,
            currentMatchday = 231,
            origin = TradeOrigin.TARGET_INQUIRY
        )
        assertFalse(day231Fail.isAccepted)
        assertTrue(day231Fail.reasonMessage.contains("between 13 and 20"))

        // Day 230 rejects if post-trade size drops to 6
        val day230Below7 = TradeEvaluationEngine.evaluateTrade(
            teamA = teamA,
            teamB = teamB,
            teamAPlayers = listOf(rosterA[0], rosterA[1]),
            teamBPlayers = listOf(rosterB[0]),
            teamADraftPicks = emptyList(),
            teamBDraftPicks = emptyList(),
            teamARoster = rosterA,
            teamBRoster = rosterB,
            currentMatchday = 230,
            origin = TradeOrigin.TARGET_INQUIRY
        )
        assertFalse(day230Below7.isAccepted)
        assertTrue(day230Below7.reasonMessage.contains("between 7 and 20"))
    }

    @Test
    fun testThreeAssetAndPurePickTradesInShopAndInquiry() {
        val teamA = makeTeam(1, "BOS")
        val teamB = makeTeam(2, "LAL")

        // User offers 1 valuable player (~45.4 mv) on a 13-man roster; CPU B (15-man) has ~13.25-mv role players -> needs 3 players (~39.75 mv)!
        val userStar = makePlayer(1, 1, Position.POINT_GUARD, skill = 74, salary = 3_000_000, age = 25, potential = 6)
        val rosterA = listOf(userStar) + makeBalancedRoster(2, 1, 12, skill = 70, salary = 2_000_000)

        // CPU B has 18 players (4 PG, 4 SG, 4 SF, 3 PF, 3 C) so 18 - 3 + 1 = 16 (<= 20) and trading PG+SG+SF leaves >2 at each position
        // skill = 72 -> overallExact = 77.0 (no >79 bonus), mv ~= 13.25 -> 3 of them ~= 39.75, inside [userStar.mv - 7.0, userStar.mv - 3%]
        val cpuPlayers = (0 until 18).map { idx ->
            val pos = Position.fromId((idx % 5) + 1)
            makePlayer(100L + idx, 2, pos, skill = 72, salary = 2_000_000, age = 25, potential = 5)
        }

        val shopBids = TradeEvaluationEngine.findTradeOffersForAssets(
            userTeam = teamA,
            offeredPlayers = listOf(userStar),
            offeredPicks = emptyList(),
            userRoster = rosterA,
            cpuTeams = listOf(teamB),
            cpuRosters = mapOf(teamB.id to cpuPlayers),
            cpuPicks = emptyMap(),
            currentMatchday = 1,
            random = Random(42)
        )
        assertTrue("Shop should find 3-player packages", shopBids.any { it.offeredPlayers.size == 3 })

        // Pure pick inquiry: User has 13 players and 2 valuable picks (65+65=130), asks for cpuTarget (mv ~ 120.7) using only picks (0 players)
        val pick1 = DraftPick(id = 1, gameId = 1, originalTeamId = 1, currentTeamId = 1, round = 1, marketValue = 65.0)
        val pick2 = DraftPick(id = 2, gameId = 1, originalTeamId = 2, currentTeamId = 1, round = 1, marketValue = 65.0)
        val cpuTarget = makePlayer(200, 2, Position.SF, skill = 80, salary = 4_000_000, age = 24, potential = 7)
        val rosterBWithTarget = makeBalancedRoster(100, 2, 13, skill = 72) + cpuTarget

        // Put high-salary/low-mv players in userRoster so only pure picks (or non-adjacent players > 6 apart) match cpuTarget.mv
        val lowMvRosterA = (1L..13L).map { id ->
            makePlayer(id, 1, Position.fromId(((id - 1).toInt() % 5) + 1), skill = 60, salary = 2_000_000, age = 34, potential = 1)
        }
        val inquiry = TradeEvaluationEngine.generateCpuDemandForTargetAssets(
            userTeam = teamA,
            userRoster = lowMvRosterA,
            userPicks = listOf(pick1, pick2),
            targetTeam = teamB,
            targetPlayers = listOf(cpuTarget),
            targetPicks = emptyList(),
            targetRoster = rosterBWithTarget,
            currentMatchday = 1,
            random = Random(7)
        )
        assertTrue("Inquiry should succeed with pure pick package", inquiry.isPossible)
        assertTrue(
            "Demand options should include pure draft-pick package (0 players)",
            inquiry.demandOptions.any { it.demandedPlayers.isEmpty() && it.demandedDraftPicks.size == 2 }
        )

        // Verify non-adjacent players (> 6 indices apart) on a 14-man roster are paired in Inquiry (14 - 2 + 1 = 13)
        val pFirst = makePlayer(301, 1, Position.PG, skill = 75, salary = 2_000_000, age = 25, potential = 6)
        val pLast = makePlayer(314, 1, Position.C, skill = 75, salary = 2_000_000, age = 25, potential = 6)
        val nonAdjRosterA = listOf(pFirst) + (302L..313L).map { id ->
            makePlayer(id, 1, Position.SF, skill = 60, salary = 1_500_000, age = 33, potential = 1)
        } + listOf(pLast)
        val targetMid = makePlayer(400, 2, Position.SG, skill = 78, salary = 2_000_000, age = 24, potential = 7)
        val inquiryNonAdj = TradeEvaluationEngine.generateCpuDemandForTargetAssets(
            userTeam = teamA,
            userRoster = nonAdjRosterA,
            userPicks = emptyList(),
            targetTeam = teamB,
            targetPlayers = listOf(targetMid),
            targetPicks = emptyList(),
            targetRoster = makeBalancedRoster(401, 2, 13, skill = 72) + targetMid,
            currentMatchday = 1,
            random = Random(9)
        )
        assertTrue("Non-adjacent 2-player combo on 14-man roster should be found", inquiryNonAdj.isPossible)
        assertTrue(
            inquiryNonAdj.demandOptions.any { d ->
                d.demandedPlayers.map { it.id }.toSet() == setOf(301L, 314L)
            }
        )
    }

    @Test
    fun testNegativeMarketValueTradesWorkAndExecute() {
        val teamA = makeTeam(1, "BOS")
        val teamB = makeTeam(2, "LAL")

        val badContractA = makePlayer(1, 1, Position.PG, skill = 55, salary = 15_000_000, age = 34, potential = 1)
        val badContractB = makePlayer(20, 2, Position.PG, skill = 54, salary = 12_500_000, age = 34, potential = 1)
        assertTrue(badContractA.marketValue < 0.0)
        assertTrue(badContractB.marketValue < 0.0)

        val rosterA = listOf(badContractA) + makeBalancedRoster(2, 1, 13, skill = 72)
        val rosterB = listOf(badContractB) + makeBalancedRoster(21, 2, 15, skill = 72)

        val shopBids = TradeEvaluationEngine.findTradeOffersForAssets(
            userTeam = teamA,
            offeredPlayers = listOf(badContractA),
            offeredPicks = emptyList(),
            userRoster = rosterA,
            cpuTeams = listOf(teamB),
            cpuRosters = mapOf(teamB.id to rosterB),
            cpuPicks = emptyMap(),
            currentMatchday = 1,
            random = Random(1)
        )
        assertTrue("Negative marketValue asset should still receive shop bids", shopBids.isNotEmpty())

        val firstBid = shopBids.first()
        val shopExec = TradeEvaluationEngine.evaluateTrade(
            teamA = teamA,
            teamB = teamB,
            teamAPlayers = listOf(badContractA),
            teamBPlayers = firstBid.offeredPlayers,
            teamADraftPicks = emptyList(),
            teamBDraftPicks = firstBid.offeredDraftPicks,
            teamARoster = rosterA,
            teamBRoster = rosterB,
            currentMatchday = 1,
            origin = TradeOrigin.SHOP_OFFER
        )
        assertTrue("Shop bid with negative marketValue should pass evaluateTrade", shopExec.isAccepted)

        val inquiry = TradeEvaluationEngine.generateCpuDemandForTargetAssets(
            userTeam = teamA,
            userRoster = rosterA,
            userPicks = emptyList(),
            targetTeam = teamB,
            targetPlayers = listOf(badContractB),
            targetPicks = emptyList(),
            targetRoster = rosterB,
            currentMatchday = 1,
            random = Random(1)
        )
        assertTrue("Negative marketValue target should receive inquiry options", inquiry.isPossible)
        val demand = inquiry.demandOptions.first()
        val inquiryExec = TradeEvaluationEngine.evaluateTrade(
            teamA = teamA,
            teamB = teamB,
            teamAPlayers = demand.demandedPlayers,
            teamBPlayers = listOf(badContractB),
            teamADraftPicks = demand.demandedDraftPicks,
            teamBDraftPicks = emptyList(),
            teamARoster = rosterA,
            teamBRoster = rosterB,
            currentMatchday = 1,
            origin = TradeOrigin.TARGET_INQUIRY
        )
        assertTrue("Target inquiry with negative marketValue should pass evaluateTrade", inquiryExec.isAccepted)
    }

    @Test
    fun testPositionalDepthEnforcedInShopNotInTargetInquiry() {
        val teamA = makeTeam(1, "BOS")
        val teamB = makeTeam(2, "LAL")

        val userPG = makePlayer(1, 1, Position.PG, skill = 76, salary = 4_000_000)
        // Give user roster skill=75 players (mv ~ 50) so they exceed thinCenter's mv (~45) by 3%..7
        val rosterA = listOf(userPG) + makeBalancedRoster(2, 1, 13, skill = 75, salary = 2_500_000)

        // Team B has exactly 2 Centers (trading 1 leaves 1 <= 2)
        val thinCenter = makePlayer(50, 2, Position.CENTER, skill = 74, salary = 4_000_000)
        val otherCenter = makePlayer(51, 2, Position.CENTER, skill = 72, salary = 3_000_000)
        val rosterB = (20L..31L).map { id ->
            makePlayer(id, 2, Position.fromId(((id - 20).toInt() % 4) + 1), skill = 74, salary = 3_000_000)
        } + listOf(thinCenter, otherCenter)

        // Shop mode: Team B must NOT offer thinCenter or otherCenter
        val shopBids = TradeEvaluationEngine.findTradeOffersForAssets(
            userTeam = teamA,
            offeredPlayers = listOf(userPG),
            offeredPicks = emptyList(),
            userRoster = rosterA,
            cpuTeams = listOf(teamB),
            cpuRosters = mapOf(teamB.id to rosterB),
            cpuPicks = emptyMap(),
            currentMatchday = 1,
            random = Random(3)
        )
        assertTrue(shopBids.none { bid -> bid.offeredPlayers.any { it.positionFirst == Position.CENTER } })

        // Target Inquiry mode: User can inquire thinCenter even though Team B only has 2 Centers
        val inquiry = TradeEvaluationEngine.generateCpuDemandForTargetAssets(
            userTeam = teamA,
            userRoster = rosterA,
            userPicks = emptyList(),
            targetTeam = teamB,
            targetPlayers = listOf(thinCenter),
            targetPicks = emptyList(),
            targetRoster = rosterB,
            currentMatchday = 1,
            random = Random(3)
        )
        assertTrue("Target Inquiry should allow acquiring thinCenter per BM15", inquiry.isPossible)

        val demand = inquiry.demandOptions.first()
        val evalInquiry = TradeEvaluationEngine.evaluateTrade(
            teamA = teamA,
            teamB = teamB,
            teamAPlayers = demand.demandedPlayers,
            teamBPlayers = listOf(thinCenter),
            teamADraftPicks = demand.demandedDraftPicks,
            teamBDraftPicks = emptyList(),
            teamARoster = rosterA,
            teamBRoster = rosterB,
            currentMatchday = 1,
            origin = TradeOrigin.TARGET_INQUIRY
        )
        assertTrue(evalInquiry.isAccepted)

        // Manual evaluation of the exact same trade still enforces positional depth protection
        val evalManual = TradeEvaluationEngine.evaluateTrade(
            teamA = teamA,
            teamB = teamB,
            teamAPlayers = demand.demandedPlayers,
            teamBPlayers = listOf(thinCenter),
            teamADraftPicks = demand.demandedDraftPicks,
            teamBDraftPicks = emptyList(),
            teamARoster = rosterA,
            teamBRoster = rosterB,
            currentMatchday = 1,
            origin = TradeOrigin.MANUAL
        )
        assertFalse(evalManual.isAccepted)
    }

    @Test
    fun testShopPoolCoversAllInterestedTeamsAndMultipleCombosPerTeam() {
        val userTeam = makeTeam(1, "BOS")
        val cpu1 = makeTeam(2, "LAL")
        val cpu2 = makeTeam(3, "MIA")

        val offered = makePlayer(1, 1, Position.SF, skill = 77, salary = 3_000_000)
        val userRoster = listOf(offered) + makeBalancedRoster(2, 1, 13, skill = 72)

        val roster1 = makeBalancedRoster(100, 2, 15, skill = 76, salary = 3_500_000)
        val roster2 = makeBalancedRoster(200, 3, 15, skill = 76, salary = 3_500_000)

        val bidsSeed1 = TradeEvaluationEngine.findTradeOffersForAssets(
            userTeam = userTeam,
            offeredPlayers = listOf(offered),
            offeredPicks = emptyList(),
            userRoster = userRoster,
            cpuTeams = listOf(cpu1, cpu2),
            cpuRosters = mapOf(cpu1.id to roster1, cpu2.id to roster2),
            cpuPicks = emptyMap(),
            currentMatchday = 1,
            random = Random(11)
        )
        val bidsSeed2 = TradeEvaluationEngine.findTradeOffersForAssets(
            userTeam = userTeam,
            offeredPlayers = listOf(offered),
            offeredPicks = emptyList(),
            userRoster = userRoster,
            cpuTeams = listOf(cpu1, cpu2),
            cpuRosters = mapOf(cpu1.id to roster1, cpu2.id to roster2),
            cpuPicks = emptyMap(),
            currentMatchday = 1,
            random = Random(99)
        )

        // First round (first 2 items) must include both interested teams
        assertEquals(setOf(cpu1.id, cpu2.id), bidsSeed1.take(2).map { it.partnerTeam.id }.toSet())
        // Each team has multiple distinct offers in the pool
        assertTrue(bidsSeed1.count { it.partnerTeam.id == cpu1.id } > 1)
        assertTrue(bidsSeed1.count { it.partnerTeam.id == cpu2.id } > 1)
        // Different random seeds yield different ordering
        assertNotEquals(
            bidsSeed1.map { it.partnerTeam.id to it.offeredPlayers.map { p -> p.id } },
            bidsSeed2.map { it.partnerTeam.id to it.offeredPlayers.map { p -> p.id } }
        )
    }

    @Test
    fun testTargetInquiryReturnsMultipleDemandOptions() {
        val userTeam = makeTeam(1, "BOS")
        val targetTeam = makeTeam(2, "LAL")

        val userRoster = makeBalancedRoster(1, 1, 15, skill = 76, salary = 2_500_000)
        val targetPlayer = makePlayer(100, 2, Position.PF, skill = 75, salary = 3_000_000)
        val targetRoster = makeBalancedRoster(101, 2, 14, skill = 72) + targetPlayer

        val res = TradeEvaluationEngine.generateCpuDemandForTargetAssets(
            userTeam = userTeam,
            userRoster = userRoster,
            userPicks = emptyList(),
            targetTeam = targetTeam,
            targetPlayers = listOf(targetPlayer),
            targetPicks = emptyList(),
            targetRoster = targetRoster,
            currentMatchday = 1,
            random = Random(5)
        )
        assertTrue(res.isPossible)
        assertTrue("Target Inquiry should return multiple demand packages", res.demandOptions.size > 1)
    }
}
