package top.maary.basketmanager.re.domain.engine

import top.maary.basketmanager.re.domain.model.DraftPick
import top.maary.basketmanager.re.domain.model.Player
import top.maary.basketmanager.re.domain.model.Position
import top.maary.basketmanager.re.domain.model.Team
import top.maary.basketmanager.re.domain.model.TradeOrigin
import kotlin.random.Random

data class TradeEvaluationResult(
    val isAccepted: Boolean,
    val reasonMessage: String,
    val valueTeamA: Double,
    val valueTeamB: Double,
    val salaryDiffTeamA: Int,
    val salaryDiffTeamB: Int
)

data class CpuTradeBid(
    val partnerTeam: Team,
    val offeredPlayers: List<Player>,
    val offeredDraftPicks: List<DraftPick>,
    val valueOffered: Double,
    val salaryNetChange: Int,
    val summaryNote: String
)

data class CpuTargetDemand(
    val demandedPlayers: List<Player>,
    val demandedDraftPicks: List<DraftPick>,
    val valueDemanded: Double,
    val salaryNetChange: Int,
    val summaryNote: String
)

data class CpuTargetInquiryResult(
    val isPossible: Boolean,
    val targetTeam: Team,
    val demandedPlayers: List<Player>,
    val demandedDraftPicks: List<DraftPick>,
    val message: String,
    val demandOptions: List<CpuTargetDemand> = emptyList()
)

object TradeEvaluationEngine {

    const val PICK_VALUE_R1 = 25.0
    const val PICK_VALUE_R2 = 8.0
    private const val MAX_SHOP_BIDS_PER_TEAM = 25
    private const val MAX_INQUIRY_DEMANDS = 100

    private sealed interface CandidateAsset {
        val marketValue: Double
        val salary: Int
        val playerCount: Int

        data class PlayerItem(val player: Player) : CandidateAsset {
            override val marketValue: Double = player.marketValue
            override val salary: Int = player.salary
            override val playerCount: Int = 1
        }

        data class PickItem(val pick: DraftPick) : CandidateAsset {
            override val marketValue: Double = pickMarketValue(pick)
            override val salary: Int = 0
            override val playerCount: Int = 0
        }
    }

    fun pickMarketValue(pick: DraftPick): Double {
        return if (pick.marketValue > 0.0) pick.marketValue
        else if (pick.round == 1) PICK_VALUE_R1 else PICK_VALUE_R2
    }

    /**
     * Authentic BM15 team weighted average: top 3 players * 10, 4..6 * 5, 7..10 * 2, 11+ * 0.
     */
    fun calculateTeamWeightedAverage(roster: List<Player>): Double {
        if (roster.isEmpty()) return 0.0
        val sorted = roster.sortedByDescending { it.value }
        var sum = 0.0
        var weight = 0
        sorted.forEachIndexed { index, player ->
            val w = when {
                index < 3 -> 10
                index < 6 -> 5
                index < 10 -> 2
                else -> 0
            }
            if (w > 0) {
                sum += player.value * w
                weight += w
            }
        }
        return if (weight > 0) sum / weight else 0.0
    }

    /**
     * Computes dynamic Round 1 and Round 2 market values per original team:
     * - In-season (draftOrderByPosition == null): strongest -> weakest team gets R1 = 1..88 (+3 step), R2 = 25% of R1.
     * - Draft order locked (Day 230+): Pick 1 -> 30 gets R1 = 130..14 (-4 step), R2 = 25% of R1.
     */
    fun calculateDynamicPickMarketValues(
        teams: List<Team>,
        teamPlayersMap: Map<Long, List<Player>>,
        draftOrderByPosition: Map<Long, Int>? = null
    ): Map<Long, Pair<Double, Double>> {
        val result = mutableMapOf<Long, Pair<Double, Double>>()
        if (draftOrderByPosition != null) {
            teams.forEach { team ->
                val pos = draftOrderByPosition[team.id] ?: 15
                val r1 = (130.0 - 4.0 * (pos - 1)).coerceAtLeast(14.0)
                val r2 = (r1 * 0.25).coerceAtLeast(3.0)
                result[team.id] = r1 to r2
            }
        } else {
            val sortedTeams = teams.sortedByDescending { calculateTeamWeightedAverage(teamPlayersMap[it.id].orEmpty()) }
            sortedTeams.forEachIndexed { idx, team ->
                val r1 = 1.0 + (3.0 * idx)
                val r2 = (r1 * 0.25).coerceAtLeast(2.0)
                result[team.id] = r1 to r2
            }
        }
        return result
    }

