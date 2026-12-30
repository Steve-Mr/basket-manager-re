package top.maary.basketmanager.re.engine

import org.junit.Assert.*
import org.junit.Test
import top.maary.basketmanager.re.domain.engine.*
import top.maary.basketmanager.re.domain.model.*
import java.io.File
import kotlin.math.abs
import kotlin.random.Random

class MultiSeasonBalanceTest {

    private data class SeasonTelemetry(
        val season: Int,
        val activeLeaguePlayers: Int,
        val draftBoardCount: Int,
        val crossSeasonLeakCount: Int,
        val avgOvr: Double,
        val stars90Plus: Int,
        val posShares: Map<Position, Double>,
        val avgTeamPpg: Double,
        val non240RegTeamGames: Int,
        val avgCapUsagePct: Double,
        val minTeamRosterSize: Int,
        val negativeSalaryCount: Int,
        val illegalLineups: Int,
        val retiredCount: Int,
        val emergencySigningsCount: Int,
        val championTeamId: Long
    )

    private data class PlayerFingerprint(
        val id: Long,
        val name: String,
        val teamId: Long?,
        val overallRating: Int,
        val salary: Int,
        val age: Int,
        val playerStatus: PlayerStatus
    )

    private data class SimulationRunResult(
        val telemetry: List<SeasonTelemetry>,
        val finalStandings: List<StandingsItem>,
        val finalPlayers: List<PlayerFingerprint>
    )

    private fun standardTeams(): List<Team> {
        val defs = listOf(
            "BOS" to Division.E1_ATLANTIC, "BRO" to Division.E1_ATLANTIC, "NYK" to Division.E1_ATLANTIC, "PHI" to Division.E1_ATLANTIC, "TOR" to Division.E1_ATLANTIC,
            "CHI" to Division.E2_CENTRAL, "CLE" to Division.E2_CENTRAL, "DET" to Division.E2_CENTRAL, "IND" to Division.E2_CENTRAL, "MIL" to Division.E2_CENTRAL,
            "ATL" to Division.E3_SOUTHEAST, "CHA" to Division.E3_SOUTHEAST, "MIA" to Division.E3_SOUTHEAST, "ORL" to Division.E3_SOUTHEAST, "WAS" to Division.E3_SOUTHEAST,
            "DAL" to Division.W1_SOUTHWEST, "HOU" to Division.W1_SOUTHWEST, "MEM" to Division.W1_SOUTHWEST, "NOR" to Division.W1_SOUTHWEST, "SAN" to Division.W1_SOUTHWEST,
            "DEN" to Division.W2_NORTHWEST, "MIN" to Division.W2_NORTHWEST, "POR" to Division.W2_NORTHWEST, "OKC" to Division.W2_NORTHWEST, "UTA" to Division.W2_NORTHWEST,
            "GSW" to Division.W3_PACIFIC, "LAC" to Division.W3_PACIFIC, "LAL" to Division.W3_PACIFIC, "PHO" to Division.W3_PACIFIC, "SAC" to Division.W3_PACIFIC
        )
        return defs.mapIndexed { idx, (name, div) ->
            Team(
                id = (idx + 1).toLong(),
                gameId = 1L,
                name = name,
                conference = div.conference,
                division = div,
                salaryCap = Team.getDefaultSalaryCap(name),
                colorHex = Team.getTeamColor(name)
            )
        }
    }

    private fun locateRosterCsv(): File {
        return File("src/main/res/raw/rosters.csv").takeIf { it.exists() }
            ?: File("app/src/main/res/raw/rosters.csv")
    }

