package top.maary.basketmanager.re.engine

import org.junit.Assert.*
import org.junit.Test
import top.maary.basketmanager.re.domain.engine.ContractEngine
import top.maary.basketmanager.re.domain.engine.DraftEngine
import top.maary.basketmanager.re.domain.engine.FreeAgencyEngine
import top.maary.basketmanager.re.domain.model.*
import kotlin.random.Random

class UxNegotiationScoutingTest {

    private fun testPlayer(
        id: Long = 1L,
        name: String = "Test Player",
        age: Int = 27,
        potential: Int = 7,
        yearsContract: Int = 0,
        salary: Int = 10_000_000,
        loyalty: Int = 3,
        teamId: Long? = 1L,
        pos: Position = Position.SMALL_FORWARD,
        skill: Int = 75,
        status: PlayerStatus = PlayerStatus.ACTIVE
    ) = Player(
        id = id,
        gameId = 1L,
        teamId = teamId,
        name = name,
        age = age,
        potential = potential,
        yearsContract = yearsContract,
        salary = salary,
        loyalty = loyalty,
        yearsExperience = 4,
        positionFirst = pos,
        positionSecond = Position.NONE,
        skillPhysique = skill,
        skillBlock = skill,
        skillSteal = skill,
        skillRebound = skill,
        skillPass = skill,
        skillShotInterior = skill,
        skillShotExterior = skill,
        skillShotFree = skill,
        stateEnergy = 99,
        stateForm = 70,
        stateInjury = 0,
        playerStatus = status
    )

    private fun testTeam(id: Long, name: String, salaryCap: Int = 70_000_000) = Team(
        id = id,
        gameId = 1L,
        name = name,
        fullName = name,
        conference = Conference.EAST,
        division = Division.E1_ATLANTIC,
        salaryCap = salaryCap,
        colorHex = "#1E40AF"
    )

    @Test
    fun testContractYearsImpactByAgeBracket() {
        val prime = testPlayer(age = 27, potential = 7, skill = 80)
        val youngHighPot = testPlayer(age = 22, potential = 8, skill = 76)
        val veteran = testPlayer(age = 37, potential = 5, skill = 75)

        val primeMarket = ContractEngine.calculateMarketDemandSalary(prime, isHomeTeamRenewal = false).first
        val youngMarket = ContractEngine.calculateMarketDemandSalary(youngHighPot, isHomeTeamRenewal = false).first
        val vetMarket = ContractEngine.calculateMarketDemandSalary(veteran, isHomeTeamRenewal = false).first

        // Prime prefers 3-4 years (4 yr > 1 yr)
        assertEquals(3..4, ContractEngine.calculatePreferredTermRange(prime))
        assertTrue(
            ContractEngine.estimateAcceptanceChancePct(prime, primeMarket, 4, false) >
                ContractEngine.estimateAcceptanceChancePct(prime, primeMarket, 1, false)
        )

        // Young high-potential prefers 2-3 years (2-3 yr > 4 yr)
        assertEquals(2..3, ContractEngine.calculatePreferredTermRange(youngHighPot))
        assertTrue(
            ContractEngine.estimateAcceptanceChancePct(youngHighPot, youngMarket, 2, false) >
                ContractEngine.estimateAcceptanceChancePct(youngHighPot, youngMarket, 4, false)
        )
        assertTrue(
            ContractEngine.estimateAcceptanceChancePct(youngHighPot, youngMarket, 3, false) >
                ContractEngine.estimateAcceptanceChancePct(youngHighPot, youngMarket, 4, false)
        )

        // Veteran 37yo prefers 1-2 years (1-2 yr > 4 yr)
        assertEquals(1..2, ContractEngine.calculatePreferredTermRange(veteran))
        assertTrue(
            ContractEngine.estimateAcceptanceChancePct(veteran, vetMarket, 1, false) >
                ContractEngine.estimateAcceptanceChancePct(veteran, vetMarket, 4, false)
        )
        assertTrue(
            ContractEngine.estimateAcceptanceChancePct(veteran, vetMarket, 2, false) >
                ContractEngine.estimateAcceptanceChancePct(veteran, vetMarket, 4, false)
        )

        // Competitive score term multiplier bounded to [0.96, 1.04] and strictly disabled when player == null
        listOf(prime, youngHighPot, veteran).forEach { p ->
            for (yrs in 1..4) {
                val mult = ContractEngine.calculateCompetitiveTermMultiplier(p, yrs)
                assertTrue("Multiplier $mult out of [0.96, 1.04]", mult in 0.96..1.04)
            }
        }
        val legacyScore = FreeAgencyEngine.calculateCompetitiveOfferScore(10_000_000, 70_000_000, years = 4)
        assertEquals(10_000_000.0, legacyScore, 0.0001)
        val prime4Score = FreeAgencyEngine.calculateCompetitiveOfferScore(10_000_000, 70_000_000, years = 4, player = prime)
        val prime1Score = FreeAgencyEngine.calculateCompetitiveOfferScore(10_000_000, 70_000_000, years = 1, player = prime)
        assertTrue(prime4Score > prime1Score)

        // 5-year total extension penalty is preserved (not silently clamped to 4)
        assertTrue(
            ContractEngine.calculateTermAcceptanceBonusPct(youngHighPot, 5) <
                ContractEngine.calculateTermAcceptanceBonusPct(youngHighPot, 4)
        )
        assertTrue(
            ContractEngine.calculateTermAcceptanceBonusPct(veteran, 5) <
                ContractEngine.calculateTermAcceptanceBonusPct(veteran, 4)
        )
    }