    /**
     * Authentic BM15 positional depth protection: AI keeps > 2 players at both primary and secondary
     * positions of every outgoing player after applying the trade.
     */
    fun hasPositionalDepthAfterTrade(
        roster: List<Player>,
        outgoing: List<Player>,
        incoming: List<Player>
    ): Boolean {
        if (outgoing.isEmpty()) return true
        val outgoingIds = outgoing.map { it.id }.toSet()
        val postRoster = roster.filterNot { it.id in outgoingIds } + incoming
        return outgoing.all { p ->
            val primaryOk = postRoster.count {
                it.positionFirst == p.positionFirst || it.positionSecond == p.positionFirst
            } > 2
            val secondaryOk = p.positionSecond == Position.NONE || postRoster.count {
                it.positionFirst == p.positionSecond || it.positionSecond == p.positionSecond
            } > 2
            primaryOk && secondaryOk
        }
    }

    /**
     * Authentic BM15 salary cap rule: a team may exceed the cap if it sheds salary (salaryIn <= salaryOut),
     * otherwise post-trade payroll must stay within salaryCap.
     */
    fun isSalaryCapValid(
        teamCap: Int,
        currentSalary: Int,
        salaryOut: Int,
        salaryIn: Int
    ): Boolean {
        return salaryIn <= salaryOut || (currentSalary - salaryOut + salaryIn) <= teamCap
    }

    internal fun minRosterSizeForDay(currentMatchday: Int): Int {
        return if (currentMatchday == 230) 7 else 13
    }

    internal fun calculateValueWindow(baseValue: Double): Pair<Double, Double> {
        val v1 = (3.0 * baseValue) / 100.0
        var v2 = (12.0 * baseValue) / 100.0
        if (v2 - v1 < 7.0) {
            v2 = v1 + 7.0
        }
        return v1 to v2
    }

    private fun formatAssetSummary(
        players: List<Player>,
        picks: List<DraftPick>,
        useFullName: Boolean = false
    ): String {
        val playerPart = players.joinToString(", ") { if (useFullName) it.name else it.shortName }
        val pickPart = picks.joinToString(" + ") { "Round ${it.round} Pick" }
        return when {
            playerPart.isNotEmpty() && pickPart.isNotEmpty() -> "$playerPart + $pickPart"
            playerPart.isNotEmpty() -> playerPart
            else -> pickPart
        }
    }

