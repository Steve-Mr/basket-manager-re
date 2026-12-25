package top.maary.basketmanager.re.engine

import org.junit.Assert.*
import org.junit.Test
import top.maary.basketmanager.re.domain.engine.DraftEngine
import top.maary.basketmanager.re.domain.engine.PlayerDevelopmentEngine
import top.maary.basketmanager.re.domain.engine.RosterParser
import top.maary.basketmanager.re.domain.model.Player
import top.maary.basketmanager.re.domain.model.PlayerStatus
import top.maary.basketmanager.re.domain.model.Position

class Stage2IntegrityTest {

    @Test
    fun testSaridBhullarIsFreeAgentAndMidSeasonScoutingBoardBackfillsTo90() {
        val csv = """
            age;name;positionFirst;positionSecond;potential;salary;skillBlock;skillPass;skillPhysique;skillRebound;skillShotExterior;skillShotFree;skillShotInterior;skillSteal;team;yearsContract;yearsExperience
            21;Sarid Bhullar;5;0;7;0;81;40;79;81;42;47;40;79;0;0;0
        """.trimIndent()

        val parsed = RosterParser.parseRostersCsv(csv.byteInputStream(), gameId = 1L)
        assertEquals(1, parsed.size)
        val sarid = parsed[0].player.copy(
            teamId = null,
            playerStatus = PlayerStatus.FREE_AGENT,
            draftClassSeason = null
        )

        val initialProspects = listOf(sarid).filter {
            it.playerStatus == PlayerStatus.DRAFT_PROSPECT && it.draftClassSeason == 1
        }
        assertEquals("Sarid Bhullar must NOT be counted as a draft prospect", 0, initialProspects.size)

        // Mid-season opening of DraftScreen on Day 45 must generate exactly 90 prospects
        val backfilled = DraftEngine.reconcileDraftClassProspects(
            gameId = 1L,
            currentSeason = 1,
            currentMatchday = 45,
            existingProspectsForSeason = initialProspects
        )
        assertEquals(90, backfilled.size)
        assertTrue(backfilled.all { it.playerStatus == PlayerStatus.DRAFT_PROSPECT })
        assertTrue(backfilled.all { it.draftClassSeason == 1 })
        assertTrue(backfilled.all { it.age in 17..20 })

        // Verify FA query includes Sarid Bhullar and excludes all 90 draft prospects
        val combinedPool = listOf(sarid) + backfilled
        val freeAgents = combinedPool.filter {
            it.teamId == null && (it.playerStatus == PlayerStatus.FREE_AGENT || it.playerStatus == PlayerStatus.UNDRAFTED_FA)
        }
        assertEquals(1, freeAgents.size)
        assertEquals("Sarid Bhullar", freeAgents.first().name)
    }

    @Test
    fun testPartialDraftPoolMidSeasonBackfillsExactDifferenceTo90() {
        val partial12 = DraftEngine.generateDraftProspects(
            gameId = 1L,
            count = 12,
            isPreSeasonPreview = true,
            draftClassSeason = 1
        )
        val addedMidSeason = DraftEngine.reconcileDraftClassProspects(
            gameId = 1L,
            currentSeason = 1,
            currentMatchday = 80,
            existingProspectsForSeason = partial12
        )
        assertEquals(78, addedMidSeason.size)
        assertEquals(90, (partial12 + addedMidSeason).size)

        // During live draft after 15 picks (45 picks remaining, 75 prospects left), reconciliation must add 0
        val live75 = DraftEngine.generateDraftProspects(
            gameId = 1L,
            count = 75,
            isPreSeasonPreview = false,
            draftClassSeason = 1
        )
        val addedDuringLiveDraft = DraftEngine.reconcileDraftClassProspects(
            gameId = 1L,
            currentSeason = 1,
            currentMatchday = 231,
            existingProspectsForSeason = live75,
            remainingPicksCount = 45
        )
        assertEquals(0, addedDuringLiveDraft.size)
    }