    @Test
    fun testRenewalPatienceAllowsMultipleAttemptsInDay227To229WithoutForcedRaise() {
        val highLoyalty = testPlayer(id = 10L, loyalty = 4)
        val lowLoyalty = testPlayer(id = 11L, loyalty = 2)

        assertEquals(3, ContractEngine.maxNegotiationAttempts(highLoyalty))
        assertEquals(2, ContractEngine.maxNegotiationAttempts(lowLoyalty))

        // Day 227: 1st rejection on low-loyalty still leaves 1 attempt on the same day (Day 227)
        val firstRejection = PendingOffer(
            id = 1L,
            gameId = 1L,
            playerId = lowLoyalty.id,
            teamId = 1L,
            salary = 8_000_000,
            years = 2,
            isRenewal = true,
            createdMatchday = 227,
            resolveMatchday = 227,
            status = OfferStatus.REJECTED
        )
        assertEquals(
            1,
            ContractEngine.remainingNegotiationAttempts(listOf(firstRejection), lowLoyalty, 1L, isRenewal = true, currentMatchday = 227)
        )

        // 2nd rejection with same salary (no forced raise) exhausts attempts on Day 227
        val secondRejection = firstRejection.copy(id = 2L)
        assertEquals(
            0,
            ContractEngine.remainingNegotiationAttempts(listOf(firstRejection, secondRejection), lowLoyalty, 1L, isRenewal = true, currentMatchday = 227)
        )

        // High-loyalty still has 1 left after 2 rejections on Day 227
        val highRej1 = firstRejection.copy(id = 3L, playerId = highLoyalty.id)
        val highRej2 = firstRejection.copy(id = 4L, playerId = highLoyalty.id, createdMatchday = 228, resolveMatchday = 228)
        assertEquals(
            1,
            ContractEngine.remainingNegotiationAttempts(listOf(highRej1, highRej2), highLoyalty, 1L, isRenewal = true, currentMatchday = 228)
        )
        val highRej3 = firstRejection.copy(id = 5L, playerId = highLoyalty.id, createdMatchday = 229, resolveMatchday = 229)
        assertEquals(
            0,
            ContractEngine.remainingNegotiationAttempts(listOf(highRej1, highRej2, highRej3), highLoyalty, 1L, isRenewal = true, currentMatchday = 229)
        )
    }

