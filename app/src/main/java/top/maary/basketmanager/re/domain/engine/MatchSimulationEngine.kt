package top.maary.basketmanager.re.domain.engine

import top.maary.basketmanager.re.domain.model.*
import kotlin.random.Random

data class MatchSimulationResult(
    val match: Match,
    val playerResults: List<MatchResult>,
    val updatedPlayers: List<Player>,
    val mvpPlayer: Player?,
    val generatedNews: List<NewsItem>
)

object MatchSimulationEngine {

    fun simulateMatch(
        match: Match,
        localTeam: Team,
        visitorTeam: Team,
        localPlayers: List<Player>,
        visitorPlayers: List<Player>,
        localTactic: Tactic,
        visitorTactic: Tactic,
        isPlayoffs: Boolean = false,
        userTeamId: Long = 0,
        random: Random = Random.Default
    ): MatchSimulationResult {
        val localStarters = getPlayersByIds(localPlayers, localTactic.starterIds)
        val localReserves = getPlayersByIds(localPlayers, localTactic.reserveIds)
        val visitorStarters = getPlayersByIds(visitorPlayers, visitorTactic.starterIds)
        val visitorReserves = getPlayersByIds(visitorPlayers, visitorTactic.reserveIds)

        val localRotation = (localStarters + localReserves).distinctBy { it.id }
        val visitorRotation = (visitorStarters + visitorReserves).distinctBy { it.id }

        val boxScores = mutableMapOf<Long, MatchResultBuilder>()
        localRotation.forEach { p ->
            boxScores[p.id] = MatchResultBuilder(
                matchId = match.id,
                gameId = match.gameId,
                playerId = p.id,
                playerName = p.name,
                teamId = localTeam.id,
                matchday = match.matchday
            )
        }
        visitorRotation.forEach { p ->
            boxScores[p.id] = MatchResultBuilder(
                matchId = match.id,
                gameId = match.gameId,
                playerId = p.id,
                playerName = p.name,
                teamId = visitorTeam.id,
                matchday = match.matchday
            )
        }

        assignMinutes(localTactic, localRotation, boxScores, random)
        assignMinutes(visitorTactic, visitorRotation, boxScores, random)

        val localSlotPositions = buildSlotPositionMap(localTactic)
        val visitorSlotPositions = buildSlotPositionMap(visitorTactic)
        val localStarterIds = localStarters.map { it.id }.toSet()

        var localBaseMod = if (isPlayoffs) 2 else 1
        var visitorBaseMod = 0

        var localAllSum = 0.0
        var localAgeSum = 0.0
        localRotation.forEach { p ->
            val slotPos = localSlotPositions[p.id] ?: p.positionFirst
            val posSkill = p.calculateAverageSkill(slotPos, attack = true, defense = true)
            if (posSkill >= 90.0) localBaseMod++
            localAllSum += posSkill * if (p.id in localStarterIds) 2 else 1
            localAgeSum += p.age
        }
        val localAllAvg = if (localRotation.isNotEmpty()) localAllSum / localRotation.size else 0.0
        val localAgeAvg = if (localRotation.isNotEmpty()) localAgeSum / localRotation.size else 25.0

        val visitorStarterIds = visitorStarters.map { it.id }.toSet()
        var visitorAllSum = 0.0
        var visitorAgeSum = 0.0
        visitorRotation.forEach { p ->
            val slotPos = visitorSlotPositions[p.id] ?: p.positionFirst
            val posSkill = p.calculateAverageSkill(slotPos, attack = true, defense = true)
            if (posSkill >= 90.0) visitorBaseMod++
            visitorAllSum += posSkill * if (p.id in visitorStarterIds) 2 else 1
            visitorAgeSum += p.age
        }
        val visitorAllAvg = if (visitorRotation.isNotEmpty()) visitorAllSum / visitorRotation.size else 0.0
        val visitorAgeAvg = if (visitorRotation.isNotEmpty()) visitorAgeSum / visitorRotation.size else 25.0

        val bonoAverageAge = if (!isPlayoffs) ((localAgeAvg - visitorAgeAvg) / 2.0).toInt() else 0
        val bonoAverageAll = ((localAllAvg - visitorAllAvg) / 2.0).toInt()
        val strengthDiffAbs = kotlin.math.abs(localAllAvg - visitorAllAvg).toInt()

        val localSynergy = LineupSynergyEngine.evaluate(localStarters, localSlotPositions, localTactic)
        val visitorSynergy = LineupSynergyEngine.evaluate(visitorStarters, visitorSlotPositions, visitorTactic)

        val localModAttack = mutableMapOf<Long, Int>()
        val localModDefense = mutableMapOf<Long, Int>()
        val visitorModAttack = mutableMapOf<Long, Int>()
        val visitorModDefense = mutableMapOf<Long, Int>()

        localRotation.forEach { p ->
            var bonus = 0
            if (p.id == localTactic.starOnePlayerId) bonus += 3
            else if (p.id == localTactic.starTwoPlayerId) bonus += 2
            else if (p.id == localTactic.starThreePlayerId) bonus += 1

            val slotPos = localSlotPositions[p.id] ?: p.positionFirst
            val penalty = p.getPenalty(slotPos)
            val isStarter = p.id in localStarterIds
            val attAllBonus = if (isStarter) bonoAverageAll else 0
            val liabilityDrag = if (isStarter && p.id !in localSynergy.liabilityPlayerIds) {
                localSynergy.otherTeammatesAttackPenalty
            } else 0

            localModAttack[p.id] = localTactic.gameType + localBaseMod + penalty + bonus + bonoAverageAge + attAllBonus + localSynergy.teamAttackMod + liabilityDrag
            localModDefense[p.id] = (-localTactic.gameType) + localBaseMod + penalty + bonus + bonoAverageAge + bonoAverageAll + localSynergy.teamDefenseMod
        }

        visitorRotation.forEach { p ->
            var bonus = 0
            if (p.id == visitorTactic.starOnePlayerId) bonus += 3
            else if (p.id == visitorTactic.starTwoPlayerId) bonus += 2
            else if (p.id == visitorTactic.starThreePlayerId) bonus += 1

            val slotPos = visitorSlotPositions[p.id] ?: p.positionFirst
            val penalty = p.getPenalty(slotPos)
            val isStarter = p.id in visitorStarterIds
            val liabilityDrag = if (isStarter && p.id !in visitorSynergy.liabilityPlayerIds) {
                visitorSynergy.otherTeammatesAttackPenalty
            } else 0

            visitorModAttack[p.id] = visitorTactic.gameType + visitorBaseMod + penalty + bonus + visitorSynergy.teamAttackMod + liabilityDrag
            visitorModDefense[p.id] = (-visitorTactic.gameType) + visitorBaseMod + penalty + bonus + visitorSynergy.teamDefenseMod
        }

        val injuryMap = mutableMapOf<Long, Int>()
        val preMatchInjuryMap = (localPlayers + visitorPlayers).associate { it.id to it.stateInjury }
        localPlayers.forEach { injuryMap[it.id] = it.stateInjury }
        visitorPlayers.forEach { injuryMap[it.id] = it.stateInjury }

        val ruleteEngine = RuleteEngine(
            localTeam = localTeam,
            visitorTeam = visitorTeam,
            localTitulars = localStarters,
            localReserves = localReserves,
            visitorTitulars = visitorStarters,
            visitorReserves = visitorReserves,
            localTactic = localTactic,
            visitorTactic = visitorTactic,
            localAttackMods = localModAttack,
            localDefenseMods = localModDefense,
            visitorAttackMods = visitorModAttack,
            visitorDefenseMods = visitorModDefense,
            boxScores = boxScores,
            localSlotPositions = localSlotPositions,
            visitorSlotPositions = visitorSlotPositions,
            injuryMap = injuryMap,
            random = random
        )

        val localCanInjure = localPlayers.count { it.stateInjury == 0 } > 12
        val visitorCanInjure = visitorPlayers.count { it.stateInjury == 0 } > 12

        // Authentic NBA Pace: ~190 total possessions (~95 possessions per team)
        val regulationPossessions = 190
        var possessions = regulationPossessions
        var isOvertime = false
        var otPeriods = 0
        var regLocalPts = 0
        var regVisitorPts = 0
        var regulationCaptured = false

        fun getTeamPoints(isLocal: Boolean): Int {
            val tId = if (isLocal) localTeam.id else visitorTeam.id
            return boxScores.values.filter { it.teamId == tId }.sumOf { it.calculatePoints() }
        }

        var posIdx = 0
        while (posIdx < possessions) {
            val isLocalAttack = (posIdx % 2 == 1)
            val attackTeam = if (isLocalAttack) localTeam else visitorTeam
            val defenseTeam = if (isLocalAttack) visitorTeam else localTeam
            val attackTactic = if (isLocalAttack) localTactic else visitorTactic
            val defenseTactic = if (isLocalAttack) visitorTactic else localTactic
            val attackMods = if (isLocalAttack) localModAttack else visitorModAttack
            val defenseMods = if (isLocalAttack) visitorModDefense else localModDefense
            val reverseAttackMods = if (isLocalAttack) visitorModAttack else localModAttack
            val reverseDefenseMods = if (isLocalAttack) localModDefense else visitorModDefense
            val canInjure = if (isLocalAttack) localCanInjure else visitorCanInjure
            val canInjureDefense = if (isLocalAttack) visitorCanInjure else localCanInjure

            val attackSynergy = if (isLocalAttack) localSynergy else visitorSynergy
            val defenseSynergy = if (isLocalAttack) visitorSynergy else localSynergy

            playSinglePossessionAuthentic(
                attackTeam = attackTeam,
                defenseTeam = defenseTeam,
                attackTactic = attackTactic,
                defenseTactic = defenseTactic,
                attackMods = attackMods,
                defenseMods = defenseMods,
                reverseAttackMods = reverseAttackMods,
                reverseDefenseMods = reverseDefenseMods,
                attackSynergy = attackSynergy,
                defenseSynergy = defenseSynergy,
                canInjure = canInjure,
                canInjureDefense = canInjureDefense,
                strengthDiffAbs = strengthDiffAbs,
                rulete = ruleteEngine,
                boxScores = boxScores,
                injuryMap = injuryMap,
                recursionDepth = 0,
                random = random
            )

            if (!regulationCaptured && posIdx == regulationPossessions - 1) {
                regLocalPts = getTeamPoints(isLocal = true)
                regVisitorPts = getTeamPoints(isLocal = false)
                regulationCaptured = true
            }

            if (posIdx == possessions - 1) {
                val lPts = getTeamPoints(isLocal = true)
                val vPts = getTeamPoints(isLocal = false)
                if (lPts == vPts && otPeriods < 10) {
                    possessions += 8
                    isOvertime = true
                    otPeriods++
                }
            }
            posIdx++
        }

        var localTotalPts = getTeamPoints(isLocal = true)
        var visitorTotalPts = getTeamPoints(isLocal = false)

        if (localTotalPts == visitorTotalPts) {
            val randomScorer = localRotation.randomOrNull(random)
            if (randomScorer != null) {
                boxScores[randomScorer.id]?.shotsFreeOk = (boxScores[randomScorer.id]?.shotsFreeOk ?: 0) + 1
                localTotalPts = getTeamPoints(isLocal = true)
                visitorTotalPts = getTeamPoints(isLocal = false)
            }
        }

        if (!isOvertime || !regulationCaptured) {
            regLocalPts = localTotalPts
            regVisitorPts = visitorTotalPts
        }

        val lOt = (localTotalPts - regLocalPts).coerceAtLeast(0)
        val vOt = (visitorTotalPts - regVisitorPts).coerceAtLeast(0)

        if (otPeriods > 0) {
            addOvertimeMinutes(localStarters, localRotation, otPeriods, boxScores)
            addOvertimeMinutes(visitorStarters, visitorRotation, otPeriods, boxScores)
        }

        val (lQ1, lQ2, lQ3, lQ4) = distributeRegulationQuarters(regLocalPts, random)
        val (vQ1, vQ2, vQ3, vQ4) = distributeRegulationQuarters(regVisitorPts, random)

        val updatedMatch = match.copy(
            name = "$visitorTotalPts ${visitorTeam.name} @ $localTotalPts ${localTeam.name}",
            localScore = localTotalPts,
            visitorScore = visitorTotalPts,
            localQuarter1 = lQ1,
            localQuarter2 = lQ2,
            localQuarter3 = lQ3,
            localQuarter4 = lQ4,
            localOt = lOt,
            visitorQuarter1 = vQ1,
            visitorQuarter2 = vQ2,
            visitorQuarter3 = vQ3,
            visitorQuarter4 = vQ4,
            visitorOt = vOt,
            isPlayed = true
        )

        val updatedPlayers = mutableListOf<Player>()
        val winnerTeamId = if (localTotalPts > visitorTotalPts) localTeam.id else visitorTeam.id

        fun updateTeamPostMatch(teamPlayers: List<Player>, tactic: Tactic, isWinner: Boolean, paceEnergyDrainDelta: Int) {
            val benchImp = tactic.benchImportance
            val formBonus = if (isWinner) 2 else -2
            teamPlayers.forEach { p ->
                val isStarter = tactic.starterIds.contains(p.id)
                val isReserve = tactic.reserveIds.contains(p.id)

                val newForm: Int
                val newEnergy: Int
                val rawInj = injuryMap[p.id] ?: p.stateInjury
                val newInjury = if (rawInj == -1) 0 else rawInj

                when {
                    isStarter -> {
                        newForm = (p.stateForm + random.nextInt(6 - benchImp, 12 - benchImp) + formBonus).coerceIn(30, 99)
                        newEnergy = (p.stateEnergy - random.nextInt(7 - benchImp, 13 - benchImp) - paceEnergyDrainDelta).coerceIn(10, 99)
                    }
                    isReserve -> {
                        newForm = (p.stateForm + random.nextInt(benchImp - 4, benchImp + 1) + formBonus).coerceIn(30, 99)
                        newEnergy = (p.stateEnergy - random.nextInt(benchImp - 1, benchImp + 4)).coerceIn(20, 99)
                    }
                    else -> {
                        newForm = (p.stateForm - random.nextInt(0, 4)).coerceIn(30, 99)
                        newEnergy = (p.stateEnergy + random.nextInt(2, 6)).coerceIn(20, 99)
                    }
                }
                updatedPlayers.add(p.copy(stateForm = newForm, stateEnergy = newEnergy, stateInjury = newInjury))
            }
        }

        updateTeamPostMatch(localPlayers, localTactic, localTotalPts > visitorTotalPts, localSynergy.paceEnergyDrainDelta)
        updateTeamPostMatch(visitorPlayers, visitorTactic, visitorTotalPts > localTotalPts, visitorSynergy.paceEnergyDrainDelta)

        val finalBoxScores = boxScores.values.map { it.build() }
        val allSimulatedPlayers = (localRotation + visitorRotation).distinctBy { it.id }
        val winningBoxScores = finalBoxScores.filter { it.teamId == winnerTeamId }
        val bestPerResult = winningBoxScores.filter { it.minutesPlayed >= 24 }.maxByOrNull { it.per }
            ?: winningBoxScores.maxByOrNull { it.per }
            ?: finalBoxScores.maxByOrNull { it.per }
        val mvpPlayer = allSimulatedPlayers.find { it.id == bestPerResult?.playerId }

        val newsItems = mutableListOf<NewsItem>()

        // 1. Post-Match News for User Team / Playoffs (Full BM15 Category Alignment)
        if (localTeam.id == userTeamId || visitorTeam.id == userTeamId || isPlayoffs) {
            val isUserGame = (localTeam.id == userTeamId || visitorTeam.id == userTeamId)
            val userWon = (winnerTeamId == userTeamId)
            val type = if (isUserGame) {
                if (userWon) NewsType.WON else NewsType.LOST
            } else {
                NewsType.PLAYOFFS
            }
            val title = if (isPlayoffs) {
                if (userWon) "Playoffs Victory: ${updatedMatch.name}" else "Playoffs Defeat: ${updatedMatch.name}"
            } else {
                if (userWon) "Victory: ${updatedMatch.name}" else "Defeat: ${updatedMatch.name}"
            }

            val topPtsBs = finalBoxScores.maxByOrNull { it.points }
            val topRebBs = finalBoxScores.maxByOrNull { it.rebounds }
            val topAstBs = finalBoxScores.maxByOrNull { it.passesOk }
            val topStlBs = finalBoxScores.maxByOrNull { it.steals }
            val topBlkBs = finalBoxScores.maxByOrNull { it.blocks }

            fun getPlayerInfo(bs: MatchResult?): Pair<String, String> {
                if (bs == null) return Pair("N/A", "N/A")
                val p = allSimulatedPlayers.find { it.id == bs.playerId }
                val tName = if (localPlayers.any { it.id == bs.playerId }) localTeam.name else visitorTeam.name
                val pName = p?.shortName ?: bs.playerName
                return Pair(pName, tName)
            }

            val (mvpName, mvpTeam) = if (mvpPlayer != null) {
                val tName = if (localPlayers.any { it.id == mvpPlayer.id }) localTeam.name else visitorTeam.name
                Pair(mvpPlayer.shortName, tName)
            } else {
                Pair("N/A", "N/A")
            }

            val (ptsName, ptsTeam) = getPlayerInfo(topPtsBs)
            val (rebName, rebTeam) = getPlayerInfo(topRebBs)
            val (astName, astTeam) = getPlayerInfo(topAstBs)
            val (stlName, stlTeam) = getPlayerInfo(topStlBs)
            val (blkName, blkTeam) = getPlayerInfo(topBlkBs)

            val matchLine = updatedMatch.name
            val mvpLine = "MVP: $mvpName ($mvpTeam)  PER: ${String.format(java.util.Locale.US, "%.2f", bestPerResult?.per ?: 0.0)}"
            val ptsLine = "Points: $ptsName ($ptsTeam), ${topPtsBs?.points ?: 0}"
            val rebLine = "Rebounds: $rebName ($rebTeam), ${topRebBs?.rebounds ?: 0}"
            val astLine = "Assists: $astName ($astTeam), ${topAstBs?.passesOk ?: 0}"
            val stlLine = "Steals: $stlName ($stlTeam), ${topStlBs?.steals ?: 0}"
            val blkLine = "Blocks: $blkName ($blkTeam), ${topBlkBs?.blocks ?: 0}"

            val body = "$matchLine\n$mvpLine\n$ptsLine\n$rebLine\n$astLine\n$stlLine\n$blkLine"

            newsItems.add(
                NewsItem(
                    gameId = match.gameId,
                    matchday = match.matchday,
                    type = type,
                    title = title,
                    body = body,
                    team1Id = localTeam.id,
                    team2Id = visitorTeam.id,
                    playerId = mvpPlayer?.id
                )
            )
        }

        // 2. In-Season Outstanding Performance Milestones (League-Wide)
        finalBoxScores.forEach { bs ->
            val pObj = allSimulatedPlayers.find { it.id == bs.playerId } ?: return@forEach
            val pTeam = if (localPlayers.any { it.id == pObj.id }) localTeam else visitorTeam

            if (bs.points >= 10 && bs.rebounds >= 10 && bs.passesOk >= 10) {
                newsItems.add(
                    NewsItem(
                        gameId = match.gameId,
                        matchday = match.matchday,
                        type = NewsType.MVP,
                        title = "Triple Double!",
                        body = "${pObj.shortName} (${pTeam.name}) recorded a Triple-Double with ${bs.points} PTS, ${bs.rebounds} REB, and ${bs.passesOk} AST in ${updatedMatch.name}.",
                        team1Id = pTeam.id,
                        playerId = pObj.id
                    )
                )
            } else if (bs.points >= 50) {
                newsItems.add(
                    NewsItem(
                        gameId = match.gameId,
                        matchday = match.matchday,
                        type = NewsType.MVP,
                        title = "50+ Point Game!",
                        body = "${pObj.shortName} (${pTeam.name}) scored ${bs.points} points in ${updatedMatch.name}.",
                        team1Id = pTeam.id,
                        playerId = pObj.id
                    )
                )
            } else if (bs.per >= 48.0 && bs.minutesPlayed >= 22) {
                newsItems.add(
                    NewsItem(
                        gameId = match.gameId,
                        matchday = match.matchday,
                        type = NewsType.MVP,
                        title = "Awesome Game!",
                        body = "${pObj.shortName} (${pTeam.name}) had an awesome game with ${bs.points} PTS, ${bs.rebounds} REB, ${bs.passesOk} AST, ${bs.steals} STL, ${bs.blocks} BLK (PER ${String.format(java.util.Locale.US, "%.2f", bs.per)}) in ${bs.minutesPlayed} mins in ${updatedMatch.name}.",
                        team1Id = pTeam.id,
                        playerId = pObj.id
                    )
                )
            } else if (bs.rebounds >= 22) {
                newsItems.add(
                    NewsItem(
                        gameId = match.gameId,
                        matchday = match.matchday,
                        type = NewsType.MVP,
                        title = "Lot of Rebounds!",
                        body = "${pObj.shortName} (${pTeam.name}) grabbed ${bs.rebounds} rebounds in ${updatedMatch.name}.",
                        team1Id = pTeam.id,
                        playerId = pObj.id
                    )
                )
            } else if (bs.passesOk >= 18) {
                newsItems.add(
                    NewsItem(
                        gameId = match.gameId,
                        matchday = match.matchday,
                        type = NewsType.MVP,
                        title = "Lot of Assists!",
                        body = "${pObj.shortName} (${pTeam.name}) dished out ${bs.passesOk} assists in ${updatedMatch.name}.",
                        team1Id = pTeam.id,
                        playerId = pObj.id
                    )
                )
            }
        }

        // Only report if player was NOT injured before the match (initial stateInjury <= 0), and became injured during this match
        updatedPlayers.filter { it.teamId == userTeamId && it.stateInjury > 0 && (preMatchInjuryMap[it.id] ?: 0) <= 0 }.forEach { injP ->
            newsItems.add(
                NewsItem(
                    gameId = match.gameId,
                    matchday = match.matchday,
                    type = NewsType.INJURED,
                    title = "Injury: ${injP.shortName}",
                    body = "${injP.name} suffered an injury and will miss ${injP.stateInjury} days.",
                    team1Id = injP.teamId,
                    playerId = injP.id
                )
            )
        }

        return MatchSimulationResult(
            match = updatedMatch,
            playerResults = finalBoxScores,
            updatedPlayers = updatedPlayers,
            mvpPlayer = mvpPlayer,
            generatedNews = newsItems
        )
    }

