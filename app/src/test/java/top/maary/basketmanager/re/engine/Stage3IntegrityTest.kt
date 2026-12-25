package top.maary.basketmanager.re.engine

import org.junit.Assert.*
import org.junit.Test
import top.maary.basketmanager.re.domain.engine.FreeAgencyEngine
import top.maary.basketmanager.re.domain.engine.LineupOptimizer
import top.maary.basketmanager.re.domain.model.*

class Stage3IntegrityTest {

    private fun testPlayer(
        id: Long,
        teamId: Long?,
        name: String,
        pos: Position,
        salary: Int = 5_000_000,
        yearsContract: Int = if (teamId == null) 0 else 2,
        skill: Int = 78
    ) = Player(
        id = id,
        gameId = 1L,
        teamId = teamId,
        name = name,
        age = 26,
        potential = 7,
        yearsContract = yearsContract,
        salary = salary,
        loyalty = 3,
        yearsExperience = 3,
        positionFirst = pos,
        skillPhysique = skill,
        skillBlock = skill - 8,
        skillSteal = skill - 8,
        skillRebound = skill - 5,
        skillPass = skill - 5,
        skillShotInterior = skill,
        skillShotExterior = skill - 2,
        skillShotFree = skill,
        playerStatus = if (teamId != null) PlayerStatus.ACTIVE else PlayerStatus.FREE_AGENT
    )

    @Test
    fun testCompetitiveBiddingWarCapWeightedScore85MBeats70M() {
        val score85 = FreeAgencyEngine.calculateCompetitiveOfferScore(
            salary = 9_000_000,
            teamSalaryCap = 85_000_000
        )
        val score70 = FreeAgencyEngine.calculateCompetitiveOfferScore(
            salary = 10_000_000,
            teamSalaryCap = 70_000_000
        )
        assertEquals(10_350_000.0, score85, 0.01)
        assertEquals(10_000_000.0, score70, 0.01)
        assertTrue(score85 > score70)

        val team85 = Team(id = 1L, gameId = 1L, name = "NYK", conference = Conference.EAST, division = Division.E1_ATLANTIC, salaryCap = 85_000_000)
        val team70 = Team(id = 2L, gameId = 1L, name = "BOS", conference = Conference.EAST, division = Division.E1_ATLANTIC, salaryCap = 70_000_000)
        val fa = testPlayer(id = 100L, teamId = null, name = "Prime Free Agent", pos = Position.SMALL_FORWARD, salary = 0, yearsContract = 0, skill = 82)

        val offer85 = PendingOffer(id = 1L, gameId = 1L, playerId = fa.id, teamId = team85.id, salary = 9_000_000, years = 3, isRenewal = false, createdMatchday = 233, resolveMatchday = 234)
        val offer70 = PendingOffer(id = 2L, gameId = 1L, playerId = fa.id, teamId = team70.id, salary = 10_000_000, years = 3, isRenewal = false, createdMatchday = 233, resolveMatchday = 234)

        val outcome = FreeAgencyEngine.resolveDueOffers(
            gameId = 1L,
            currentMatchday = 234,
            dueOffers = listOf(offer70, offer85),
            playersById = mapOf(fa.id to fa),
            teamsById = mapOf(team85.id to team85, team70.id to team70),
            rostersByTeamId = mapOf(team85.id to emptyList(), team70.id to emptyList()),
            userTeamId = team70.id,
            evaluateAcceptance = { _, _ -> true }
        )

        assertEquals(1, outcome.acceptedOffers.size)
        assertEquals(team85.id, outcome.acceptedOffers.first().teamId)
        assertEquals(1, outcome.rejectedOffers.size)
        assertEquals(team70.id, outcome.rejectedOffers.first().teamId)
        assertTrue(outcome.generatedNews.any { it.title.startsWith("Outbid:") && it.team1Id == team70.id })
    }

    @Test
    fun testOfferDelayAndRejectionCooldownEnforcement() {
        val resolveDay = FreeAgencyEngine.calculateResolveMatchday(currentMatchday = 10, isRenewal = false)
        assertTrue("Non-offseason FA offer must be delayed 1..3 days", resolveDay in 11..13)

        val team = Team(id = 1L, gameId = 1L, name = "BOS", conference = Conference.EAST, division = Division.E1_ATLANTIC, salaryCap = 70_000_000)
        val fa = testPlayer(id = 50L, teamId = null, name = "Delayed Target", pos = Position.POINT_GUARD, salary = 0, yearsContract = 0)
        val offer = PendingOffer(id = 10L, gameId = 1L, playerId = fa.id, teamId = team.id, salary = 6_000_000, years = 2, isRenewal = false, createdMatchday = 10, resolveMatchday = 12)

        // Day 10: must NOT resolve yet
        val earlyOutcome = FreeAgencyEngine.resolveDueOffers(
            gameId = 1L,
            currentMatchday = 10,
            dueOffers = listOf(offer),
            playersById = mapOf(fa.id to fa),
            teamsById = mapOf(team.id to team),
            rostersByTeamId = mapOf(team.id to emptyList()),
            userTeamId = team.id,
            evaluateAcceptance = { _, _ -> false }
        )
        assertEquals(0, earlyOutcome.acceptedOffers.size)
        assertEquals(0, earlyOutcome.rejectedOffers.size)

        // Day 12: resolves and gets rejected
        val dueOutcome = FreeAgencyEngine.resolveDueOffers(
            gameId = 1L,
            currentMatchday = 12,
            dueOffers = listOf(offer),
            playersById = mapOf(fa.id to fa),
            teamsById = mapOf(team.id to team),
            rostersByTeamId = mapOf(team.id to emptyList()),
            userTeamId = team.id,
            evaluateAcceptance = { _, _ -> false }
        )
        assertEquals(0, dueOutcome.acceptedOffers.size)
        assertEquals(1, dueOutcome.rejectedOffers.size)

        val history = dueOutcome.rejectedOffers
        for (d in 12..16) {
            assertTrue("Expected cooldown active on day $d", FreeAgencyEngine.isOnRejectionCooldown(history, team.id, fa.id, d))
        }
        assertFalse("Cooldown must expire on day 17", FreeAgencyEngine.isOnRejectionCooldown(history, team.id, fa.id, 17))
    }