    fun evaluateTrade(
        teamA: Team,
        teamB: Team,
        teamAPlayers: List<Player>,
        teamBPlayers: List<Player>,
        teamADraftPicks: List<DraftPick>,
        teamBDraftPicks: List<DraftPick>,
        teamARoster: List<Player>,
        teamBRoster: List<Player>,
        currentMatchday: Int = 1,
        origin: TradeOrigin = TradeOrigin.MANUAL
    ): TradeEvaluationResult {
        if (teamAPlayers.isEmpty() && teamADraftPicks.isEmpty()) {
            return TradeEvaluationResult(false, "Your team must include at least one player or draft pick.", 0.0, 0.0, 0, 0)
        }
        if (teamBPlayers.isEmpty() && teamBDraftPicks.isEmpty()) {
            return TradeEvaluationResult(false, "${teamB.name} must include at least one player or draft pick.", 0.0, 0.0, 0, 0)
        }

        val minRoster = minRosterSizeForDay(currentMatchday)
        val newRosterSizeA = teamARoster.size - teamAPlayers.size + teamBPlayers.size
        val newRosterSizeB = teamBRoster.size - teamBPlayers.size + teamAPlayers.size

        if (newRosterSizeA < minRoster || newRosterSizeA > 20) {
            return TradeEvaluationResult(false, "${teamA.name} roster size after trade ($newRosterSizeA) must be between $minRoster and 20.", 0.0, 0.0, 0, 0)
        }
        if (newRosterSizeB < minRoster || newRosterSizeB > 20) {
            return TradeEvaluationResult(false, "${teamB.name} roster size after trade ($newRosterSizeB) must be between $minRoster and 20.", 0.0, 0.0, 0, 0)
        }

        // Salary Matching (allow salary dumps even if over cap)
        val salaryAOut = teamAPlayers.sumOf { it.salary }
        val salaryBOut = teamBPlayers.sumOf { it.salary }

        val currentSalaryA = teamARoster.sumOf { it.salary }
        val currentSalaryB = teamBRoster.sumOf { it.salary }

        val newSalaryA = currentSalaryA - salaryAOut + salaryBOut
        val newSalaryB = currentSalaryB - salaryBOut + salaryAOut

        if (!isSalaryCapValid(teamA.salaryCap, currentSalaryA, salaryAOut, salaryBOut)) {
            return TradeEvaluationResult(false, "${teamA.name} exceeds salary cap ($${newSalaryA / 1_000_000}M / $${teamA.salaryCap / 1_000_000}M).", 0.0, 0.0, salaryBOut - salaryAOut, salaryAOut - salaryBOut)
        }
        if (!isSalaryCapValid(teamB.salaryCap, currentSalaryB, salaryBOut, salaryAOut)) {
            return TradeEvaluationResult(false, "${teamB.name} exceeds salary cap ($${newSalaryB / 1_000_000}M / $${teamB.salaryCap / 1_000_000}M).", 0.0, 0.0, salaryBOut - salaryAOut, salaryAOut - salaryBOut)
        }

        // AI positional depth protection (enforced for Manual & Shop, skipped for Target Inquiry per BM15)
        if (origin != TradeOrigin.TARGET_INQUIRY && !hasPositionalDepthAfterTrade(teamBRoster, teamBPlayers, teamAPlayers)) {
            return TradeEvaluationResult(
                false,
                "${teamB.name} declined: Trading those player(s) would leave insufficient positional depth.",
                0.0, 0.0, salaryBOut - salaryAOut, salaryAOut - salaryBOut
            )
        }

        // Value comparison (authentic BM15 signed 3% surplus rule)
        val valueA = teamAPlayers.sumOf { it.marketValue } + teamADraftPicks.sumOf { pickMarketValue(it) }
        val valueB = teamBPlayers.sumOf { it.marketValue } + teamBDraftPicks.sumOf { pickMarketValue(it) }

        val (isAccepted, requiredMinA) = if (origin == TradeOrigin.SHOP_OFFER) {
            val maxAllowedB = valueA - (0.03 * valueA)
            val req = if (valueB != 0.0) valueB / 0.97 else 0.0
            (valueB <= maxAllowedB + 1e-6) to req
        } else {
            val req = valueB + (0.03 * valueB)
            (valueA >= req - 1e-6) to req
        }

        val reason = if (isAccepted) {
            "Trade accepted by ${teamB.name} front office!"
        } else if (valueB > 0.0) {
            val ratio = valueA / valueB
            "${teamB.name} declined: Offered value (${String.format("%.1f", valueA)}) is below their minimum demand (${String.format("%.1f", requiredMinA)}, ${(ratio * 100).toInt()}%)."
        } else {
            "${teamB.name} declined: Offered value (${String.format("%.1f", valueA)}) is below their minimum demand (${String.format("%.1f", requiredMinA)})."
        }

        return TradeEvaluationResult(
            isAccepted = isAccepted,
            reasonMessage = reason,
            valueTeamA = valueA,
            valueTeamB = valueB,
            salaryDiffTeamA = salaryBOut - salaryAOut,
            salaryDiffTeamB = salaryAOut - salaryBOut
        )
    }