    private fun buildSlotPositionMap(tactic: Tactic): Map<Long, Position> {
        val map = mutableMapOf<Long, Position>()
        tactic.starterPgId?.let { map[it] = Position.POINT_GUARD }
        tactic.starterSgId?.let { map[it] = Position.SHOOTING_GUARD }
        tactic.starterSfId?.let { map[it] = Position.SMALL_FORWARD }
        tactic.starterPfId?.let { map[it] = Position.POWER_FORWARD }
        tactic.starterCId?.let { map[it] = Position.CENTER }
        tactic.reservePgId?.let { map[it] = Position.POINT_GUARD }
        tactic.reserveSgId?.let { map[it] = Position.SHOOTING_GUARD }
        tactic.reserveSfId?.let { map[it] = Position.SMALL_FORWARD }
        tactic.reservePfId?.let { map[it] = Position.POWER_FORWARD }
        tactic.reserveCId?.let { map[it] = Position.CENTER }
        return map
    }

    private fun playSinglePossessionAuthentic(
        attackTeam: Team,
        defenseTeam: Team,
        attackTactic: Tactic,
        defenseTactic: Tactic,
        attackMods: Map<Long, Int>,
        defenseMods: Map<Long, Int>,
        reverseAttackMods: Map<Long, Int>,
        reverseDefenseMods: Map<Long, Int>,
        attackSynergy: LineupSynergyReport,
        defenseSynergy: LineupSynergyReport,
        canInjure: Boolean,
        canInjureDefense: Boolean,
        strengthDiffAbs: Int,
        rulete: RuleteEngine,
        boxScores: MutableMap<Long, MatchResultBuilder>,
        injuryMap: MutableMap<Long, Int>,
        recursionDepth: Int = 0,
        random: Random = Random.Default
    ) {
        // 1. Injury roll (only if healthy players > 12)
        if (canInjure && skillAttempt(3, random)) {
            val injuredCandidate = rulete.getRulete(0, attackTeam.id)
            if (injuredCandidate != null) {
                val defMod = defenseMods[injuredCandidate.id] ?: 0
                val check = (injuredCandidate.stateEnergy * (injuredCandidate.skillPhysique + defMod)) / 100
                if (!accomplishedAction(check, 1.0f, random)) {
                    val currentInj = injuryMap[injuredCandidate.id] ?: 0
                    if (currentInj == 0) {
                        injuryMap[injuredCandidate.id] = -1 // Minor knock; a second knock triggers a multi-day injury and exits the match
                    } else if (currentInj == -1) {
                        val damageType = random.nextInt(100)
                        val days = when {
                            damageType <= 85 -> random.nextInt(2, 6)
                            damageType <= 98 -> random.nextInt(7, 21)
                            else -> random.nextInt(22, 60)
                        }
                        injuryMap[injuredCandidate.id] = days
                    }
                }
            }
        }

        // 2. Steal attempt (14% base + POA defense delta)
        if (skillAttempt((14 + defenseSynergy.stealChanceDelta).coerceIn(8, 20), random)) {
            val stealer = rulete.getRulete(3, defenseTeam.id)
            if (stealer != null && accomplishedAction(stealer.skillSteal + (defenseMods[stealer.id] ?: 0), 0.5f, random)) {
                val ballHandler = rulete.getRulete(5, attackTeam.id)
                boxScores[stealer.id]?.steals = (boxScores[stealer.id]?.steals ?: 0) + 1
                if (ballHandler != null) {
                    boxScores[ballHandler.id]?.passesKo = (boxScores[ballHandler.id]?.passesKo ?: 0) + 1
                }
                return
            }
        }

        // 3. Turnover / Bad pass (16% base + playmaking delta)
        if (skillAttempt((16 + attackSynergy.turnoverChanceDelta).coerceIn(10, 22), random)) {
            val passer = rulete.getRulete(5, attackTeam.id)
            if (passer != null && !accomplishedAction(passer.skillPass + (attackMods[passer.id] ?: 0), 0.6f, random)) {
                boxScores[passer.id]?.passesKo = (boxScores[passer.id]?.passesKo ?: 0) + 1
                return
            }
        }

        // 4. Assist / Playmaking check (34% base + playmaking delta, dynamic pass-skill bonus)
        var assistanceModifier = 0
        if (skillAttempt((34 + attackSynergy.assistChanceDelta).coerceIn(22, 44), random)) {
            val passer = rulete.getRulete(5, attackTeam.id)
            if (passer != null && accomplishedAction(passer.skillPass + (attackMods[passer.id] ?: 0), 1.0f, random)) {
                assistanceModifier = LineupSynergyEngine.dynamicAssistBonusPercent(passer.skillPass)
                boxScores[passer.id]?.passesOk = (boxScores[passer.id]?.passesOk ?: 0) + 1
            }
        }

        // 5. Shot Selection & Execution
        val shotType: Int // 1 = Interior, 2 = Exterior 2PT, 3 = Exterior 3PT
        val shotModifier: Float
        val attemptBlock: Int
        val shooter: Player?
        var shotValue = 0

        if (skillAttempt(attackTactic.shotInteriorPercent, random)) {
            shotModifier = 0.68f
            shotType = 1
            attemptBlock = (11 + defenseSynergy.blockChanceDelta).coerceIn(6, 16)
            shooter = rulete.getRulete(6, attackTeam.id)
            if (shooter != null) {
                shotValue = shooter.skillShotInterior + (attackMods[shooter.id] ?: 0) +
                    attackSynergy.interiorAttackBonus + defenseSynergy.opponentInteriorPenalty
            }
        } else {
            if (skillAttempt(attackTactic.shotTriplePercent, random)) {
                shotModifier = 0.48f
                shotType = 3
            } else {
                shotModifier = 0.58f
                shotType = 2
            }
            attemptBlock = (9 + defenseSynergy.blockChanceDelta).coerceIn(5, 14)
            shooter = rulete.getRulete(7, attackTeam.id)
            if (shooter != null) {
                shotValue = shooter.skillShotExterior + (attackMods[shooter.id] ?: 0) +
                    attackSynergy.exteriorAttackBonus + defenseSynergy.opponentExteriorPenalty
            }
        }

        if (shooter == null) return

        var effectiveShotValue = shotValue + ((shotValue * assistanceModifier) / 100)
        var isFoul = false
        var shotsFree = 0

        val opponentBlocker = rulete.getRulete(2, defenseTeam.id)
        if (skillAttempt(attemptBlock, random) && opponentBlocker != null &&
            opponentBlocker.skillBlock + (defenseMods[opponentBlocker.id] ?: 0) + getRandomGauss(random) > getRandomGauss(random) + effectiveShotValue) {
            boxScores[opponentBlocker.id]?.blocks = (boxScores[opponentBlocker.id]?.blocks ?: 0) + 1
            return
        }

        if (skillAttempt(15, random) && opponentBlocker != null &&
            getRandomGauss(random) + effectiveShotValue > opponentBlocker.skillBlock + (defenseMods[opponentBlocker.id] ?: 0) + getRandomGauss(random)) {
            boxScores[opponentBlocker.id]?.fouls = (boxScores[opponentBlocker.id]?.fouls ?: 0) + 1
            isFoul = true
            effectiveShotValue -= 10
        }

        if (accomplishedAction(effectiveShotValue, shotModifier, random)) {
            when (shotType) {
                1 -> boxScores[shooter.id]?.shotsInteriorOk = (boxScores[shooter.id]?.shotsInteriorOk ?: 0) + 1
                2 -> boxScores[shooter.id]?.shotsExteriorDoubleOk = (boxScores[shooter.id]?.shotsExteriorDoubleOk ?: 0) + 1
                else -> boxScores[shooter.id]?.shotsExteriorTripleOk = (boxScores[shooter.id]?.shotsExteriorTripleOk ?: 0) + 1
            }

            if (isFoul) {
                shotsFree = 1
            }
        } else {
            when (shotType) {
                1 -> boxScores[shooter.id]?.shotsInteriorKo = (boxScores[shooter.id]?.shotsInteriorKo ?: 0) + 1
                2 -> boxScores[shooter.id]?.shotsExteriorDoubleKo = (boxScores[shooter.id]?.shotsExteriorDoubleKo ?: 0) + 1
                else -> boxScores[shooter.id]?.shotsExteriorTripleKo = (boxScores[shooter.id]?.shotsExteriorTripleKo ?: 0) + 1
            }
            if (isFoul) {
                shotsFree = if (shotType == 3) 3 else 2
            } else if (skillAttempt(76, random)) {
                val attRebounder = rulete.getRulete(4, attackTeam.id)
                val defRebounder = rulete.getRulete(4, defenseTeam.id)
                val attackGrabbed = attRebounder != null && defRebounder != null &&
                    attRebounder.skillRebound + (attackMods[attRebounder.id] ?: 0) + attackSynergy.reboundEdgeBonus + getRandomGauss(random) >
                    defRebounder.skillRebound + (defenseMods[defRebounder.id] ?: 0) + defenseSynergy.reboundEdgeBonus + getRandomGauss(random)
                if (attackGrabbed) {
                    boxScores[attRebounder!!.id]?.rebounds = (boxScores[attRebounder.id]?.rebounds ?: 0) + 1
                } else if (defRebounder != null) {
                    boxScores[defRebounder.id]?.rebounds = (boxScores[defRebounder.id]?.rebounds ?: 0) + 1
                }

                // Authentic BM15 loseManyPoints second-chance possession when trailing team grabs rebound
                if (recursionDepth < 2) {
                    val reboundIsAttack = attackGrabbed
                    val reboundTeamId = if (reboundIsAttack) attackTeam.id else defenseTeam.id
                    val otherTeamId = if (reboundIsAttack) defenseTeam.id else attackTeam.id
                    val reboundTeamPts = boxScores.values.filter { it.teamId == reboundTeamId }.sumOf { it.calculatePoints() }
                    val otherTeamPts = boxScores.values.filter { it.teamId == otherTeamId }.sumOf { it.calculatePoints() }
                    if (reboundTeamPts + strengthDiffAbs + 2 < otherTeamPts) {
                        if (reboundIsAttack) {
                            playSinglePossessionAuthentic(
                                attackTeam = attackTeam,
                                defenseTeam = defenseTeam,
                                attackTactic = attackTactic,
                                defenseTactic = defenseTactic,
                                attackMods = attackMods,
                                defenseMods = defenseMods,
                                reverseAttackMods = reverseAttackMods,
                                reverseDefenseMods = reverseDefenseMods,
                                attackSynergy = attackSynergy,
                                defenseSynergy = defenseSynergy,
                                canInjure = canInjure,
                                canInjureDefense = canInjureDefense,
                                strengthDiffAbs = strengthDiffAbs,
                                rulete = rulete,
                                boxScores = boxScores,
                                injuryMap = injuryMap,
                                recursionDepth = recursionDepth + 1,
                                random = random
                            )
                        } else {
                            playSinglePossessionAuthentic(
                                attackTeam = defenseTeam,
                                defenseTeam = attackTeam,
                                attackTactic = defenseTactic,
                                defenseTactic = attackTactic,
                                attackMods = reverseAttackMods,
                                defenseMods = reverseDefenseMods,
                                reverseAttackMods = attackMods,
                                reverseDefenseMods = defenseMods,
                                attackSynergy = defenseSynergy,
                                defenseSynergy = attackSynergy,
                                canInjure = canInjureDefense,
                                canInjureDefense = canInjure,
                                strengthDiffAbs = strengthDiffAbs,
                                rulete = rulete,
                                boxScores = boxScores,
                                injuryMap = injuryMap,
                                recursionDepth = recursionDepth + 1,
                                random = random
                            )
                        }
                    }
                }
            }
        }

        for (i in 0 until shotsFree) {
            val ftSkill = shooter.skillShotFree + (attackMods[shooter.id] ?: 0)
            if (accomplishedAction(ftSkill, 1.0f, random)) {
                boxScores[shooter.id]?.shotsFreeOk = (boxScores[shooter.id]?.shotsFreeOk ?: 0) + 1
            } else {
                boxScores[shooter.id]?.shotsFreeKo = (boxScores[shooter.id]?.shotsFreeKo ?: 0) + 1
            }
        }
    }

