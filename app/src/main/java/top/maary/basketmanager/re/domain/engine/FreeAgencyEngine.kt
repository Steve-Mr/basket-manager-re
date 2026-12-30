package top.maary.basketmanager.re.domain.engine

import top.maary.basketmanager.re.domain.model.NewsItem
import top.maary.basketmanager.re.domain.model.NewsType
import top.maary.basketmanager.re.domain.model.OfferStatus
import top.maary.basketmanager.re.domain.model.PendingOffer
import top.maary.basketmanager.re.domain.model.Player
import top.maary.basketmanager.re.domain.model.PlayerStatus
import top.maary.basketmanager.re.domain.model.Position
import top.maary.basketmanager.re.domain.model.Team
import kotlin.random.Random

data class OfferResolutionOutcome(
    val acceptedOffers: List<PendingOffer>,
    val rejectedOffers: List<PendingOffer>,
    val generatedNews: List<NewsItem>
)

data class InstantFaNegotiationResult(
    val userOffer: PendingOffer,
    val acceptedOffers: List<PendingOffer>,
    val rejectedOffers: List<PendingOffer>,
    val winningOffer: PendingOffer?,
    val signedPlayer: Player?,
    val generatedNews: List<NewsItem>,
    val feedbackMessage: String,
    val acceptedByUser: Boolean
)

object FreeAgencyEngine {

    const val MIN_SALARY_EXCEPTION = 1_000_000
    const val REJECTION_COOLDOWN_DAYS = 5
    const val MIN_CPU_ROSTER_FLOOR = 13
    const val EMERGENCY_PLAYER_SALARY = 500_000

    fun calculateExpectedSalary(player: Player): Int {
        return ContractEngine.calculateMarketDemandSalary(player, isHomeTeamRenewal = false).second
    }

    fun calculateCompetitiveOfferScore(
        salary: Int,
        teamSalaryCap: Int,
        years: Int = 1,
        isRenewal: Boolean = false,
        playerLoyalty: Int = 3,
        player: Player? = null
    ): Double {
        val capMillions = teamSalaryCap / 1_000_000
        val capFactor = 1.0 + (capMillions - 70).toDouble() / 100.0
        val loyaltyFactor = if (isRenewal) 1.0 + ((playerLoyalty - 3) * 0.02) else 1.0
        val termFactor = if (player != null) {
            ContractEngine.calculateCompetitiveTermMultiplier(player, years)
        } else {
            1.0
        }
        return salary.toDouble() * capFactor * loyaltyFactor * termFactor
    }

    fun calculateResolveMatchday(
        currentMatchday: Int,
        isRenewal: Boolean,
        delayDays: Int? = null,
        random: Random = Random.Default
    ): Int {
        return when {
            isRenewal -> (currentMatchday + 1).coerceAtMost(229)
            currentMatchday >= 233 -> 234
            else -> {
                val delay = (delayDays ?: random.nextInt(1, 4)).coerceIn(1, 3)
                (currentMatchday + delay).coerceAtMost(234)
            }
        }
    }

    fun isOnRejectionCooldown(
        offers: List<PendingOffer>,
        teamId: Long,
        playerId: Long,
        currentMatchday: Int,
        cooldownDays: Int = REJECTION_COOLDOWN_DAYS
    ): Boolean {
        return offers.any { o ->
            o.teamId == teamId &&
                o.playerId == playerId &&
                o.status == OfferStatus.REJECTED &&
                currentMatchday >= o.resolveMatchday &&
                (currentMatchday - o.resolveMatchday) < cooldownDays
        }
    }

    fun cooldownUntilMatchday(
        offers: List<PendingOffer>,
        teamId: Long,
        playerId: Long,
        currentMatchday: Int,
        cooldownDays: Int = REJECTION_COOLDOWN_DAYS
    ): Int? {
        return offers
            .filter { o ->
                o.teamId == teamId &&
                    o.playerId == playerId &&
                    o.status == OfferStatus.REJECTED &&
                    currentMatchday >= o.resolveMatchday &&
                    (currentMatchday - o.resolveMatchday) < cooldownDays
            }
            .maxOfOrNull { it.resolveMatchday + cooldownDays }
    }

    fun hasActivePendingOffer(
        offers: List<PendingOffer>,
        teamId: Long,
        playerId: Long
    ): Boolean {
        return offers.any { o ->
            o.teamId == teamId && o.playerId == playerId && o.status == OfferStatus.PENDING
        }
    }