    @Test
    fun testCpuEmergencyRosterFloorOnEmptyFreeAgentPool() {
        val teams = (1L..5L).map { tid ->
            Team(id = tid, gameId = 1L, name = "CPU$tid", conference = Conference.EAST, division = Division.E1_ATLANTIC, salaryCap = 70_000_000)
        }
        val rosterMap = teams.associate { team ->
            val players = (1..10).map { idx ->
                val pos = if (team.id == 1L) {
                    // Team 1 intentionally has ZERO Centers!
                    Position.fromId(((idx - 1) % 4) + 1)
                } else {
                    Position.fromId(((idx - 1) % 5) + 1)
                }
                testPlayer(id = team.id * 100L + idx, teamId = team.id, name = "${team.name}_P$idx", pos = pos)
            }
            team.id to players
        }

        val signings = FreeAgencyEngine.evaluateCpuSignings(
            teams = teams,
            freeAgents = emptyList(),
            teamPlayersMap = rosterMap,
            userTeamId = 999L
        )
        assertTrue("Emergency signings must be generated when FA pool is empty", signings.isNotEmpty())
        assertTrue(signings.all { (p, _) -> p.id == 0L && p.salary == FreeAgencyEngine.EMERGENCY_PLAYER_SALARY && p.yearsContract == 1 && p.playerStatus == PlayerStatus.ACTIVE })
        assertTrue(signings.all { (p, _) -> p.overallRating in 55..68 })

        val finalRosters = rosterMap.mapValues { it.value.toMutableList() }
        signings.forEach { (p, t) -> finalRosters[t.id]!!.add(p.copy(id = 10_000L + finalRosters[t.id]!!.size)) }

        finalRosters.forEach { (tid, roster) ->
            assertTrue("CPU team $tid must have >= 13 players, got ${roster.size}", roster.size >= 13)
            Position.entries.filter { it != Position.NONE }.forEach { pos ->
                val count = roster.count { it.positionFirst == pos || it.positionSecond == pos }
                assertTrue("CPU team $tid must have >= 2 players for $pos, got $count", count >= 2)
            }
            val opt = LineupOptimizer.optimizeLineup(roster, Tactic(gameId = 1L, teamId = tid))
            assertEquals("CPU team $tid must field 10 unique rotation players", 10, opt.rotationIds.distinct().size)
        }
    }

    @Test
    fun testSameDayMultipleOffersRespectTeamCapAndRosterLimit() {
        val team = Team(id = 1L, gameId = 1L, name = "BOS", conference = Conference.EAST, division = Division.E1_ATLANTIC, salaryCap = 70_000_000)
        val existingRoster = listOf(
            testPlayer(id = 1L, teamId = team.id, name = "Core", pos = Position.SMALL_FORWARD, salary = 60_000_000, yearsContract = 2)
        )
        val fa1 = testPlayer(id = 101L, teamId = null, name = "FA 1", pos = Position.POINT_GUARD, salary = 0, yearsContract = 0)
        val fa2 = testPlayer(id = 102L, teamId = null, name = "FA 2", pos = Position.SHOOTING_GUARD, salary = 0, yearsContract = 0)

        val offer1 = PendingOffer(id = 1L, gameId = 1L, playerId = fa1.id, teamId = team.id, salary = 7_000_000, years = 2, isRenewal = false, createdMatchday = 10, resolveMatchday = 12)
        val offer2 = PendingOffer(id = 2L, gameId = 1L, playerId = fa2.id, teamId = team.id, salary = 7_000_000, years = 2, isRenewal = false, createdMatchday = 10, resolveMatchday = 12)

        val outcome = FreeAgencyEngine.resolveDueOffers(
            gameId = 1L,
            currentMatchday = 12,
            dueOffers = listOf(offer1, offer2),
            playersById = mapOf(fa1.id to fa1, fa2.id to fa2),
            teamsById = mapOf(team.id to team),
            rostersByTeamId = mapOf(team.id to existingRoster),
            userTeamId = team.id,
            evaluateAcceptance = { _, _ -> true }
        )

        assertEquals("Only 1 of the two 7M offers fits in 10M cap room", 1, outcome.acceptedOffers.size)
        assertEquals(1, outcome.rejectedOffers.size)
    }
}