    private fun assignMinutes(
        tactic: Tactic,
        rotation: List<Player>,
        boxScores: MutableMap<Long, MatchResultBuilder>,
        random: Random
    ) {
        val benchImportance = tactic.benchImportance.coerceIn(1, 5)
        val minLow = (benchImportance - 1) * 4
        val minHigh = benchImportance * 4

        val slotPairs = listOf(
            tactic.starterPgId to tactic.reservePgId,
            tactic.starterSgId to tactic.reserveSgId,
            tactic.starterSfId to tactic.reserveSfId,
            tactic.starterPfId to tactic.reservePfId,
            tactic.starterCId to tactic.reserveCId
        )

        slotPairs.forEach { (starterId, reserveId) ->
            val hasStarter = starterId != null && boxScores.containsKey(starterId)
            val hasReserve = reserveId != null && reserveId != starterId && boxScores.containsKey(reserveId)
            when {
                hasStarter && hasReserve -> {
                    val reserveMin = (benchImportance + random.nextInt(minLow, minHigh + 1)).coerceIn(4, 24)
                    val starterMin = 48 - reserveMin
                    boxScores[reserveId!!]?.minutesPlayed = reserveMin
                    boxScores[starterId!!]?.minutesPlayed = starterMin
                }
                hasStarter -> {
                    boxScores[starterId!!]?.minutesPlayed = 48
                }
                hasReserve -> {
                    boxScores[reserveId!!]?.minutesPlayed = 48
                }
            }
        }

        if (rotation.isNotEmpty()) {
            var total = rotation.sumOf { boxScores[it.id]?.minutesPlayed ?: 0 }
            var idx = 0
            while (total < 240) {
                val b = boxScores[rotation[idx % rotation.size].id]
                if (b != null) {
                    b.minutesPlayed += 1
                    total++
                }
                idx++
            }
            idx = 0
            while (total > 240) {
                val b = boxScores[rotation[idx % rotation.size].id]
                if (b != null && b.minutesPlayed > 1) {
                    b.minutesPlayed -= 1
                    total--
                }
                idx++
            }
        }
    }