    fun generateCpuCompetingOffers(
        gameId: Long,
        player: Player,
        resolveMatchday: Int,
        currentMatchday: Int,
        teams: List<Team>,
        rostersByTeamId: Map<Long, List<Player>>,
        existingOffers: List<PendingOffer>,
        excludeTeamId: Long,
        random: Random = Random.Default
    ): List<PendingOffer> {
        if (player.overallRating < 72 || player.teamId != null) return emptyList()
        val expectedSalary = calculateExpectedSalary(player)

        val candidates = teams
            .filter { it.id != excludeTeamId }
            .filter { team ->
                !hasActivePendingOffer(existingOffers, team.id, player.id) &&
                    !isOnRejectionCooldown(existingOffers, team.id, player.id, currentMatchday)
            }
            .mapNotNull { team ->
                val roster = rostersByTeamId[team.id] ?: emptyList()
                if (roster.size >= 18) return@mapNotNull null
                val activePayroll = roster.filter { it.yearsContract > 0 }.sumOf { it.salary }
                val capSpace = team.salaryCap - activePayroll
                val canAfford = expectedSalary < MIN_SALARY_EXCEPTION || capSpace >= (expectedSalary * 0.90).toInt()
                if (!canAfford) return@mapNotNull null

                val needsPos = roster.count {
                    it.positionFirst == player.positionFirst ||
                        (player.positionSecond != Position.NONE && it.positionSecond == player.positionSecond)
                } < 3
                val priority = (if (needsPos) 100 else 0) + (capSpace / 1_000_000)
                Triple(team, capSpace, priority)
            }
            .sortedByDescending { it.third }
            .take(2)

        return candidates.map { (team, capSpace, _) ->
            val variance = random.nextInt(95, 111)
            val rawSalary = ((expectedSalary.toLong() * variance) / 100L).toInt()
            val maxAffordable = if (expectedSalary < MIN_SALARY_EXCEPTION) rawSalary else capSpace.coerceAtLeast(500_000)
            val offerSalary = ((minOf(rawSalary, maxAffordable) / 50_000) * 50_000).coerceAtLeast(500_000)
            val years = when {
                player.age <= 25 -> random.nextInt(2, 5)
                player.age <= 30 -> random.nextInt(1, 5)
                else -> random.nextInt(1, 3)
            }
            PendingOffer(
                id = 0,
                gameId = gameId,
                playerId = player.id,
                teamId = team.id,
                salary = offerSalary,
                years = years,
                isRenewal = false,
                createdMatchday = currentMatchday,
                resolveMatchday = resolveMatchday,
                status = OfferStatus.PENDING
            )
        }
    }