    @Test
    fun testInstantFreeAgentCompetitiveResolution() {
        val userTeam = testTeam(1L, "USR", salaryCap = 90_000_000)
        val cpuTeamA = testTeam(2L, "CPUA", salaryCap = 90_000_000)
        val cpuTeamB = testTeam(3L, "CPUB", salaryCap = 90_000_000)
        val teams = listOf(userTeam, cpuTeamA, cpuTeamB)
        val fa = testPlayer(id = 50L, name = "Star Agent", age = 26, potential = 7, teamId = null, skill = 78, status = PlayerStatus.FREE_AGENT)
        val market = ContractEngine.calculateMarketDemandSalary(fa, isHomeTeamRenewal = false).first
        val emptyRosters = mapOf(1L to emptyList<Player>(), 2L to emptyList<Player>(), 3L to emptyList<Player>())

        // 1. User wins with high offer and beats CPU bidders
        val winResult = FreeAgencyEngine.resolveInstantFreeAgentOffer(
            gameId = 1L,
            currentMatchday = 233,
            player = fa,
            userTeam = userTeam,
            offeredSalary = (market * 1.4).toInt(),
            offeredYears = 4,
            teams = teams,
            rostersByTeamId = emptyRosters,
            existingOffers = emptyList(),
            random = Random(42L),
            evaluateAcceptance = { _, _ -> true }
        )
        assertTrue(winResult.acceptedByUser)
        assertEquals(userTeam.id, winResult.signedPlayer?.teamId)
        assertTrue(winResult.feedbackMessage.contains("outbid"))

        // 2. Low user offer is immediately outbid & signed by CPU
        val outbidResult = FreeAgencyEngine.resolveInstantFreeAgentOffer(
            gameId = 1L,
            currentMatchday = 233,
            player = fa,
            userTeam = userTeam,
            offeredSalary = 500_000,
            offeredYears = 1,
            teams = teams,
            rostersByTeamId = emptyRosters,
            existingOffers = emptyList(),
            random = Random(7L),
            evaluateAcceptance = { _, offer -> offer.teamId != userTeam.id }
        )
        assertFalse(outbidResult.acceptedByUser)
        assertNotNull(outbidResult.winningOffer)
        assertNotEquals(userTeam.id, outbidResult.winningOffer?.teamId)
        assertEquals(outbidResult.winningOffer?.teamId, outbidResult.signedPlayer?.teamId)
        assertTrue(outbidResult.feedbackMessage.contains("immediately signed with"))

        // 3. Single offer rejected (no competing CPU bidders) leaves player free
        val rejectedResult = FreeAgencyEngine.resolveInstantFreeAgentOffer(
            gameId = 1L,
            currentMatchday = 233,
            player = fa,
            userTeam = userTeam,
            offeredSalary = 500_000,
            offeredYears = 1,
            teams = listOf(userTeam),
            rostersByTeamId = mapOf(1L to emptyList()),
            existingOffers = emptyList(),
            random = Random(99L),
            evaluateAcceptance = { _, _ -> false }
        )
        assertFalse(rejectedResult.acceptedByUser)
        assertNull(rejectedResult.winningOffer)
        assertNull(rejectedResult.signedPlayer)
        assertTrue(rejectedResult.feedbackMessage.contains("REJECTED"))
    }