    private fun runHeadlessSeasons(seasons: Int, seed: Long, printReport: Boolean = false): SimulationRunResult {
        val rng = Random(seed)
        var teams = standardTeams()
        val teamByName = teams.associateBy { it.name.uppercase() }
        var nextPlayerId = 1L

        val csvFile = locateRosterCsv()
        assertTrue("rosters.csv must exist for headless balance test", csvFile.exists())

        val playersById = linkedMapOf<Long, Player>()
        csvFile.inputStream().use { stream ->
            RosterParser.parseRostersCsv(stream, gameId = 1L, random = rng).forEach { parsed ->
                val matchedTeam = teamByName[parsed.teamCode.uppercase()]
                val assignedTeamId = if (parsed.teamCode == "0" || matchedTeam == null) null else matchedTeam.id
                val status = if (assignedTeamId != null) PlayerStatus.ACTIVE else PlayerStatus.FREE_AGENT
                val id = nextPlayerId++
                playersById[id] = parsed.player.copy(
                    id = id,
                    gameId = 1L,
                    teamId = assignedTeamId,
                    playerStatus = status,
                    draftClassSeason = null
                )
            }
        }

        // Initial Season 1 preview draft class (90 players)
        DraftEngine.generateDraftProspects(
            gameId = 1L,
            count = DraftEngine.DRAFT_CLASS_SIZE,
            isPreSeasonPreview = true,
            draftClassSeason = 1,
            random = rng
        ).forEach { p ->
            val id = nextPlayerId++
            playersById[id] = p.copy(id = id)
        }

        val telemetryList = mutableListOf<SeasonTelemetry>()
        var lastStandings: List<StandingsItem> = emptyList()

        for (season in 1..seasons) {
            val teamMap = teams.associateBy { it.id }
            val tacticsByTeam = teams.associate { it.id to Tactic(gameId = 1L, teamId = it.id) }.toMutableMap()
            val standingsByTeam = teams.associate { t ->
                t.id to StandingsItem(
                    teamId = t.id,
                    teamName = t.name,
                    conference = t.conference,
                    division = t.division,
                    gamesWon = 0,
                    gamesLost = 0,
                    pointsScored = 0,
                    pointsAllowed = 0
                )
            }.toMutableMap()

            val schedule = SeasonCalendarEngine.generateSeasonSchedule(1L, teams, rng)
            assertEquals("Each season must schedule 1230 regular-season games", 1230, schedule.size)
            val matchesByDay = schedule.groupBy { it.matchday }
            val recentStatsByPlayer = mutableMapOf<Long, ArrayDeque<MatchResult>>()

            var non240RegTeamGames = 0
            var illegalLineups = 0
            var totalRegTeamPoints = 0L
            var totalRegTeamGames = 0L

            // Regular season (Days 1..166)
            for (day in 1..166) {
                // Step 1: daily state evolution
                val allIds = playersById.keys.toList()
                for (pid in allIds) {
                    val p = playersById[pid] ?: continue
                    playersById[pid] = PlayerDevelopmentEngine.evolveDailyPlayerState(p, rng).updatedPlayer
                }

                // Step 2: 10-day development tick (skip DRAFT_PROSPECT)
                for (pid in allIds) {
                    val p = playersById[pid] ?: continue
                    if (p.playerStatus == PlayerStatus.DRAFT_PROSPECT) continue
                    if ((p.id % 10L) != (day.toLong() % 10L)) continue
                    val recent = recentStatsByPlayer[pid]?.filter { it.matchday > day - 10 } ?: emptyList()
                    val report = PlayerDevelopmentEngine.developPlayerAuthentic(p, recent, day, userTeamId = -1L, random = rng)
                    playersById[pid] = report.updatedPlayer
                }

                // Step 2b: Mid-season draft prospect fluctuation on scouting days
                if (day in DraftEngine.MID_SEASON_SCOUTING_DAYS) {
                    val prospects = playersById.values.filter {
                        it.playerStatus == PlayerStatus.DRAFT_PROSPECT && it.draftClassSeason == season
                    }
                    DraftEngine.evolveDraftProspectsMidSeason(prospects, rng).forEach { evolved ->
                        playersById[evolved.id] = evolved
                    }
                }

                val dayMatches = matchesByDay[day] ?: emptyList()
                for (match in dayMatches) {
                    val localTeam = teamMap[match.teamLocalId] ?: continue
                    val visitorTeam = teamMap[match.teamVisitorId] ?: continue
                    val localRoster = playersById.values.filter { it.teamId == localTeam.id }
                    val visitorRoster = playersById.values.filter { it.teamId == visitorTeam.id }

                    val localTactic = LineupOptimizer.optimizeLineup(localRoster, tacticsByTeam[localTeam.id] ?: Tactic(gameId = 1L, teamId = localTeam.id))
                    val visitorTactic = LineupOptimizer.optimizeLineup(visitorRoster, tacticsByTeam[visitorTeam.id] ?: Tactic(gameId = 1L, teamId = visitorTeam.id))
                    tacticsByTeam[localTeam.id] = localTactic
                    tacticsByTeam[visitorTeam.id] = visitorTactic

                    if (localTactic.rotationIds.distinct().size != 10) illegalLineups++
                    if (visitorTactic.rotationIds.distinct().size != 10) illegalLineups++

                    val sim = MatchSimulationEngine.simulateMatch(
                        match = match,
                        localTeam = localTeam,
                        visitorTeam = visitorTeam,
                        localPlayers = localRoster,
                        visitorPlayers = visitorRoster,
                        localTactic = localTactic,
                        visitorTactic = visitorTactic,
                        isPlayoffs = false,
                        userTeamId = -1L,
                        random = rng
                    )

                    val lScore = sim.match.localScore ?: 0
                    val vScore = sim.match.visitorScore ?: 0
                    totalRegTeamPoints += lScore + vScore
                    totalRegTeamGames += 2

                    val isOt = (sim.match.localOt ?: 0) > 0 || (sim.match.visitorOt ?: 0) > 0
                    val lMins = sim.playerResults.filter { it.teamId == localTeam.id }.sumOf { it.minutesPlayed }
                    val vMins = sim.playerResults.filter { it.teamId == visitorTeam.id }.sumOf { it.minutesPlayed }
                    if (!isOt) {
                        if (lMins != 240) non240RegTeamGames++
                        if (vMins != 240) non240RegTeamGames++
                    }

                    sim.updatedPlayers.forEach { up ->
                        playersById[up.id] = up
                    }
                    sim.playerResults.forEach { pr ->
                        val deque = recentStatsByPlayer.getOrPut(pr.playerId) { ArrayDeque() }
                        deque.addLast(pr)
                        while (deque.size > 15) deque.removeFirst()
                    }

                    val lWin = lScore > vScore
                    val ls = standingsByTeam[localTeam.id]!!
                    standingsByTeam[localTeam.id] = ls.copy(
                        gamesWon = ls.gamesWon + if (lWin) 1 else 0,
                        gamesLost = ls.gamesLost + if (lWin) 0 else 1,
                        pointsScored = ls.pointsScored + lScore,
                        pointsAllowed = ls.pointsAllowed + vScore
                    )
                    val vs = standingsByTeam[visitorTeam.id]!!
                    standingsByTeam[visitorTeam.id] = vs.copy(
                        gamesWon = vs.gamesWon + if (!lWin) 1 else 0,
                        gamesLost = vs.gamesLost + if (!lWin) 0 else 1,
                        pointsScored = vs.pointsScored + vScore,
                        pointsAllowed = vs.pointsAllowed + lScore
                    )
                }
            }

            val standings = standingsByTeam.values.toList()
            lastStandings = standings
            val eastSorted = standings.filter { it.conference == Conference.EAST }
                .sortedWith(compareByDescending<StandingsItem> { it.gamesWon }.thenBy { it.gamesLost }.thenByDescending { it.pointDiff })
            val westSorted = standings.filter { it.conference == Conference.WEST }
                .sortedWith(compareByDescending<StandingsItem> { it.gamesWon }.thenBy { it.gamesLost }.thenByDescending { it.pointDiff })

            // Playoffs (4 rounds)
            val allPlayoffSeries = mutableListOf<PlayoffSeries>()
            fun simSeries(series: PlayoffSeries): PlayoffSeries {
                var cur = series
                var matchIdCounter = 10_000L + series.round * 100L + series.team1Id
                while (cur.winnerTeamId == null) {
                    val gameIdx = cur.team1Wins + cur.team2Wins
                    val (homeId, awayId) = PlayoffsEngine.determinePlayoffHomeTeam(cur, gameIdx)
                    val homeTeam = teamMap[homeId]!!
                    val awayTeam = teamMap[awayId]!!
                    val homeRoster = playersById.values.filter { it.teamId == homeId }
                    val awayRoster = playersById.values.filter { it.teamId == awayId }
                    val homeTactic = LineupOptimizer.optimizeLineup(homeRoster, tacticsByTeam[homeId] ?: Tactic(gameId = 1L, teamId = homeId))
                    val awayTactic = LineupOptimizer.optimizeLineup(awayRoster, tacticsByTeam[awayId] ?: Tactic(gameId = 1L, teamId = awayId))
                    val gameMatch = Match(id = matchIdCounter++, gameId = 1L, matchday = 168 + series.round * 15, teamLocalId = homeId, teamVisitorId = awayId)
                    val sim = MatchSimulationEngine.simulateMatch(gameMatch, homeTeam, awayTeam, homeRoster, awayRoster, homeTactic, awayTactic, isPlayoffs = true, userTeamId = -1L, random = rng)
                    sim.updatedPlayers.forEach { playersById[it.id] = it }
                    val winnerId = if ((sim.match.localScore ?: 0) > (sim.match.visitorScore ?: 0)) homeId else awayId
                    cur = PlayoffsEngine.updateSeriesAfterMatch(cur, winnerId)
                }
                return cur
            }

            val r1 = PlayoffsEngine.generatePlayoffFirstRound(1L, eastSorted, westSorted).map { simSeries(it) }
            allPlayoffSeries.addAll(r1)
            val r2 = PlayoffsEngine.generateConferenceSemifinals(1L, r1, standings).map { simSeries(it) }
            allPlayoffSeries.addAll(r2)
            val r3 = PlayoffsEngine.generateConferenceFinals(1L, r2, standings).map { simSeries(it) }
            allPlayoffSeries.addAll(r3)
            val finals = PlayoffsEngine.generateNbaFinals(1L, r3, standings)!!.let { simSeries(it) }
            allPlayoffSeries.add(finals)
            val championTeamId = finals.winnerTeamId!!

            // Day 226: Retirements + Salary Cap Adjustments
            val (activeAfterRetire, retired) = PlayerDevelopmentEngine.handleSeasonRetirements(playersById.values.toList(), rng)
            playersById.clear()
            activeAfterRetire.forEach { playersById[it.id] = it }

            val capAdjustments = FinanceEngine.calculateSalaryCapAdjustments(standings, allPlayoffSeries)
            teams = teams.map { t ->
                val delta = capAdjustments[t.id]?.deltaSalaryCap ?: 0
                t.copy(salaryCap = (t.salaryCap + delta).coerceIn(FinanceEngine.SALARY_CAP_MIN, FinanceEngine.SALARY_CAP_MAX))
            }

            // Days 226..228: 3 CPU renewal rounds respecting 120% Bird Rights cap
            for (renewalRound in 0 until 3) {
                for (team in teams) {
                    val roster = playersById.values.filter { it.teamId == team.id }
                    roster.filter { it.yearsContract == 0 }.forEach { p ->
                        val shouldRenew = p.overallRating >= 76 || (p.age < 25 && p.potential >= 7) || (p.age > 33 && p.overallRating >= 80)
                        if (shouldRenew && rng.nextInt(0, 10) < (p.loyalty + 3).coerceIn(1, 9)) {
                            val years = when {
                                p.age <= 25 -> rng.nextInt(2, 5)
                                p.age <= 30 -> rng.nextInt(1, 5)
                                else -> rng.nextInt(1, 3)
                            }
                            val (marketBase, _) = ContractEngine.calculateMarketDemandSalary(p, isHomeTeamRenewal = true)
                            val updatedRoster = playersById.values.filter { it.teamId == team.id }
                            val birdRoom = ContractEngine.calculateRenewalCapAvailable(team.salaryCap, updatedRoster, p.id)
                            if (ContractEngine.canAffordRenewal(marketBase, birdRoom)) {
                                playersById[p.id] = p.copy(yearsContract = years, salary = marketBase)
                            }
                        }
                    }
                }
            }

            // Day 229: Release unrenewed players
            val unrenewedIds = playersById.values.filter { it.yearsContract == 0 && it.teamId != null }.map { it.id }
            unrenewedIds.forEach { pid ->
                val p = playersById[pid]!!
                playersById[pid] = p.copy(teamId = null, salary = 0, playerStatus = PlayerStatus.FREE_AGENT, draftClassSeason = null)
            }

            // Day 230: Draft Order & Pre-Draft Board Check
            val draftOrder = DraftEngine.calculateDraftOrder(standings, rng)
            val allProspectsNow = playersById.values.filter { it.playerStatus == PlayerStatus.DRAFT_PROSPECT }
            val currentDraftBoard = allProspectsNow.filter { it.draftClassSeason == season }
                .sortedByDescending { it.overallRating }
                .toMutableList()
            val crossSeasonLeakCount = allProspectsNow.count { it.draftClassSeason != season }
            val draftBoardCount = currentDraftBoard.size

            // Days 231..232: Execute Round 1 & Round 2 (60 picks)
            for (round in 1..2) {
                draftOrder.forEachIndexed { idx, teamId ->
                    if (currentDraftBoard.isEmpty()) return@forEachIndexed
                    val pickPos = idx + 1
                    val roster = playersById.values.filter { it.teamId == teamId }
                    val selected = DraftEngine.cpuSelectProspect(roster, currentDraftBoard, pickPos, rng)
                    val (salary, years) = DraftEngine.calculateRookieSalary(round, pickPos, rng)
                    playersById[selected.id] = selected.copy(
                        teamId = teamId,
                        salary = salary,
                        yearsContract = years,
                        playerStatus = PlayerStatus.ACTIVE,
                        draftClassSeason = null
                    )
                    currentDraftBoard.removeAll { it.id == selected.id }
                }
            }

            // Day 232->233: Keep top 15 undrafted as UNDRAFTED_FA, delete remaining
            val (keptUndrafted, deletedUndrafted) = DraftEngine.partitionUndraftedProspects(currentDraftBoard)
            keptUndrafted.forEach { p -> playersById[p.id] = p }
            deletedUndrafted.forEach { p -> playersById.remove(p.id) }

            // Day 234: CPU Free Agency + Emergency Roster Floor
            val freeAgents = playersById.values.filter {
                it.teamId == null && (it.playerStatus == PlayerStatus.FREE_AGENT || it.playerStatus == PlayerStatus.UNDRAFTED_FA)
            }
            val rosterMap = teams.associate { it.id to playersById.values.filter { p -> p.teamId == it.id } }
            val cpuSignings = FreeAgencyEngine.evaluateCpuSignings(teams, freeAgents, rosterMap, userTeamId = -1L, random = rng)
            var emergencyCount = 0
            cpuSignings.forEach { (signed, team) ->
                if (signed.id == 0L) {
                    emergencyCount++
                    val newId = nextPlayerId++
                    playersById[newId] = signed.copy(
                        id = newId,
                        teamId = team.id,
                        playerStatus = PlayerStatus.ACTIVE,
                        draftClassSeason = null
                    )
                } else {
                    playersById[signed.id] = signed.copy(
                        teamId = team.id,
                        playerStatus = PlayerStatus.ACTIVE,
                        draftClassSeason = null
                    )
                }
            }

            // Record Season Telemetry (before generating next season's preview draft class)
            val activeLeague = playersById.values.filter { it.playerStatus != PlayerStatus.DRAFT_PROSPECT }
            val avgOvr = activeLeague.map { it.overallRating }.average()
            val stars90Plus = activeLeague.count { it.overallRating >= 90 }
            val posShares = Position.entries.filter { it != Position.NONE }.associateWith { pos ->
                (activeLeague.count { it.positionFirst == pos } * 100.0) / activeLeague.size.coerceAtLeast(1)
            }
            val avgTeamPpg = totalRegTeamPoints.toDouble() / totalRegTeamGames.coerceAtLeast(1L)
            val teamCapUsages = teams.map { t ->
                val payroll = playersById.values.filter { it.teamId == t.id && it.yearsContract > 0 }.sumOf { it.salary }
                (payroll * 100.0) / t.salaryCap.coerceAtLeast(1)
            }
            val avgCapUsagePct = teamCapUsages.average()
            val minTeamRosterSize = teams.minOf { t -> playersById.values.count { it.teamId == t.id } }
            val negativeSalaryCount = activeLeague.count { it.salary < 0 }

            val snap = SeasonTelemetry(
                season = season,
                activeLeaguePlayers = activeLeague.size,
                draftBoardCount = draftBoardCount,
                crossSeasonLeakCount = crossSeasonLeakCount,
                avgOvr = avgOvr,
                stars90Plus = stars90Plus,
                posShares = posShares,
                avgTeamPpg = avgTeamPpg,
                non240RegTeamGames = non240RegTeamGames,
                avgCapUsagePct = avgCapUsagePct,
                minTeamRosterSize = minTeamRosterSize,
                negativeSalaryCount = negativeSalaryCount,
                illegalLineups = illegalLineups,
                retiredCount = retired.size,
                emergencySigningsCount = emergencyCount,
                championTeamId = championTeamId
            )
            telemetryList.add(snap)

            if (printReport) {
                val posStr = posShares.entries.joinToString(",") { "${it.key.shortName}=${"%.1f".format(it.value)}%" }
                println(
                    "S$season: pool=${snap.activeLeaguePlayers} draft=${snap.draftBoardCount}(leak=${snap.crossSeasonLeakCount}) " +
                        "avgOvr=${"%.2f".format(snap.avgOvr)} 90+=${snap.stars90Plus} ppg=${"%.2f".format(snap.avgTeamPpg)} " +
                        "capUse=${"%.1f".format(snap.avgCapUsagePct)}% minRoster=${snap.minTeamRosterSize} " +
                        "ret=${snap.retiredCount} emerg=${snap.emergencySigningsCount} champ=${snap.championTeamId} " +
                        "non240=${snap.non240RegTeamGames} illegal=${snap.illegalLineups} [$posStr]"
                )
            }

            // Generate next season's 90 preview prospects
            if (season < seasons) {
                DraftEngine.generateDraftProspects(
                    gameId = 1L,
                    count = DraftEngine.DRAFT_CLASS_SIZE,
                    isPreSeasonPreview = true,
                    draftClassSeason = season + 1,
                    random = rng
                ).forEach { p ->
                    val id = nextPlayerId++
                    playersById[id] = p.copy(id = id)
                }
            }
        }

        val fingerprints = playersById.values
            .sortedBy { it.id }
            .map { PlayerFingerprint(it.id, it.name, it.teamId, it.overallRating, it.salary, it.age, it.playerStatus) }
        return SimulationRunResult(
            telemetry = telemetryList,
            finalStandings = lastStandings.sortedBy { it.teamId },
            finalPlayers = fingerprints
        )
    }