    fun resolveDueOffers(
        gameId: Long,
        currentMatchday: Int,
        dueOffers: List<PendingOffer>,
        playersById: Map<Long, Player>,
        teamsById: Map<Long, Team>,
        rostersByTeamId: Map<Long, List<Player>>,
        userTeamId: Long,
        random: Random = Random.Default,
        evaluateAcceptance: (Player, PendingOffer) -> Boolean = { p, o ->
            ContractEngine.evaluateContractOffer(p, o.salary, o.years, o.isRenewal, random).first
        }
    ): OfferResolutionOutcome {
        val accepted = mutableListOf<PendingOffer>()
        val rejected = mutableListOf<PendingOffer>()
        val news = mutableListOf<NewsItem>()

        val mutableRosters = rostersByTeamId.mapValues { it.value.toMutableList() }.toMutableMap()
        val pendingDue = dueOffers.filter { it.status == OfferStatus.PENDING && it.resolveMatchday <= currentMatchday }
        val groupedByPlayer = pendingDue.groupBy { it.playerId }

        for ((playerId, playerOffers) in groupedByPlayer) {
            val player = playersById[playerId]
            if (player == null) {
                rejected.addAll(playerOffers.map { it.copy(status = OfferStatus.REJECTED, resolveMatchday = currentMatchday) })
                continue
            }

            val validOffers = mutableListOf<PendingOffer>()
            for (offer in playerOffers) {
                val team = teamsById[offer.teamId]
                val roster = mutableRosters[offer.teamId] ?: emptyList()
                val isValid = if (team == null) {
                    false
                } else if (offer.isRenewal) {
                    val room = ContractEngine.calculateRenewalCapAvailable(team.salaryCap, roster, player.id)
                    player.teamId == team.id && ContractEngine.canAffordRenewal(offer.salary, room)
                } else {
                    val activePayroll = roster.filter { it.yearsContract > 0 }.sumOf { it.salary }
                    val capSpace = team.salaryCap - activePayroll
                    player.teamId == null &&
                        roster.size < 20 &&
                        (offer.salary < MIN_SALARY_EXCEPTION || offer.salary <= capSpace)
                }
                if (isValid) {
                    validOffers.add(offer)
                } else {
                    rejected.add(offer.copy(status = OfferStatus.REJECTED, resolveMatchday = currentMatchday))
                }
            }

            if (validOffers.isEmpty()) continue

            val sortedOffers = validOffers.sortedByDescending { offer ->
                val cap = teamsById[offer.teamId]?.salaryCap ?: 70_000_000
                calculateCompetitiveOfferScore(
                    salary = offer.salary,
                    teamSalaryCap = cap,
                    years = offer.years,
                    isRenewal = offer.isRenewal,
                    playerLoyalty = player.loyalty,
                    player = player
                )
            }

            val topOffer = sortedOffers.first()
            val minCompetitiveThreshold = (ContractEngine.calculateMarketDemandSalary(player, topOffer.isRenewal).first * 0.85).toInt()
            val winningOffer = if (sortedOffers.size > 1 && topOffer.salary >= minCompetitiveThreshold) {
                topOffer
            } else {
                sortedOffers.firstOrNull { evaluateAcceptance(player, it) }
            }

            if (winningOffer != null) {
                val winnerTeam = teamsById[winningOffer.teamId]
                val winnerTeamName = winnerTeam?.name ?: "Team"
                accepted.add(winningOffer.copy(status = OfferStatus.ACCEPTED, resolveMatchday = currentMatchday))

                val rosterList = mutableRosters.getOrPut(winningOffer.teamId) { mutableListOf() }
                rosterList.removeAll { it.id == player.id }
                rosterList.add(
                    player.copy(
                        teamId = winningOffer.teamId,
                        salary = winningOffer.salary,
                        yearsContract = winningOffer.years,
                        playerStatus = PlayerStatus.ACTIVE,
                        draftClassSeason = null
                    )
                )

                val salaryLabel = formatMoney(winningOffer.salary)
                if (winningOffer.teamId == userTeamId || sortedOffers.size > 1) {
                    val actionTitle = if (winningOffer.isRenewal) "Contract Renewed" else "Free Agent Signed"
                    news.add(
                        NewsItem(
                            gameId = gameId,
                            matchday = currentMatchday,
                            type = NewsType.INFO,
                            title = "$actionTitle: ${player.shortName}",
                            body = "$winnerTeamName signed ${player.name} to a ${winningOffer.years}-year, $salaryLabel/yr deal.",
                            team1Id = winningOffer.teamId,
                            playerId = player.id
                        )
                    )
                }

                sortedOffers.filter { it !== winningOffer }.forEach { losing ->
                    rejected.add(losing.copy(status = OfferStatus.REJECTED, resolveMatchday = currentMatchday))
                    if (losing.teamId == userTeamId) {
                        news.add(
                            NewsItem(
                                gameId = gameId,
                                matchday = currentMatchday,
                                type = NewsType.INFO,
                                title = "Outbid: ${player.shortName}",
                                body = "${player.name} declined your offer (${formatMoney(losing.salary)}/yr) and signed with $winnerTeamName ($salaryLabel/yr).",
                                team1Id = userTeamId,
                                team2Id = winningOffer.teamId,
                                playerId = player.id
                            )
                        )
                    }
                }
            } else {
                sortedOffers.forEach { offer ->
                    rejected.add(offer.copy(status = OfferStatus.REJECTED, resolveMatchday = currentMatchday))
                    if (offer.teamId == userTeamId) {
                        news.add(
                            NewsItem(
                                gameId = gameId,
                                matchday = currentMatchday,
                                type = NewsType.INFO,
                                title = "Offer Rejected: ${player.shortName}",
                                body = "${player.name} turned down your ${offer.years}-year, ${formatMoney(offer.salary)}/yr offer.",
                                team1Id = userTeamId,
                                playerId = player.id
                            )
                        )
                    }
                }
            }
        }

        return OfferResolutionOutcome(
            acceptedOffers = accepted,
            rejectedOffers = rejected,
            generatedNews = news
        )
    }