    @Test
    fun testUndraftedTop15KeptAndIsolatedAcrossSeasons() {
        val undrafted30 = DraftEngine.generateDraftProspects(
            gameId = 1L,
            count = 30,
            isPreSeasonPreview = false,
            draftClassSeason = 1
        )
        val (kept30, deleted30) = DraftEngine.partitionUndraftedProspects(undrafted30)
        assertEquals(15, kept30.size)
        assertEquals(15, deleted30.size)
        assertTrue(kept30.all { it.playerStatus == PlayerStatus.UNDRAFTED_FA && it.draftClassSeason == null })
        assertTrue(kept30.minOf { it.value } >= deleted30.maxOf { it.value })

        // Proves takeLast(15) bug is fixed: 20 undrafted -> keep 15, delete 5 (NOT keep 5, delete 15)
        val undrafted20 = DraftEngine.generateDraftProspects(
            gameId = 1L,
            count = 20,
            isPreSeasonPreview = false,
            draftClassSeason = 1
        )
        val (kept20, deleted20) = DraftEngine.partitionUndraftedProspects(undrafted20)
        assertEquals(15, kept20.size)
        assertEquals(5, deleted20.size)

        // Cross into Season 2 with all 15 Season 1 UNDRAFTED_FA still unsigned
        val season2Prospects = DraftEngine.generateDraftProspects(
            gameId = 1L,
            count = 90,
            isPreSeasonPreview = true,
            draftClassSeason = 2
        )
        val season2AllUnrostered = kept30 + season2Prospects

        val season2DraftBoard = season2AllUnrostered.filter {
            it.playerStatus == PlayerStatus.DRAFT_PROSPECT && it.draftClassSeason == 2
        }
        val season2FreeAgents = season2AllUnrostered.filter {
            it.teamId == null && (it.playerStatus == PlayerStatus.FREE_AGENT || it.playerStatus == PlayerStatus.UNDRAFTED_FA)
        }
        assertEquals("Season 2 draft board must have exact 90 prospects with zero leftovers", 90, season2DraftBoard.size)
        assertEquals("All 15 Season 1 undrafted players must remain visible in Free Agency", 15, season2FreeAgents.size)
    }

    @Test
    fun testHandleSeasonRetirementsUsesExplicitPlayerStatusNotAge() {
        val olderProspect = Player(
            id = 1L,
            gameId = 1L,
            teamId = null,
            name = "Older Prospect",
            age = 22,
            potential = 7,
            yearsContract = 0,
            salary = 0,
            yearsExperience = 0,
            positionFirst = Position.SMALL_FORWARD,
            skillPhysique = 70,
            skillBlock = 60,
            skillSteal = 60,
            skillRebound = 60,
            skillPass = 65,
            skillShotInterior = 68,
            skillShotExterior = 68,
            skillShotFree = 70,
            playerStatus = PlayerStatus.DRAFT_PROSPECT,
            draftClassSeason = 1
        )
        val youngUndraftedFa = Player(
            id = 2L,
            gameId = 1L,
            teamId = null,
            name = "Young Undrafted FA",
            age = 20,
            potential = 6,
            yearsContract = 0,
            salary = 0,
            yearsExperience = 0,
            positionFirst = Position.POINT_GUARD,
            skillPhysique = 68,
            skillBlock = 50,
            skillSteal = 62,
            skillRebound = 52,
            skillPass = 70,
            skillShotInterior = 65,
            skillShotExterior = 68,
            skillShotFree = 72,
            playerStatus = PlayerStatus.UNDRAFTED_FA,
            draftClassSeason = null
        )

        val (active, retired) = PlayerDevelopmentEngine.handleSeasonRetirements(listOf(olderProspect, youngUndraftedFa))
        assertTrue(retired.isEmpty())
        val updatedProspect = active.first { it.id == 1L }
        val updatedFa = active.first { it.id == 2L }

        assertEquals(23, updatedProspect.age)
        assertEquals(0, updatedProspect.yearsExperience)
        assertEquals(PlayerStatus.DRAFT_PROSPECT, updatedProspect.playerStatus)
        assertEquals(1, updatedProspect.draftClassSeason)

        assertEquals(21, updatedFa.age)
        assertEquals(1, updatedFa.yearsExperience)
        assertEquals(PlayerStatus.UNDRAFTED_FA, updatedFa.playerStatus)
    }
}