    @Test
    fun testMidSeasonProspectFluctuationAndScoutingReportInvariants() {
        val preview = DraftEngine.generateDraftProspects(
            gameId = 1L,
            count = DraftEngine.DRAFT_CLASS_SIZE,
            isPreSeasonPreview = true,
            draftClassSeason = 1,
            random = Random(1234L)
        ).mapIndexed { idx, p -> p.copy(id = (idx + 1).toLong()) }

        val draftReady = DraftEngine.generateDraftProspects(
            gameId = 1L,
            count = DraftEngine.DRAFT_CLASS_SIZE,
            isPreSeasonPreview = false,
            draftClassSeason = 1,
            random = Random(1234L)
        )

        val previewMean = preview.map { it.overallRating }.average()
        val draftReadyMean = draftReady.map { it.overallRating }.average()
        assertTrue("Pre-season preview ($previewMean) should start lower than draft day ($draftReadyMean)", previewMean < draftReadyMean)

        // Run all 6 scouting-day ticks
        var evolved = preview
        val evolutionRng = Random(5678L)
        DraftEngine.MID_SEASON_SCOUTING_DAYS.sorted().forEach {
            evolved = DraftEngine.evolveDraftProspectsMidSeason(evolved, evolutionRng)
        }
        val skillDeltas = preview.zip(evolved).map { (before, after) ->
            val beforeSum = before.skillPhysique + before.skillBlock + before.skillSteal + before.skillRebound +
                before.skillPass + before.skillShotInterior + before.skillShotExterior + before.skillShotFree
            val afterSum = after.skillPhysique + after.skillBlock + after.skillSteal + after.skillRebound +
                after.skillPass + after.skillShotInterior + after.skillShotExterior + after.skillShotFree
            afterSum - beforeSum
        }
        assertTrue("Expected risers after 6 ticks", skillDeltas.any { it > 0 })
        assertTrue("Expected fallers after 6 ticks", skillDeltas.any { it < 0 })

        // Verify Draft Day mean convergence after 6 scouting ticks
        val evolvedMean = evolved.map { it.overallRating }.average()
        assertTrue(
            "Evolved draft-day mean ($evolvedMean) should converge near draft-ready mean ($draftReadyMean)",
            kotlin.math.abs(evolvedMean - draftReadyMean) <= 0.8
        )

        // Verify potential grade single source of truth across 3..10
        for (pot in 3..10) {
            val grade = DraftEngine.formatPotentialGrade(pot)
            val report = DraftEngine.buildScoutingReport(evolved.first().copy(potential = pot), 100)
            assertEquals(grade, report.potentialGrade)
        }

        // Verify scouting range midpoint has no strong upward bias across the draft class
        val avgMidDelta = evolved.map { p ->
            val r = DraftEngine.buildScoutingReport(p, 10)
            ((r.overallRange.first + r.overallRange.last) / 2.0) - p.overallRating
        }.average()
        assertTrue("Scouting report midpoint should be unbiased (avgDelta=$avgMidDelta)", kotlin.math.abs(avgMidDelta) <= 1.0)

        // Verify scouting report invariants: deterministic, contains true values, width narrows 8 -> 6 -> 4
        val sample = evolved.first()
        val early = DraftEngine.buildScoutingReport(sample, 10)
        val earlyRepeat = DraftEngine.buildScoutingReport(sample, 10)
        val mid = DraftEngine.buildScoutingReport(sample, 80)
        val late = DraftEngine.buildScoutingReport(sample, 160)
        val draftDay = DraftEngine.buildScoutingReport(sample, 231)

        assertEquals(early, earlyRepeat)
        assertEquals(60, early.accuracyPct)
        assertEquals(75, mid.accuracyPct)
        assertEquals(88, late.accuracyPct)
        assertEquals(92, draftDay.accuracyPct)

        assertEquals(4, early.halfWidth)
        assertEquals(3, mid.halfWidth)
        assertEquals(2, late.halfWidth)
        assertEquals(2, draftDay.halfWidth)

        assertTrue((early.overallRange.last - early.overallRange.first) >= (mid.overallRange.last - mid.overallRange.first))
        assertTrue((mid.overallRange.last - mid.overallRange.first) >= (late.overallRange.last - late.overallRange.first))

        listOf(early, mid, late, draftDay).forEach { r ->
            assertTrue(sample.overallRating in r.overallRange)
            assertTrue(sample.attackRating in r.attackRange)
            assertTrue(sample.defenseRating in r.defenseRange)
            assertTrue(sample.skillPhysique in r.skillRanges[1]!!)
            assertTrue(sample.skillBlock in r.skillRanges[2]!!)
            assertTrue(sample.skillSteal in r.skillRanges[3]!!)
            assertTrue(sample.skillRebound in r.skillRanges[4]!!)
            assertTrue(sample.skillPass in r.skillRanges[5]!!)
            assertTrue(sample.skillShotInterior in r.skillRanges[6]!!)
            assertTrue(sample.skillShotExterior in r.skillRanges[7]!!)
            assertTrue(sample.skillShotFree in r.skillRanges[8]!!)
        }
    }
}