    fun resolveInstantFreeAgentOffer(
        gameId: Long,
        currentMatchday: Int,
        player: Player,
        userTeam: Team,
        offeredSalary: Int,
        offeredYears: Int,
        teams: List<Team>,
        rostersByTeamId: Map<Long, List<Player>>,
        existingOffers: List<PendingOffer>,
        random: Random = Random.Default,
        evaluateAcceptance: (Player, PendingOffer) -> Boolean = { p, o ->
            ContractEngine.evaluateContractOffer(p, o.salary, o.years, o.isRenewal, random).first
        }
    ): InstantFaNegotiationResult {
        val teamsById = teams.associateBy { it.id }
        val userOffer = PendingOffer(
            id = 0,
            gameId = gameId,
            playerId = player.id,
            teamId = userTeam.id,
            salary = offeredSalary,
            years = offeredYears,
            isRenewal = false,
            createdMatchday = currentMatchday,
            resolveMatchday = currentMatchday,
            status = OfferStatus.PENDING
        )
        val cpuOffers = generateCpuCompetingOffers(
            gameId = gameId,
            player = player,
            resolveMatchday = currentMatchday,
            currentMatchday = currentMatchday,
            teams = teams,
            rostersByTeamId = rostersByTeamId,
            existingOffers = existingOffers + userOffer,
            excludeTeamId = userTeam.id,
            random = random
        )
        val outcome = resolveDueOffers(
            gameId = gameId,
            currentMatchday = currentMatchday,
            dueOffers = listOf(userOffer) + cpuOffers,
            playersById = mapOf(player.id to player),
            teamsById = teamsById,
            rostersByTeamId = rostersByTeamId,
            userTeamId = userTeam.id,
            random = random,
            evaluateAcceptance = evaluateAcceptance
        )
        val winningOffer = outcome.acceptedOffers.firstOrNull()
        val resolvedUserOffer = (outcome.acceptedOffers + outcome.rejectedOffers)
            .firstOrNull { it.teamId == userTeam.id }
            ?: userOffer.copy(status = OfferStatus.REJECTED, resolveMatchday = currentMatchday)
        val acceptedByUser = winningOffer?.teamId == userTeam.id
        val signedPlayer = winningOffer?.let {
            player.copy(
                teamId = it.teamId,
                salary = it.salary,
                yearsContract = it.years,
                playerStatus = PlayerStatus.ACTIVE,
                draftClassSeason = null
            )
        }
        val feedbackMessage = when {
            acceptedByUser -> {
                val beatenCpu = outcome.rejectedOffers
                    .filter { it.teamId != userTeam.id }
                    .mapNotNull { teamsById[it.teamId]?.name }
                    .distinct()
                if (beatenCpu.isNotEmpty()) {
                    "${player.name} ACCEPTED your ${offeredYears}-yr, ${formatMoney(offeredSalary)}/yr offer (outbid ${beatenCpu.joinToString(", ")})!"
                } else {
                    "${player.name} ACCEPTED your Free Agency offer of ${formatMoney(offeredSalary)}/yr for $offeredYears year(s)!"
                }
            }
            winningOffer != null -> {
                val winnerName = teamsById[winningOffer.teamId]?.name ?: "another team"
                "${player.name} declined your offer (${formatMoney(offeredSalary)}/yr) and immediately signed with $winnerName (${winningOffer.years} yr, ${formatMoney(winningOffer.salary)}/yr)."
            }
            else -> {
                val marketDemand = ContractEngine.calculateMarketDemandSalary(player, isHomeTeamRenewal = false).first
                val preferredTerm = ContractEngine.calculatePreferredTermRange(player)
                val termBonus = ContractEngine.calculateTermAcceptanceBonusPct(player, offeredYears)
                val termNote = if (termBonus < 0) " He prefers a ${preferredTerm.first}-${preferredTerm.last} year deal." else ""
                "${player.name} REJECTED your ${offeredYears}-yr, ${formatMoney(offeredSalary)}/yr offer. Expected market value is ~${formatMoney(marketDemand)}/yr.$termNote"
            }
        }
        return InstantFaNegotiationResult(
            userOffer = resolvedUserOffer,
            acceptedOffers = outcome.acceptedOffers,
            rejectedOffers = outcome.rejectedOffers,
            winningOffer = winningOffer,
            signedPlayer = signedPlayer,
            generatedNews = outcome.generatedNews,
            feedbackMessage = feedbackMessage,
            acceptedByUser = acceptedByUser
        )
    }