    /**
     * Feature 2: Shop My Assets (League-Wide Bids / Asset Shopping)
     * Searches 1/2/3 mixed player + draft pick packages across all CPU teams using BM15 3%-12% (min 7) window,
     * then interleaves teams round-robin in randomized order so every interested team and varied combos are reachable.
     */
    fun findTradeOffersForAssets(
        userTeam: Team,
        offeredPlayers: List<Player>,
        offeredPicks: List<DraftPick>,
        userRoster: List<Player>,
        cpuTeams: List<Team>,
        cpuRosters: Map<Long, List<Player>>,
        cpuPicks: Map<Long, List<DraftPick>>,
        currentMatchday: Int = 1,
        random: Random = Random.Default
    ): List<CpuTradeBid> {
        if (offeredPlayers.isEmpty() && offeredPicks.isEmpty()) return emptyList()

        val userOutSalary = offeredPlayers.sumOf { it.salary }
        val userOutVal = offeredPlayers.sumOf { it.marketValue } + offeredPicks.sumOf { pickMarketValue(it) }
        val userCurrSalary = userRoster.sumOf { it.salary }
        val minRoster = minRosterSizeForDay(currentMatchday)

        val (v1, v2) = calculateValueWindow(userOutVal)
        val minOfferVal = userOutVal - v2
        val maxOfferVal = userOutVal - v1

        val teamQueues = mutableListOf<MutableList<CpuTradeBid>>()

        for (cpuTeam in cpuTeams) {
            val cRoster = cpuRosters[cpuTeam.id] ?: continue
            val cPicks = cpuPicks[cpuTeam.id] ?: emptyList()
            val cCurrSalary = cRoster.sumOf { it.salary }

            val eligiblePlayers = cRoster.filter { p ->
                hasPositionalDepthAfterTrade(cRoster, listOf(p), offeredPlayers)
            }
            val assets = (eligiblePlayers.map { CandidateAsset.PlayerItem(it) } +
                cPicks.map { CandidateAsset.PickItem(it) }).sortedBy { it.marketValue }

            val teamBids = mutableListOf<CpuTradeBid>()

            fun tryBuildBid(combo: List<CandidateAsset>): CpuTradeBid? {
                val comboVal = combo.sumOf { it.marketValue }
                if (comboVal <= minOfferVal || comboVal >= maxOfferVal) return null

                val comboPlayerCount = combo.sumOf { it.playerCount }
                val newUSize = userRoster.size - offeredPlayers.size + comboPlayerCount
                val newCSize = cRoster.size - comboPlayerCount + offeredPlayers.size
                if (newUSize !in minRoster..20 || newCSize !in minRoster..20) return null

                val comboSal = combo.sumOf { it.salary }
                if (!isSalaryCapValid(userTeam.salaryCap, userCurrSalary, userOutSalary, comboSal)) return null
                if (!isSalaryCapValid(cpuTeam.salaryCap, cCurrSalary, comboSal, userOutSalary)) return null

                val comboPlayers = combo.filterIsInstance<CandidateAsset.PlayerItem>().map { it.player }
                if (comboPlayers.size > 1 && !hasPositionalDepthAfterTrade(cRoster, comboPlayers, offeredPlayers)) {
                    return null
                }

                val comboPicks = combo.filterIsInstance<CandidateAsset.PickItem>().map { it.pick }
                return CpuTradeBid(
                    partnerTeam = cpuTeam,
                    offeredPlayers = comboPlayers,
                    offeredDraftPicks = comboPicks,
                    valueOffered = comboVal,
                    salaryNetChange = comboSal - userOutSalary,
                    summaryNote = "${cpuTeam.name} offers ${formatAssetSummary(comboPlayers, comboPicks)}"
                )
            }

            for (i in assets.indices) {
                val a1 = assets[i]
                val bid1 = tryBuildBid(listOf(a1))
                if (bid1 != null) {
                    teamBids.add(bid1)
                    continue
                }
                for (j in (i + 1) until assets.size) {
                    val a2 = assets[j]
                    val bid2 = tryBuildBid(listOf(a1, a2))
                    if (bid2 != null) {
                        teamBids.add(bid2)
                        continue
                    }
                    for (k in (j + 1) until assets.size) {
                        val a3 = assets[k]
                        val bid3 = tryBuildBid(listOf(a1, a2, a3))
                        if (bid3 != null) {
                            teamBids.add(bid3)
                            break
                        }
                    }
                }
            }

            if (teamBids.isNotEmpty()) {
                val capped = teamBids.shuffled(random).take(MAX_SHOP_BIDS_PER_TEAM).toMutableList()
                teamQueues.add(capped)
            }
        }

        val interleaved = mutableListOf<CpuTradeBid>()
        while (teamQueues.isNotEmpty()) {
            teamQueues.shuffle(random)
            val iter = teamQueues.iterator()
            while (iter.hasNext()) {
                val q = iter.next()
                interleaved.add(q.removeAt(0))
                if (q.isEmpty()) iter.remove()
            }
        }

        return interleaved
    }