    @Test
    fun testTenSeasonHeadlessLeagueBalanceCorridors() {
        val result = runHeadlessSeasons(seasons = 10, seed = 20261225L, printReport = true)
        assertEquals(10, result.telemetry.size)

        result.telemetry.forEach { s ->
            assertEquals("S${s.season}: illegalLineups must be 0", 0, s.illegalLineups)
            assertEquals("S${s.season}: non240RegTeamGames must be 0", 0, s.non240RegTeamGames)
            assertEquals("S${s.season}: negativeSalaryCount must be 0", 0, s.negativeSalaryCount)
            assertTrue("S${s.season}: minTeamRosterSize must be >= 13 (was ${s.minTeamRosterSize})", s.minTeamRosterSize >= 13)
            assertEquals("S${s.season}: draftBoardCount must be 90", 90, s.draftBoardCount)
            assertEquals("S${s.season}: crossSeasonLeakCount must be 0", 0, s.crossSeasonLeakCount)
            assertTrue("S${s.season}: activeLeaguePlayers ${s.activeLeaguePlayers} must be in 480..680", s.activeLeaguePlayers in 480..680)
            assertTrue("S${s.season}: stars90Plus ${s.stars90Plus} must be in 2..18", s.stars90Plus in 2..18)
            s.posShares.forEach { (pos, share) ->
                assertTrue("S${s.season}: $pos share ${"%.2f".format(share)}% must be in 14..26%", share in 14.0..26.0)
            }
            assertTrue("S${s.season}: avgTeamPpg ${"%.2f".format(s.avgTeamPpg)} must be in 92..118", s.avgTeamPpg in 92.0..118.0)
            assertTrue("S${s.season}: avgCapUsagePct ${"%.2f".format(s.avgCapUsagePct)}% must be in 75..118%", s.avgCapUsagePct in 75.0..118.0)
        }

        val ovrDrift = abs(result.telemetry.last().avgOvr - result.telemetry.first().avgOvr)
        assertTrue("10-season avg OVR drift ${"%.2f".format(ovrDrift)} must be <= 3.0", ovrDrift <= 3.0)
    }

    @Test
    fun testDeterministicReplayWithFixedSeed() {
        val runA = runHeadlessSeasons(seasons = 1, seed = 42L, printReport = false)
        val runB = runHeadlessSeasons(seasons = 1, seed = 42L, printReport = false)

        assertEquals(runA.telemetry, runB.telemetry)
        assertEquals(runA.finalStandings, runB.finalStandings)
        assertEquals(runA.finalPlayers, runB.finalPlayers)
    }
}