    fun generateEmergencyReplacement(
        gameId: Long,
        teamId: Long,
        position: Position,
        random: Random = Random.Default
    ): Player {
        val pos = if (position == Position.NONE) Position.SMALL_FORWARD else position
        fun genSkill(skillIdx: Int): Int {
            val base = DraftEngine.getRookieBaseSkill(pos.id, skillIdx)
            return (base + 32 + random.nextInt(-3, 7)).coerceIn(45, 72)
        }
        return Player(
            id = 0,
            gameId = gameId,
            teamId = teamId,
            name = ProceduralNames.getRandomFullName(random),
            age = random.nextInt(22, 30),
            potential = random.nextInt(3, 6),
            yearsContract = 1,
            salary = EMERGENCY_PLAYER_SALARY,
            loyalty = random.nextInt(2, 5),
            yearsExperience = 1,
            positionFirst = pos,
            positionSecond = Position.NONE,
            skillPhysique = genSkill(1),
            skillBlock = genSkill(2),
            skillSteal = genSkill(3),
            skillRebound = genSkill(4),
            skillPass = genSkill(5),
            skillShotInterior = genSkill(6),
            skillShotExterior = genSkill(7),
            skillShotFree = genSkill(8),
            stateEnergy = 99,
            stateForm = 60,
            stateInjury = 0,
            playerStatus = PlayerStatus.ACTIVE,
            draftClassSeason = null
        )
    }

    fun evaluateCpuSignings(
        teams: List<Team>,
        freeAgents: List<Player>,
        teamPlayersMap: Map<Long, List<Player>>,
        userTeamId: Long,
        random: Random = Random.Default
    ): List<Pair<Player, Team>> {
        val signings = mutableListOf<Pair<Player, Team>>()
        val availableAgents = freeAgents.sortedByDescending { it.value }.toMutableList()
        val gameId = teams.firstOrNull()?.gameId ?: freeAgents.firstOrNull()?.gameId ?: 1L
        val validPositions = Position.entries.filter { it != Position.NONE }

        for (team in teams.filter { it.id != userTeamId }.sortedBy { it.name }) {
            val roster = (teamPlayersMap[team.id] ?: emptyList()).toMutableList()
            val minTarget = random.nextInt(14, 16)
            val maxRoster = 18

            while (roster.size < maxRoster) {
                val positionCounts = validPositions.associateWith { pos ->
                    roster.count { it.positionFirst == pos || it.positionSecond == pos }
                }
                val hasPositionalNeed = positionCounts.values.any { it < 3 }
                val hasCriticalPositionalGap = positionCounts.values.any { it < 2 }
                if (roster.size >= minTarget && !hasPositionalNeed) break

                val needPos = positionCounts.minByOrNull { it.value }?.key ?: Position.POINT_GUARD
                val currentPayroll = roster.filter { it.yearsContract > 0 }.sumOf { it.salary }
                val capSpace = team.salaryCap - currentPayroll

                val target = availableAgents.firstOrNull { fa ->
                    (fa.positionFirst == needPos || fa.positionSecond == needPos) &&
                        run {
                            val expected = calculateExpectedSalary(fa)
                            expected <= capSpace || expected < MIN_SALARY_EXCEPTION
                        }
                } ?: if (roster.size < MIN_CPU_ROSTER_FLOOR || hasCriticalPositionalGap) {
                    availableAgents.firstOrNull { fa ->
                        val expected = calculateExpectedSalary(fa)
                        expected <= capSpace || expected < MIN_SALARY_EXCEPTION
                    }
                } else {
                    null
                }

                if (target != null) {
                    val baseSalary = calculateExpectedSalary(target)
                    val variance = random.nextInt(-15, 16)
                    val salary = (((baseSalary + (baseSalary.toLong() * variance) / 100L).toInt() / 50_000) * 50_000)
                        .coerceAtLeast(EMERGENCY_PLAYER_SALARY)
                    val years = when {
                        target.age <= 25 -> random.nextInt(2, 5)
                        target.age <= 30 -> random.nextInt(1, 5)
                        target.age <= 34 -> random.nextInt(1, 4)
                        else -> random.nextInt(1, 3)
                    }
                    val signedPlayer = target.copy(
                        teamId = team.id,
                        salary = salary,
                        yearsContract = years,
                        playerStatus = PlayerStatus.ACTIVE,
                        draftClassSeason = null
                    )
                    signings.add(signedPlayer to team)
                    roster.add(signedPlayer)
                    availableAgents.remove(target)
                } else if (roster.size < MIN_CPU_ROSTER_FLOOR || (hasCriticalPositionalGap && roster.size < 14)) {
                    val replacement = generateEmergencyReplacement(gameId, team.id, needPos, random)
                    signings.add(replacement to team)
                    roster.add(replacement)
                } else {
                    break
                }
            }
        }
        return signings
    }

    private fun formatMoney(amount: Int): String {
        return if (amount >= 1_000_000) {
            "$${String.format(java.util.Locale.US, "%.2f", amount / 1_000_000.0)}M"
        } else {
            "$${amount / 1_000}K"
        }
    }
}