    private fun addOvertimeMinutes(
        starters: List<Player>,
        rotation: List<Player>,
        otPeriods: Int,
        boxScores: MutableMap<Long, MatchResultBuilder>
    ) {
        if (otPeriods <= 0) return
        val targets = starters.ifEmpty { rotation }
        if (targets.isEmpty()) return
        val totalOtMinutes = 25 * otPeriods
        val perPlayer = totalOtMinutes / targets.size
        var remainder = totalOtMinutes % targets.size
        targets.forEach { p ->
            val extra = perPlayer + if (remainder > 0) { remainder--; 1 } else 0
            boxScores[p.id]?.let { it.minutesPlayed += extra }
        }
    }

    private fun distributeRegulationQuarters(regPts: Int, random: Random): List<Int> {
        val distributions = listOf(
            listOf(21, 24, 29),
            listOf(17, 24, 28),
            listOf(22, 26, 33)
        )
        val selected = distributions.random(random).shuffled(random)
        val p1 = (regPts * selected[0]) / 100
        val p2 = (regPts * selected[1]) / 100
        val p3 = (regPts * selected[2]) / 100
        val p4 = regPts - p1 - p2 - p3
        return listOf(p1, p2, p3, p4)
    }

    private fun skillAttempt(percent: Int, random: Random): Boolean {
        val roll = random.nextInt(0, 101)
        return roll <= percent
    }

    private fun accomplishedAction(skillValue: Int, multiplier: Float, random: Random): Boolean {
        val roll = random.nextInt(0, 101)
        if (roll == 0) return true
        if (roll == 100) return false
        return roll.toFloat() <= (skillValue.toFloat() * multiplier)
    }

    private fun getRandomGauss(random: Random): Int {
        val r1 = random.nextInt(100)
        val r2 = random.nextInt(100)
        val r3 = random.nextInt(100)
        return listOf(r1, r2, r3).sorted()[1]
    }

    private fun getPlayersByIds(players: List<Player>, ids: List<Long>): List<Player> {
        return ids.mapNotNull { id -> players.find { it.id == id } }
    }
}