    /**
     * Feature 3: Target Asset Inquiry (Inquire Target Team Counter-Offer)
     * Collects all valid 1/2/3 mixed player + draft pick demand packages from user's assets using BM15 3%-12% (min 7) window.
     */
    fun generateCpuDemandForTargetAssets(
        userTeam: Team,
        userRoster: List<Player>,
        userPicks: List<DraftPick>,
        targetTeam: Team,
        targetPlayers: List<Player>,
        targetPicks: List<DraftPick>,
        targetRoster: List<Player>,
        currentMatchday: Int = 1,
        random: Random = Random.Default
    ): CpuTargetInquiryResult {
        if (targetPlayers.isEmpty() && targetPicks.isEmpty()) {
            return CpuTargetInquiryResult(
                isPossible = false,
                targetTeam = targetTeam,
                demandedPlayers = emptyList(),
                demandedDraftPicks = emptyList(),
                message = "Please select target player(s) or pick(s).",
                demandOptions = emptyList()
            )
        }

        val targetOutSalary = targetPlayers.sumOf { it.salary }
        val targetOutVal = targetPlayers.sumOf { it.marketValue } + targetPicks.sumOf { pickMarketValue(it) }
        val targetCurrSalary = targetRoster.sumOf { it.salary }
        val userCurrSalary = userRoster.sumOf { it.salary }
        val minRoster = minRosterSizeForDay(currentMatchday)

        val (v1, v2) = calculateValueWindow(targetOutVal)
        val minDemandVal = targetOutVal + v1
        val maxDemandVal = targetOutVal + v2

        val assets = (userRoster.map { CandidateAsset.PlayerItem(it) } +
            userPicks.map { CandidateAsset.PickItem(it) }).sortedBy { it.marketValue }

        val candidates = mutableListOf<CpuTargetDemand>()

        fun tryBuildDemand(combo: List<CandidateAsset>): CpuTargetDemand? {
            val comboVal = combo.sumOf { it.marketValue }
            if (comboVal <= minDemandVal || comboVal >= maxDemandVal) return null

            val comboPlayerCount = combo.sumOf { it.playerCount }
            val newUSize = userRoster.size - comboPlayerCount + targetPlayers.size
            val newTSize = targetRoster.size - targetPlayers.size + comboPlayerCount
            if (newUSize !in minRoster..20 || newTSize !in minRoster..20) return null

            val comboSal = combo.sumOf { it.salary }
            if (!isSalaryCapValid(userTeam.salaryCap, userCurrSalary, comboSal, targetOutSalary)) return null
            if (!isSalaryCapValid(targetTeam.salaryCap, targetCurrSalary, targetOutSalary, comboSal)) return null

            val comboPlayers = combo.filterIsInstance<CandidateAsset.PlayerItem>().map { it.player }
            val comboPicks = combo.filterIsInstance<CandidateAsset.PickItem>().map { it.pick }
            return CpuTargetDemand(
                demandedPlayers = comboPlayers,
                demandedDraftPicks = comboPicks,
                valueDemanded = comboVal,
                salaryNetChange = targetOutSalary - comboSal,
                summaryNote = formatAssetSummary(comboPlayers, comboPicks, useFullName = true)
            )
        }

        for (i in assets.indices) {
            val a1 = assets[i]
            val d1 = tryBuildDemand(listOf(a1))
            if (d1 != null) {
                candidates.add(d1)
                continue
            }
            for (j in (i + 1) until assets.size) {
                val a2 = assets[j]
                val d2 = tryBuildDemand(listOf(a1, a2))
                if (d2 != null) {
                    candidates.add(d2)
                    continue
                }
                for (k in (j + 1) until assets.size) {
                    val a3 = assets[k]
                    val d3 = tryBuildDemand(listOf(a1, a2, a3))
                    if (d3 != null) {
                        candidates.add(d3)
                        break
                    }
                }
            }
        }

        if (candidates.isNotEmpty()) {
            val shuffled = candidates.shuffled(random).take(MAX_INQUIRY_DEMANDS)
            val first = shuffled.first()
            val requestedNames = formatAssetSummary(targetPlayers, targetPicks)
            return CpuTargetInquiryResult(
                isPossible = true,
                targetTeam = targetTeam,
                demandedPlayers = first.demandedPlayers,
                demandedDraftPicks = first.demandedDraftPicks,
                message = "${targetTeam.name} front office agrees to part with $requestedNames in exchange for:\n\n${first.summaryNote}",
                demandOptions = shuffled
            )
        } else {
            return CpuTargetInquiryResult(
                isPossible = false,
                targetTeam = targetTeam,
                demandedPlayers = emptyList(),
                demandedDraftPicks = emptyList(),
                message = "${targetTeam.name} considers the requested asset(s) untouchable. None of your available packages meet their valuation or salary constraints.",
                demandOptions = emptyList()
            )
        }
    }
}
